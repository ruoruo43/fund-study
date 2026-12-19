package app.lumos.fund

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
        .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(40.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(21.dp), tint = tint)
        }
        Spacer(Modifier.height(5.dp))
        Text(label, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = Ink,
            textAlign = TextAlign.Center)
        val caption = if (count == null) "优先新题" else "$count 题"
        Text(caption, color = Muted, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
    }
}

/** The date is local to the phone. Re-evaluate at midnight and after clock changes. */
@Composable
private fun TodayCard(vm: StudyModel, modifier: Modifier = Modifier) {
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
    val night = isNight
    val ink = if (night) Color(0xfff4f8ff) else Color(0xff0f315a)
    val sub = if (night) Color(0xffcfdefa) else Color(0xff224771)
    val sea = if (night) Color(0xff061b3f) else Color(0xffdceffc)
    val status = when {
        total == 0 -> "暂无可用试题"
        round == null -> "随机抽取 $total 题"
        complete -> "已完成 · 答对 $correct 题"
        else -> "已答 $done / $total 题"
    }
    val dateLabel = "${date.monthValue} 月 ${date.dayOfMonth} 日"
    BoxWithConstraints(modifier.fillMaxWidth().clip(cardShape).background(sea)
        .clickable(enabled = total > 0, role = Role.Button, onClickLabel = label, onClick = vm::dailyPractice),
        contentAlignment = Alignment.CenterStart) {
        // The artwork is a 5:2 panorama. On wide layouts keep the island intact on the right.
        val wide = maxWidth > 470.dp
        val tall = compact || maxWidth < 340.dp
        val height = (maxWidth / 2.28f).coerceIn(if (tall) 158.dp else 148.dp, 190.dp)
        Image(
            painterResource(if (night) R.drawable.island_night else R.drawable.island_day),
            contentDescription = null, modifier = Modifier.matchParentSize(),
            contentScale = if (wide) ContentScale.FillHeight else ContentScale.Crop,
            alignment = if (wide) Alignment.CenterEnd else Alignment.Center
        )
        val veil = when { tall -> .96f; wide -> 1f; else -> .70f }
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to sea.copy(alpha = veil), .30f to sea.copy(alpha = if (tall || wide) .85f else .35f),
            .64f to sea.copy(alpha = 0f)
        )))
        Column(Modifier.fillMaxWidth(if (tall) .71f else .65f).heightIn(min = height)
            .padding(start = if (tall) 16.dp else 20.dp, top = 11.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.Center) {
            Text(Course.DAILY, Modifier.semantics { heading() }, color = ink, fontSize = if (tall) 23.sp else 26.sp,
                lineHeight = 33.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(if (tall && complete) "$dateLabel · 答对 $correct 题" else "$dateLabel · $status", fontSize = if (tall) 12.sp else 13.sp, lineHeight = 19.sp,
                color = sub, fontWeight = FontWeight.Medium)
            if (total > 0) {
                Spacer(Modifier.height(13.dp))
                Row(Modifier.clip(CircleShape).background(if (night) Color(0xffd5e5ff) else Color(0xff2252c2))
                    .padding(start = 17.dp, end = 14.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    val onButton = if (night) Color(0xff122f68) else Color.White
                    Text(label, fontWeight = FontWeight.Bold, color = onButton, fontSize = 15.sp, lineHeight = 21.sp)
                    Spacer(Modifier.width(7.dp))
                    Icon(StudyIcons.arrowRight, null, Modifier.size(17.dp), tint = onButton)
                }
            }
        }
    }
}

@Composable
private fun PracticeShortcuts(vm: StudyModel, stats: PracticeTotals, noteCount: Int, modifier: Modifier = Modifier) {
    StudyPanel(modifier) {
        if (vm.lastTitle.isNotBlank()) {
            val title = vm.lastTitle.removePrefix("【新版母题】").trimStart()
            val detail = if (title != vm.lastTitle && !compactStudyWidth()) "经典母题 · 第 ${vm.lastNumber} 题" else "第 ${vm.lastNumber} 题"
            ResumeRow("继续练习", title, detail, vm::resume)
            HorizontalDivider(Modifier.padding(horizontal = 15.dp), thickness = .65.dp, color = Line)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp)) {
            BankAction("随手练", StudyIcons.zap, Pine, Mist, click = vm::quick)
            BankAction("错题本", StudyIcons.wrong, Coral, Peach, stats.mistakes) { vm.openCollection(QuestionGroup.Mistakes) }
            BankAction("收藏", StudyIcons.bookmark, Amber, cream, stats.favorites) { vm.openCollection(QuestionGroup.Favorites) }
            BankAction("笔记", StudyIcons.notebookPen, Seaglass, Lagoon, noteCount) { vm.openCollection(QuestionGroup.Notes) }
        }
    }
}

@Composable
private fun CategoryLine(item: BankCategory, papers: List<ExamPaper>, completed: Map<String, Int>,
                         action: () -> Unit) {
    val total = remember(papers) { papers.sumOf { it.count } }
    val done = remember(papers, completed) { papers.sumOf { completed[it.id] ?: 0 } }
    val color = when (item.filter) { 2 -> Seaglass; 3 -> Coral; else -> Pine }
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = action).padding(horizontal = 15.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(item.icon, null, Modifier.size(24.dp), tint = color)
        Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
            Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp, color = Ink)
            Spacer(Modifier.height(3.dp))
            Hint("${papers.size} ${item.unit} · $total 题")
        }
        if (done > 0) {
            if (done == total) Icon(StudyIcons.circleCheck, "已练完", Modifier.size(19.dp), tint = Good)
            else Hint("已练 $done", color = Pine)
            Spacer(Modifier.width(6.dp))
        }
        Icon(StudyIcons.chevronRight, null, Modifier.size(17.dp), tint = Muted)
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
        val wide = maxWidth >= 685.dp
        LazyColumn(state = state, contentPadding = feedPadding, modifier = Modifier.fillMaxSize()) {
            item(key = "practice") {
                if (wide) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        val minHeight = if (vm.lastTitle.isBlank()) 148.dp else 186.dp
                        TodayCard(vm, Modifier.weight(1.1f).heightIn(min = minHeight))
                        PracticeShortcuts(vm, stats, noteCount, Modifier.weight(1f))
                    }
                } else {
                    TodayCard(vm)
                    Spacer(Modifier.height(12.dp))
                    PracticeShortcuts(vm, stats, noteCount)
                }
            }
            item(key = "categories") {
                Row(Modifier.fillMaxWidth().padding(start = 3.dp, end = 3.dp, top = 18.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Heading("分类练习", 20) }
                    Hint("已练 ${stats.answered} / ${data.all.size} 题", color = Pine)
                }
                Track(stats.answered.toFloat() / data.all.size.coerceAtLeast(1),
                    Modifier.padding(start = 3.dp, end = 3.dp, top = 8.dp), height = 4)
                ChipRail(listOf("全部", "按考点", "整卷", "专项"), filter) {
                    filter = it
                    scope.launch { state.scrollToItem(1) }
                }
                Spacer(Modifier.height(5.dp))
                if (visible.isEmpty()) Placeholder("暂无可用试卷")
                else {
                    val columns = if (wide) 2 else 1
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        for (column in 0 until columns) {
                            val entries = visible.filterIndexed { i, _ -> i % columns == column }
                            if (entries.isEmpty()) Spacer(Modifier.weight(1f)) else StudyPanel(Modifier.weight(1f)) {
                                entries.forEachIndexed { index, item ->
                                    if (index != 0) HorizontalDivider(Modifier.padding(start = 52.dp, end = 15.dp),
                                        color = Line, thickness = .65.dp)
                                    CategoryLine(item, data.byCategory.getValue(item.name), stats.papers) {
                                        vm.papers(item.name)
                                    }
                                }
                            }
                        }
                    }
                }
                Hint("同一道题在不同卷中共享记录，总进度只计一次。", Modifier.padding(top = 14.dp, start = 3.dp))
            }
        }
    }
}
