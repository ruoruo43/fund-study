package app.lumos.fund

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class BankCategory(val name: String, val unit: String, val icon: ImageVector, val filter: Int)

private val categories by lazy {
    listOf(
        BankCategory("经典母题", "章", StudyIcons.star, 1),
        BankCategory("历年真题", "套", StudyIcons.files, 2),
        BankCategory("章节练习", "章", StudyIcons.libraryBig, 1),
        BankCategory("模拟试卷", "套", StudyIcons.timer, 2),
        BankCategory("知识点练习", "章", StudyIcons.bookOpenCheck, 1),
        BankCategory("高频考点", "组", StudyIcons.target, 1),
        BankCategory("高频错题", "组", StudyIcons.notebookPen, 3)
    )
}

@Composable
private fun RowScope.BankAction(
    label: String, icon: ImageVector, tint: Color, background: Color, count: Int? = null, click: () -> Unit
) {
    Column(Modifier.weight(1f).clip(controlShape).clickable(role = Role.Button, onClick = click)
        .padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BadgeIcon(icon, background, tint, 41)
        Spacer(Modifier.height(5.dp))
        Text(label, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = Ink)
        if (count != null) Hint(if (count == 0) "暂无" else "$count 题")
        else Hint("优先新题")
    }
}

/** The date is local to the phone. Re-evaluate at midnight and after clock changes. */
@Composable
private fun TodayCard(vm: StudyModel) {
    val date = vm.currentDay
    val compact = compactStudyWidth()
    LaunchedEffect(vm) {
        while (true) {
            val now = ZonedDateTime.now()
            vm.refreshDate()
            val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            delay(Duration.between(now, midnight).toMillis().coerceIn(500, 60_000))
        }
    }
    val round = vm.daily?.takeIf { it.day == date.toEpochDay() }
    val total = round?.slots?.size ?: minOf(DailyPractice.SIZE, vm.subject?.eligible?.size ?: 0)
    val picks = round?.attempts.orEmpty()
    val done = picks.values.count { it.isNotBlank() }
    val complete = total > 0 && done == total
    val correct = if (complete && round != null) {
        val keys = vm.subject?.keys.orEmpty()
        round.slots.indices.count { picks[it] == keys[round.slots[it].qid] }
    } else 0
    val label = when {
        complete -> "查看结果"
        round != null -> "继续答题"
        else -> "开始答题"
    }
    val colors = if (isNight) listOf(Color(0xff30376f), Color(0xff443c86))
        else listOf(Color(0xff3847c2), Color(0xff5950d8))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Brush.linearGradient(colors))
        .clickable(enabled = total > 0, role = Role.Button, onClickLabel = label, onClick = vm::dailyPractice)
        .padding(horizontal = 17.dp, vertical = 17.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!compact) {
                        Icon(StudyIcons.calendarDays, null, Modifier.size(19.dp), tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(Course.DAILY, fontSize = if (compact) 18.sp else 20.sp, lineHeight = 28.sp, color = Color.White,
                        fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(5.dp))
                val info = when {
                    total == 0 -> "本科目暂无可用试题"
                    round == null -> "随机抽取 $total 题"
                    complete && compact -> "答对 $correct / $total 题"
                    complete -> "已完成 · 答对 $correct 题"
                    else -> "已答 $done / $total 题"
                }
                val day = "${date.monthValue} 月 ${date.dayOfMonth} 日"
                Text(if (compact) "$day\n$info" else "$day · $info", color = Color(0xffefefff),
                    fontSize = 13.sp, lineHeight = 20.sp)
            }
            if (total > 0) Row(Modifier.clip(CircleShape).background(Color.White)
                .padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = Deep)
                if (!compact) {
                    Spacer(Modifier.width(3.dp))
                    Icon(StudyIcons.arrowRight, null, Modifier.size(16.dp), tint = Deep)
                }
            }
        }
        if (round != null) Row(Modifier.fillMaxWidth().padding(top = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(total) { index ->
                val fill = when (picks[index]) {
                    null -> Color.White.copy(alpha = .22f)
                    "" -> Color.White.copy(alpha = .52f)
                    else -> Color.White
                }
                Spacer(Modifier.weight(1f).height(4.dp).background(fill, CircleShape))
            }
        }
    }
}

@Composable
fun Bank(vm: StudyModel) {
    val data = vm.subject ?: return
    val stats = vm.totals
    val notes = vm.notes.entries
    val noteCount = remember(data, notes) { notes.keys.count { it in data.byId } }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val visible = remember(data, filter) {
        categories.filter { it.name in data.byCategory && (filter == 0 || it.filter == filter) }
    }
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 685.dp) 2 else 1
        LazyColumn(state = state, contentPadding = feedPadding, modifier = Modifier.fillMaxSize()) {
            item(key = "dashboard") {
                Row(Modifier.fillMaxWidth().heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Heading("题库", 26) }
                    Hint("已练 ${stats.answered} / ${data.all.size} 题", color = Pine)
                }
                Track(stats.answered.toFloat() / data.all.size.coerceAtLeast(1),
                    Modifier.padding(top = 7.dp, bottom = 17.dp), height = 4)
                TodayCard(vm)
                if (vm.lastTitle.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    val title = vm.lastTitle.removePrefix("【新版母题】").trimStart()
                    val detail = if (title != vm.lastTitle) "经典母题 · 第 ${vm.lastNumber} 题" else "第 ${vm.lastNumber} 题"
                    ResumeRow("继续练习", title, detail, vm::resume)
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
                    BankAction("随手练", StudyIcons.zap, Pine, Mist, click = vm::quick)
                    BankAction("错题本", StudyIcons.wrong, Coral, Peach, stats.mistakes) { vm.openCollection(QuestionGroup.Mistakes) }
                    BankAction("收藏", StudyIcons.bookmark, Amber, cream, stats.favorites) { vm.openCollection(QuestionGroup.Favorites) }
                    BankAction("笔记", StudyIcons.notebookPen, Ocean, Sky, noteCount) { vm.openCollection(QuestionGroup.Notes) }
                }
                ChipRail(listOf("全部", "按考点", "整卷", "专项"), filter) {
                    filter = it
                    scope.launch { state.scrollToItem(0) }
                }
                Spacer(Modifier.height(4.dp))
            }
            items(visible.chunked(columns), key = { entries -> entries.joinToString { it.name } }) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    row.forEach { item ->
                        val papers = data.byCategory.getValue(item.name)
                        val total = remember(papers) { papers.sumOf { it.count } }
                        val done = remember(papers, stats.papers) { papers.sumOf { stats.papers[it.id] ?: 0 } }
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth().clip(controlShape).clickable { vm.papers(item.name) }
                                .padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(item.icon, null, Modifier.size(24.dp), tint = Pine)
                                Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                                    Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp, color = Ink)
                                    Spacer(Modifier.height(3.dp))
                                    Hint("${papers.size} ${item.unit} · $total 题")
                                }
                                if (done > 0) Hint("已练 $done", Modifier.padding(end = 8.dp), Pine)
                                Icon(StudyIcons.chevronRight, null, Modifier.size(17.dp), tint = Muted)
                            }
                            HorizontalDivider(Modifier.padding(start = 37.dp), color = Line, thickness = .7.dp)
                        }
                    }
                    if (columns == 2 && row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item { Hint("同一道题在不同卷中共享记录，总进度只计一次。", Modifier.padding(top = 16.dp)) }
        }
    }
}
