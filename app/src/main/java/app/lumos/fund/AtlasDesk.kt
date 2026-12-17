package app.lumos.fund

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

internal data class RecallRun(val cards: List<AtlasCard>, val results: List<Boolean> = emptyList()) {
    val current get() = cards.getOrNull(results.size)
    val retry get() = results.indices.filterNot { results[it] }.map { cards[it] }
    val correct get() = results.count { it }
}

/** A single persisted value encodes both the screen and its exact destination. */
internal data class AtlasContinuation(val scene: AtlasScene, val card: AtlasCard? = null) {
    val title get() = card?.goal?.label ?: scene.title
    val subtitle get() = if (card == null) "第 ${scene.chapter} 章 · ${scene.code}" else "考点卡 · ${card.code}"
    val destination get() = card?.let { AtlasPage.Cue(it.code) } ?: AtlasPage.Section(scene.code)
}

internal sealed interface AtlasPage {
    data object Home : AtlasPage
    data class Chapter(val number: Int) : AtlasPage
    data class Section(val code: String) : AtlasPage
    data class Browse(val filter: AtlasFilter) : AtlasPage
    data object Labs : AtlasPage
    data class Experiment(val lab: AtlasLab) : AtlasPage
    data class Cue(val code: String) : AtlasPage
    data class Round(val run: RecallRun) : AtlasPage
}

/** UI state is changed on the owning scope. Archive calls run off the UI thread, in order.
 * No attempt is recorded on navigation, drawing a diagram, revealing an answer or taking a note. */
internal class AtlasDesk(
    private val archive: AtlasArchive,
    private val scope: CoroutineScope,
    private val alert: (String) -> Unit,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { LocalDate.now().toEpochDay() }
) {
    private val mutex = Mutex()
    private var snapshot by mutableStateOf(AtlasSnapshot())
    var ready by mutableStateOf(false); private set
    var readOnly by mutableStateOf(false); private set
    var saving by mutableStateOf(false); private set
    var day by mutableLongStateOf(clock()); private set
    val preferred get() = snapshot.preferences[PREF_COURSE]?.toIntOrNull()?.takeIf { it in Course.names } ?: 1
    val reading get() = snapshot.preferences[PREF_READING] == "1"
    private var stack by mutableStateOf<List<AtlasPage>>(listOf(AtlasPage.Home))
    val page get() = stack.last()
    val withinRound get() = stack.any { it is AtlasPage.Round }
    var launchId by mutableLongStateOf(0L); private set
    fun syncDay() { day = clock() }
    fun marks(course: Int) = snapshot.records[course].orEmpty()
    fun mark(card: AtlasCard) = marks(card.goal.course)[card.code] ?: AtlasMark()
    fun resume(book: AtlasBook): AtlasContinuation? {
        val raw = snapshot.preferences[cursorKey(book.course)] ?: return null
        if (raw.startsWith("s:")) return book.sceneIndex[raw.removePrefix("s:")]?.let { AtlasContinuation(it) }
        // Released 1.4.0 used an unprefixed value and only saved actual card visits.
        return book.byCode[raw.removePrefix("c:")]?.let { AtlasContinuation(it.scene, it) }
    }

    init {
        scope.coroutineContext[Job]?.invokeOnCompletion { archive.close() }
        reload()
    }

    fun reload() {
        ready = false
        scope.launch {
            mutex.withLock {
                try {
                    snapshot = withContext(io) {
                        Course.names.keys.forEach(StudyAtlas::book)
                        archive.read()
                    }
                    readOnly = false
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { readOnly = true }
                finally { ready = true }
            }
        }
    }

    fun backup(): List<AtlasEntry> = snapshot.entries()
    fun preview(entries: List<AtlasEntry>) = snapshot.newEntries(entries)

    /** Re-check conflicts at commit, not only when previewing. No partial imports. */
    fun restore(entries: List<AtlasEntry>, saved: (Int) -> Unit) {
        if (!ready || readOnly || saving) {
            alert("当前无法写入图解记录，请稍后重试。")
            return
        }
        saving = true
        scope.launch {
            try {
                val count = mutex.withLock {
                    val changes = preview(entries)
                    if (changes.isNotEmpty()) {
                        val updated = changes.fold(snapshot) { state, entry ->
                            state.withMark(entry.course, entry.code, entry.mark)
                        }
                        withContext(io) { archive.addAll(changes) }
                        snapshot = updated
                    }
                    changes.size
                }
                saved(count)
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { alert("导入未完成，原记录已保留。请检查剩余空间。") }
            finally { saving = false }
        }
    }

    fun reset() {
        stack = listOf(AtlasPage.Home)
        launchId++
    }

    fun go(next: AtlasPage) {
        // A diagram may already be the parent of a running round. Reopening it as a hint
        // must not pop that round; only unwind duplicate pages within the active flow.
        val anchor = if (next == AtlasPage.Home) 0 else stack.indexOfLast { it is AtlasPage.Round }.coerceAtLeast(0)
        val branch = stack.drop(anchor)
        val index = branch.indexOf(next)
        stack = when {
            index >= 0 -> stack.take(anchor + index + 1)
            branch.size >= 24 -> stack.take(anchor + 1) + branch.takeLast(22) + next
            else -> stack + next
        }
    }

    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack = stack.dropLast(1)
        return true
    }

    fun begin(cards: List<AtlasCard>) {
        val course = cards.firstOrNull()?.goal?.course ?: return
        val run = RecallRun(cards.filter { it.goal.course == course }.distinctBy { it.code }.take(5))
        val base = stack.takeWhile { it !is AtlasPage.Round }
        stack = base + AtlasPage.Round(run)
    }

    /** Browsing preferences may update immediately. The independent mark write below is acknowledged first. */
    private fun prefer(key: String, value: String) {
        if (!ready || snapshot.preferences[key] == value) return
        snapshot = snapshot.withPreference(key, value)
        if (readOnly) return
        scope.launch {
            mutex.withLock {
                try { withContext(io) { archive.prefer(key, value) } }
                catch (cancel: CancellationException) { throw cancel }
                catch (_: Exception) { alert("本次浏览位置或显示偏好未能保存。") }
            }
        }
    }

    fun choose(course: Int) {
        if (course !in Course.names || course == preferred) return
        reset()
        prefer(PREF_COURSE, course.toString())
    }
    fun toggleReading() = prefer(PREF_READING, if (reading) "0" else "1")
    fun visit(card: AtlasCard) {
        if (!withinRound) prefer(cursorKey(card.goal.course), "c:" + card.code)
    }
    fun visit(scene: AtlasScene) {
        if (!withinRound) prefer(cursorKey(scene.course), "s:" + scene.code)
    }

    private fun change(card: AtlasCard, next: AtlasMark, saved: () -> Unit) {
        if (!ready || saving) return
        if (readOnly) { alert("学习记录暂不可写，请在图解首页重试。"); return }
        val course = card.goal.course
        val origin = page
        saving = true
        scope.launch {
            try {
                mutex.withLock {
                    withContext(io) { archive.write(course, card.code, next) }
                    snapshot = snapshot.withMark(course, card.code, next)
                }
                if (page === origin) saved()
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { alert("没有保存成功，请检查剩余空间后重试。") }
            finally { saving = false }
        }
    }

    fun pin(card: AtlasCard) = change(card, mark(card).copy(pinned = !mark(card).pinned)) {}
    fun writeNote(card: AtlasCard, value: String, saved: () -> Unit = {}) {
        if (value.length <= ATLAS_NOTE_LIMIT) change(card, mark(card).copy(note = value.trim()), saved)
    }

    fun rate(card: AtlasCard, known: Boolean, saved: () -> Unit = {}) {
        val round = page as? AtlasPage.Round
        if (round != null && round.run.current != card) return
        syncDay()
        change(card, mark(card).rate(day, known)) {
            if (round != null) {
                val updated = round.run.copy(results = round.run.results + known)
                stack = stack.dropLast(1) + AtlasPage.Round(updated)
            }
            saved()
        }
    }
}
