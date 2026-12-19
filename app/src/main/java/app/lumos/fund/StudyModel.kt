package app.lumos.fund

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.*

enum class Screen { Bank, Read, PaperList, Collection, Question, Lesson, Finder, Settings, Update }

/** Own the active subject and navigation. Each subject's practice state is loaded as one unit. */
class StudyModel(app: Application) : AndroidViewModel(app) {
    private val lifetime = viewModelScope.coroutineContext.job
    val library = Library(app)
    val progress = Progress(app)
    val notes = StudyNotes(app)
    internal val fonts = StudyFonts(app, viewModelScope) { alert = it }
    internal val updates = UpdateController(app, viewModelScope) { alert = it }
    private val stack = mutableListOf<Screen>()
    private var preload: Job? = null
    private var lookahead: Job? = null
    private var training by mutableStateOf<PracticeController?>(null)

    var alert by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)
        private set
    val installed get() = subject != null
    var busy by mutableStateOf(false)
        private set
    var percent by mutableIntStateOf(0)
        private set
    var loadError by mutableStateOf("")
        private set
    var course by mutableIntStateOf(progress.course())
        private set
    var subject by mutableStateOf<SubjectData?>(null)
        private set
    var screen by mutableStateOf(Screen.Bank)
        private set

    val records get() = training?.records.orEmpty()
    val session get() = training?.session
    internal val daily get() = training?.daily
    internal val totals get() = checkNotNull(training).totals
    internal val nested get() = training?.nested == true
    val lastPositions get() = training?.positions.orEmpty()
    val lastNumber get() = training?.marker?.position ?: 0
    val lastTitle: String get() {
        val title = training?.marker?.title.orEmpty()
        return if (subject?.archivedDailyTitles?.contains(title) == true) "历史练习" else title
    }

    var category by mutableStateOf(Course.categories.first())
        private set
    var collection by mutableStateOf(QuestionGroup.Mistakes)
    var earlier by mutableStateOf(false)
    var lesson by mutableStateOf<Lesson?>(null)
        private set
    internal var readerQuery by mutableStateOf("")
        private set
    var activeLessonList by mutableStateOf<List<Topic>>(emptyList())
        private set
    private val selectedBooks = mutableStateMapOf<Int, String>()
    var book: String
        get() = selectedBooks[course].orEmpty()
        set(value) { selectedBooks[course] = value }
    var lastLesson by mutableStateOf<Topic?>(null)
        private set
    var pinnedTopics by mutableStateOf<Set<String>>(emptySet())
        private set
    var themeMode by mutableIntStateOf(progress.preference("theme").coerceIn(0, 2))
        private set
    var readingSize by mutableIntStateOf(progress.preference("scale", 18).coerceIn(15, 26))
        private set
    var spacing by mutableIntStateOf(progress.preference("lineSpacing", 1).coerceIn(0, 2))
        private set

    init { openLibrary() }

    fun changeSpacing(value: Int) {
        spacing = value.coerceIn(0, 2)
        progress.preferenceSet("lineSpacing", spacing)
    }

    fun setTheme(mode: Int) {
        themeMode = mode.coerceIn(0, 2)
        progress.preferenceSet("theme", themeMode)
    }

    fun setReading(value: Int) {
        readingSize = value.coerceIn(15, 26)
        progress.preferenceSet("scale", readingSize)
    }

    fun pinTopic(id: String) {
        if (busy || subject?.topicById?.containsKey(id) != true) return
        val add = id !in pinnedTopics
        pinnedTopics = if (add) pinnedTopics + id else pinnedTopics - id
        progress.saveTopics(course, pinnedTopics)
        alert = if (add) "已加入我的重点" else "已取消重点标记"
    }

    fun releaseImages() {
        preload?.cancel()
        lookahead?.cancel()
        viewModelScope.launch(Dispatchers.IO) { library.trim() }
    }

    fun openLibrary() {
        if (installed || busy || loading) return
        loading = true
        percent = 0
        loadError = ""
        viewModelScope.launch {
            try {
                loadSubject(course, open = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                loadError = if (e is UserError) e.explanation else "学习库暂时无法读取。请保留应用和数据，检查手机空间后重试。"
            } finally {
                loading = false
            }
        }
    }

    private suspend fun loadSubject(id: Int, open: Boolean = false) {
        val (data, controller, savedNotes) = withContext(Dispatchers.IO) {
            if (open && !library.start { percent = it }) return@withContext null
            val contents = library.subject(id)
            val store = LocalPracticeStore(library, progress, contents)
            Triple(contents, PracticeController(contents, progress.load(contents), store), notes.load(id))
        } ?: return
        preload?.cancel()
        lookahead?.cancel()
        course = id
        subject = data
        training = controller
        notes.select(id, savedNotes)
        progress.select(id)
        lastLesson = progress.page(id)?.let(data.topicById::get)
        pinnedTopics = progress.savedTopics(id).intersect(data.topicById.keys)
        lesson = null
        activeLessonList = emptyList()
        earlier = false
        preload = viewModelScope.launch(Dispatchers.IO) {
            delay(1800)
            prefetch { library.search.warm(id) }
        }
    }

    fun choose(id: Int) {
        if (id != course && id in Course.names && screen in mainScreens) perform { loadSubject(id) }
    }

    private fun perform(block: suspend () -> Unit) {
        if (busy || loading) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: android.database.sqlite.SQLiteFullException) {
                alert = "存储空间不足，未能保存，请清理空间后重试"
            } catch (e: Exception) {
                alert = if (e is UserError) e.explanation else "操作未完成，请重试。"
            } finally {
                busy = false
            }
        }
    }

    fun selectTab(tab: Screen) {
        if (busy || loading || tab !in mainScreens) return
        stack.clear()
        screen = tab
    }

    fun push(next: Screen) {
        if (!busy && !loading) navigate(next)
    }

    private fun navigate(next: Screen) {
        if (screen == next) return
        stack += screen
        screen = next
    }

    fun back() {
        if (busy || loading) return
        if (screen == Screen.Question) {
            lookahead?.cancel()
            if (training?.leave() == true) return
        }
        if (screen == Screen.Lesson) {
            lesson = null
            activeLessonList = emptyList()
        }
        screen = stack.removeLastOrNull() ?: Screen.Bank
    }

    fun openCollection(group: QuestionGroup) {
        if (busy || loading) return
        earlier = false
        collection = group
        push(Screen.Collection)
    }

    fun papers(name: String) {
        if (busy || name !in Course.categories) return
        category = name
        push(Screen.PaperList)
    }

    fun lastPos(id: String) = lastPositions[id] ?: 1

    private fun openRound(action: suspend PracticeController.() -> Unit) {
        val controller = training ?: return
        perform {
            controller.action()
            navigate(Screen.Question)
            prefetchNext()
        }
    }

    fun practice(title: String, items: List<Spot>, pos: Int = 0) =
        openRound { start(title, items, pos, linked = screen == Screen.Question) }

    fun practicePaper(p: ExamPaper, fromStart: Boolean = false) = openRound { paper(p, fromStart) }
    var currentDay by mutableStateOf(LocalDate.now())
        private set

    fun refreshDate() { currentDay = LocalDate.now() }

    fun dailyPractice() = openRound {
        refreshDate()
        today(currentDay.toEpochDay())
    }
    fun resume() = openRound { this.resume() }
    fun repeatRound() = openRound { restart() }

    fun quick() {
        val data = subject ?: return
        openRound {
            val log = records
            val rows = withContext(Dispatchers.Default) { quickPractice(data.eligible, log) }
            start("随手练", rows)
        }
    }

    private fun prefetchNext() {
        lookahead?.cancel()
        val current = session ?: return
        val spot = current.slots.getOrNull(current.pos + 1) ?: return
        if (library.peek(spot) != null) return
        lookahead = viewModelScope.launch(Dispatchers.IO) { prefetch { library.question(spot) } }
    }

    private inline fun prefetch(load: () -> Unit) {
        try { load() } catch (e: CancellationException) { throw e } catch (_: Exception) {
            // Optional. Foreground loading retries and reports any error to the user.
        }
    }

    fun move(pos: Int, retryViewed: Boolean = false) {
        val current = session ?: return
        if (pos !in current.slots.indices || (current.pos == pos && !retryViewed)) return
        openRound { this.move(pos, retryViewed) }
    }

    fun answer(key: String) {
        if (screen == Screen.Question && session?.revealed == false) perform { training?.answer(key) }
    }

    fun toggleAnswer() {
        if (screen == Screen.Question) perform { training?.toggleAnswer() }
    }

    fun star() {
        if (screen == Screen.Question) perform { training?.favorite() }
    }

    fun read(topic: Topic, topics: List<Topic> = subject?.topics.orEmpty(), query: String = "") {
        if (topic !in topics || subject?.topicById?.get(topic.id) != topic) return
        perform {
            val next = withContext(Dispatchers.IO) { library.lesson(topic) }
            lesson = next
            readerQuery = query
            lastLesson = topic
            activeLessonList = topics
            progress.page(course, topic.id)
            navigate(Screen.Lesson)
        }
    }

    fun relatedQuestions(phrase: String) {
        val data = subject ?: return
        val excluded = session?.question?.qid ?: return
        if (phrase.isBlank()) return
        openRound {
            val related = withContext(Dispatchers.IO) {
                val peers = data.byFocus[phrase].orEmpty().filter { it.qid != excluded && it.qid !in data.flags }
                if (peers.isNotEmpty()) peers.sample(10) else {
                    val ids = library.search.questions(data.course, phrase)
                    data.eligible.filter { it.qid in ids && it.qid != excluded }.sample(10)
                }
            }
            if (related.isEmpty()) throw UserError("暂时没有其他匹配题，可以换个关键词搜索")
            start("同考点 · $phrase", related, linked = true)
        }
    }

    override fun onCleared() {
        // SQLiteOpenHelper.close waits for writes. Close only once cancelled work has drained.
        lifetime.invokeOnCompletion {
            progress.close()
            library.close()
        }
        super.onCleared()
    }

    private companion object {
        val mainScreens = setOf(Screen.Bank, Screen.Read)
    }
}
