package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun AtlasMark.nextLabel(day: Long): String {
    if (!rated) return "还没自评"
    if (due(day)) return "待回忆"
    if (dueDay == day + 1) return "明天回忆"
    val date = LocalDate.ofEpochDay(dueDay)
    return "${date.monthValue} 月 ${date.dayOfMonth} 日回忆"
}

@Composable internal fun RecallView(
    vm: StudyModel, book: AtlasBook, card: AtlasCard, run: RecallRun?, back: () -> Unit
) {
    val desk = vm.atlas
    val mark = desk.mark(card)
    val note = mark.note
    val rating = run != null
    var edit by rememberSaveable { mutableStateOf(false) }
    var reveal by rememberSaveable(desk.day) { mutableStateOf(false) }
    var recorded by rememberSaveable(desk.day) { mutableStateOf(false) }
    LaunchedEffect(card.goal.key) { desk.visit(card) }
    val size = vm.readingSize
    Top(if (rating) "回忆 ${run!!.results.size + 1} / ${run.cards.size}" else "考点卡", back,
        "${Course.label(book.course)} · ${card.code}") {
        Tool(StudyIcons.notebookPen, if (note.isEmpty()) "写笔记" else "编辑笔记", if (note.isEmpty()) Muted else Pine) {
            edit = true
        }
        IconToggleButton(checked = mark.pinned, enabled = !desk.saving && !desk.readOnly, onCheckedChange = { desk.pin(card) }) {
            Icon(if (mark.pinned) StudyIcons.circleCheck else StudyIcons.bookmark, if (mark.pinned) "取消收藏" else "收藏考点",
                tint = if (mark.pinned) Pine else Muted, modifier = Modifier.size(23.dp))
        }
    }
    if (run != null) Track(run.results.size.toFloat() / run.cards.size, Modifier.padding(horizontal = 19.dp), height = 4)
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SmallFlag("考纲 · ${card.goal.ability}")
                if (Outline.isNew(card.goal) || Outline.updated(card.goal)) {
                    Spacer(Modifier.width(7.dp))
                    SmallFlag(if (Outline.isNew(card.goal)) "新增" else "调整", Amber, cream)
                }
                Spacer(Modifier.weight(1f))
                Hint(mark.nextLabel(desk.day), color = if (mark.due(desk.day)) Amber else Muted)
            }
        }
        item { Heading(card.goal.label, 23) }
        item {
            Column(Modifier.fillMaxWidth().background(Mist, cardShape).padding(17.dp)) {
                Hint("先试着用自己的话回答", color = Pine)
                Spacer(Modifier.height(8.dp))
                SelectionContainer {
                    Text(card.question, fontSize = (size + 2).sp, lineHeight = (size + 13).sp, color = Ink,
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (!reveal) {
            item {
                Column {
                    Primary("查看思路", { reveal = true })
                    Hint("翻看不计次数。自评只安排下次回忆，不影响题库正确率。", Modifier.padding(top = 9.dp))
                }
            }
        } else {
            item {
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(StudyIcons.lightbulb, null, Modifier.size(19.dp), tint = Good)
                        Spacer(Modifier.width(5.dp))
                        Text("参考思路", fontWeight = FontWeight.Bold, color = Good, fontSize = 16.sp, lineHeight = 25.sp)
                    }
                    Spacer(Modifier.height(5.dp))
                    SelectionContainer {
                        Text(card.explanation, fontSize = size.sp, lineHeight = (size + 11).sp, color = Ink)
                    }
                }
            }
            item {
                if (recorded) {
                    Row(Modifier.fillMaxWidth().background(RightBg, controlShape).padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(StudyIcons.circleCheck, null, Modifier.size(21.dp), tint = Good)
                        Hint("自评已保存 · " + mark.nextLabel(desk.day), Modifier.padding(start = 8.dp), Good)
                    }
                } else {
                    RateButtons(desk, card) { if (run == null) recorded = true }
                }
            }
            card.reference?.let { reference ->
                item {
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    Group {
                        EntryRow(reference.title, "考点补充 · 结合适用时间阅读",
                            trailing = if (expanded) "收起" else "展开") { expanded = !expanded }
                        if (expanded) SelectionContainer {
                            Text(reference.text, Modifier.padding(start = 15.dp, end = 15.dp, bottom = 15.dp),
                                fontSize = size.sp, lineHeight = (size + 10).sp, color = Ink)
                        }
                    }
                }
            }
        }
        item {
            Group {
                EntryRow("看图 · ${card.scene.title}", card.scene.focus, { BadgeIcon(StudyIcons.cards, Mist, Pine) }) {
                    desk.go(AtlasPage.Section(card.scene.code))
                }
                card.lab?.let { lab ->
                    DividerLine()
                    EntryRow("实验 · ${lab.title}", lab.prompt, { BadgeIcon(StudyIcons.graph, Sky, Ocean) }) {
                        desk.go(AtlasPage.Experiment(lab))
                    }
                }
            }
        }
        if (reveal || run == null) item {
            Column {
                Subhead("我的笔记", if (note.isBlank()) "写笔记" else "编辑") { edit = true }
                if (note.isBlank()) Hint("记下容易混淆的地方，下一次用自己的话复述。")
                else if (!reveal) Hint("已写笔记，查看思路后显示。")
                else SelectionContainer {
                    Text(note, Modifier.fillMaxWidth().background(Wash, controlShape).padding(14.dp), color = Ink,
                        fontSize = size.sp, lineHeight = (size + 10).sp)
                }
            }
        }
        if (vm.installed && (reveal || run == null)) item { LinkedMaterial(vm, card) }
        if (reveal) item {
            Column {
                Subhead("核对来源")
                Hint("图解与答案为自学整理。考纲规定范围和能力要求，不提供这些自评题的官方答案。")
                card.sources().forEach { SourceLink(it.title, it.url) }
            }
        }
        if (run == null) item {
            val remaining = book.byScene.getValue(card.scene.code)
            val next = remaining.getOrNull(remaining.indexOf(card) + 1)
            if (next != null) Primary("下一个 · ${next.goal.label}", { desk.go(AtlasPage.Cue(next.code)) })
            else RecallGroup(desk, remaining, "本节")
        }
    }
    if (edit) NoteEditor(desk, card) { edit = false }
}

@Composable private fun RateButtons(desk: AtlasDesk, card: AtlasCard, saved: () -> Unit) {
    val mark = desk.mark(card)
    val ready = !desk.saving && !desk.readOnly
    val next = mark.rate(desk.day, true).nextLabel(desk.day)
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            OutlinedButton(onClick = { desk.rate(card, false, saved) }, enabled = ready, shape = controlShape,
                modifier = Modifier.weight(1f).heightIn(min = 54.dp), contentPadding = PaddingValues(9.dp)) {
                Text("还没想起", fontSize = 16.sp, lineHeight = 23.sp, textAlign = TextAlign.Center)
            }
            Primary("能说清", { desk.rate(card, true, saved) }, Modifier.weight(1f), enabled = ready)
        }
        Hint(when {
            desk.readOnly -> "当前为只读模式，请回到地图首页重试。"
            desk.saving -> "正在保存…"
            else -> "还没想起：本轮后再看。能说清：$next。"
        }, Modifier.padding(top = 7.dp))
    }
}

@Composable private fun NoteEditor(desk: AtlasDesk, card: AtlasCard, close: () -> Unit) {
    val original = desk.mark(card).note
    var draft by rememberSaveable { mutableStateOf(original) }
    val changed = draft.trim() != original
    AlertDialog(onDismissRequest = { if (!changed && !desk.saving) close() },
        title = { Heading("我的笔记", 20) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Hint("${card.code} · ${card.goal.label}")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = draft, onValueChange = { if (it.length <= ATLAS_NOTE_LIMIT) draft = it },
                    modifier = Modifier.fillMaxWidth(), minLines = 4, maxLines = 8, shape = controlShape,
                    placeholder = { Text("用自己的话记下关键区别…") }, enabled = !desk.saving,
                    supportingText = { Text("仅存本机  ·  ${draft.length}/$ATLAS_NOTE_LIMIT") })
                if (desk.readOnly) Hint("记录暂时不可写。", color = Amber)
            }
        },
        confirmButton = {
            TextButton(onClick = { desk.writeNote(card, draft, close) }, enabled = changed && !desk.readOnly && !desk.saving) {
                Text(if (draft.isBlank() && original.isNotBlank()) "清空并保存" else "保存")
            }
        },
        dismissButton = { TextButton(onClick = close, enabled = !desk.saving) { Text(if (changed) "放弃修改" else "关闭") } })
}

@Composable internal fun RecallSummary(desk: AtlasDesk, run: RecallRun, back: () -> Unit) {
    Top("本轮回顾", back)
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(RightBg, cardShape).padding(18.dp)) {
                Hint("自主回忆 · ${run.cards.size} 张", color = Good)
                Heading("能说清 ${run.correct} 张", 24)
                Track(run.correct.toFloat() / run.cards.size, Modifier.padding(vertical = 12.dp),
                    tint = Good, base = Good.copy(.15f))
                Text(if (run.retry.isEmpty()) "这一组已完成，下一次到期时会自动排在前面。"
                    else "还有 ${run.retry.size} 张没想起。先看图解再复述，它们仍会留在待回忆里。",
                    color = Ink, fontSize = 16.sp, lineHeight = 25.sp)
            }
        }
        if (run.retry.isNotEmpty()) {
            item { Primary("再回忆这 ${run.retry.size} 张", { desk.begin(run.retry) }) }
            items(run.retry, key = { it.code }) { CueRow(desk, it) }
        }
        item {
            OutlinedButton(onClick = { desk.go(AtlasPage.Home) }, shape = controlShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text("回到学习地图") }
        }
        item { Hint("回忆间隔按 1、3、7、14、30 天递增。提前回看不会延后到期日；没想起时从今天重新开始。") }
    }
}

@Composable private fun LinkedMaterial(vm: StudyModel, card: AtlasCard) {
    val data = vm.subject?.takeIf { it.course == card.goal.course } ?: return
    val material by produceState<AtlasMaterial?>(null, data, card.goal.key) {
        value = withContext(Dispatchers.Default) { vm.library.atlasMaterial(data, card) }
    }
    val links = material ?: return
    if (links.topics.isEmpty() && links.spots.isEmpty()) return
    Column {
        Subhead("回到个人学习库")
        Group {
            links.topics.forEachIndexed { i, topic ->
                if (i > 0) DividerLine()
                EntryRow(topic.title, topic.section, { BadgeIcon(StudyIcons.book, RightBg, Good) }) {
                    vm.read(topic, links.topics)
                }
            }
            if (links.spots.isNotEmpty()) {
                if (links.topics.isNotEmpty()) DividerLine()
                EntryRow("练习 ${links.spots.size} 题", if (links.exact) "按同名标签匹配" else "按关键词推荐，可能涉及相邻知识点",
                    { BadgeIcon(StudyIcons.quiz, lilac, Plum) }) {
                    vm.practice("图解 · ${card.goal.label}", links.spots)
                }
            }
        }
    }
}
