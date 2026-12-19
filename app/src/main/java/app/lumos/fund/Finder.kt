package app.lumos.fund

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*

/** Key the producer as well as the result, so a new query cannot briefly show old hits. */
@Composable
internal fun <T> lookup(
    course: Int, word: String, retry: Int, notes: Map<String, String> = emptyMap(),
    load: suspend () -> T
): Result<T>? = key(course, word, retry, notes) {
    val response by produceState<Result<T>?>(null) {
        if (word.isNotBlank()) {
            delay(if (word.trim().length <= 1) 100L else 60L)
            value = try {
                Result.success(withContext(Dispatchers.IO) { load() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    response
}

@Composable
internal fun SearchRetry(retry: () -> Unit) {
    TextButton(onClick = retry, modifier = Modifier.padding(horizontal = 12.dp)) {
        Text("检索未完成，点此重试", color = Coral)
    }
}

@Composable
fun FinderScreen(vm: StudyModel) {
    val data = vm.subject ?: return
    val notes = vm.notes.entries
    var word by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable(word) { mutableIntStateOf(-1) }
    var retry by remember { mutableIntStateOf(0) }
    val request = lookup(data.course, word, retry, notes) { vm.library.search.results(data, word, notes) }
    val results = request?.getOrNull()
    val tab = if (selected >= 0) selected else results?.firstTab ?: 0
    Column {
        Top("搜索", vm::back, Course.names.getValue(vm.course))
        Column(Modifier.padding(horizontal = 18.dp)) {
            SearchBox(word, "搜索试题、知识点或笔记") { word = it }
            Spacer(Modifier.height(9.dp))
            when {
                word.isBlank() -> {
                    Hint("用空格分隔多个关键词，可缩小范围。")
                    Subhead("常用关键词")
                    val words = if (data.course == 1) listOf("基金概述", "申购", "合规管理", "信息披露")
                        else listOf("估值", "募集", "投资退出", "DPI", "内部收益率")
                    ChipRail(words, -1) { word = words[it] }
                }
                results != null -> ChipRail(
                    listOf("试题 ${results.questions.size}", "知识点 ${results.lessons.size}", "笔记 ${results.notes.size}"),
                    tab
                ) { selected = it }
                request?.isFailure == true -> SearchRetry { retry++ }
                else -> LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        if (results != null) key(word, tab) {
            val questions = results.questions
            val topics = results.lessons
            val matches = results.notes
            val query = remember(word) { SearchQuery(word) }
            LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                when (tab) {
                    0 -> {
                        if (questions.isNotEmpty()) item {
                            Primary("练习匹配的 ${questions.size} 道题", { vm.practice("搜题练习", questions) })
                        } else item { Placeholder("没有匹配的试题") }
                        itemsIndexed(questions, key = { _, q -> q.qid }) { i, row ->
                            TrainingRow(row.short, row.hint) { vm.practice("搜题练习", questions, i) }
                        }
                    }
                    1 -> {
                        if (topics.isEmpty()) item { Placeholder("没有匹配的知识点") }
                        items(topics, key = { it.id }) { topic -> TopicItem(vm, topic, topics, word) }
                    }
                    2 -> {
                        if (matches.isEmpty()) item { Placeholder("没有匹配的笔记") }
                        items(matches, key = { it.id }) { hit ->
                            val question = hit.question
                            val topic = hit.topic
                            val title = if (topic != null) "知识点 · " + topic.title else "试题 · " + question?.short.orEmpty()
                            TrainingRow(title, query.excerpt(hit.text)) {
                                if (topic != null) vm.read(topic)
                                else if (question != null) vm.practice("试题笔记", listOf(question))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrainingRow(title: String, meta: String, action: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().clip(controlShape).clickable(onClick = action).padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 13.dp)) {
                Text(title, fontSize = 16.sp, color = Ink, lineHeight = 25.sp, fontWeight = FontWeight.Medium,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (meta.isNotEmpty()) Text(meta, Modifier.padding(top = 5.dp), fontSize = 13.sp, color = Muted,
                    lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(StudyIcons.chevronRight, null, Modifier.size(17.dp), tint = Muted)
        }
        HorizontalDivider(color = Line, thickness = .7.dp)
    }
}
