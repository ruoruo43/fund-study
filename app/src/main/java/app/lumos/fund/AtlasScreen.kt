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
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.vector.ImageVector

/** Shared destination. A fresh install can study without a private bundle or a network connection. */
@Composable internal fun AtlasScreen(vm: StudyModel, standalone: Boolean = false) {
    val reading = vm.atlas.reading && vm.atlas.page is AtlasPage.Section
    val pack = LocalPack.current
    MaterialTheme(typography = if (reading) MaterialTheme.typography else studyType) {
        CompositionLocalProvider(LocalPack provides if (reading) pack else null, LocalTextStyle provides
            if (reading) LocalTextStyle.current else studyType.bodyLarge.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif)) {
            AtlasStack(vm, standalone)
        }
    }
}

@Composable private fun AtlasStack(vm: StudyModel, standalone: Boolean) {
    val desk = vm.atlas
    if (!desk.ready) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(32.dp))
        }
        return
    }
    val book = StudyAtlas.book(if (vm.installed) vm.course else desk.preferred)
    val page = desk.page
    BackHandler(enabled = page != AtlasPage.Home) { desk.back() }
    val back = { if (!desk.back()) vm.back() }
    key(book.course, desk.launchId) {
        val holder = rememberSaveableStateHolder()
        val id = when {
            page is AtlasPage.Round -> "round"
            desk.withinRound -> "hint/" + page.toString()
            else -> page.toString()
        }
        holder.SaveableStateProvider(id) {
            Column(Modifier.fillMaxSize()) {
                when (page) {
                    AtlasPage.Home -> AtlasHome(vm, book, standalone)
                    is AtlasPage.Chapter -> AtlasChapterView(vm, book, page.number, back)
                    is AtlasPage.Section -> AtlasSectionView(vm, book, book.sceneIndex.getValue(page.code), back)
                    is AtlasPage.Browse -> AtlasBrowser(desk, book, page.filter, back)
                    AtlasPage.Labs -> ExperimentList(desk, book, back)
                    is AtlasPage.Experiment -> ExperimentView(vm, book, page.lab, back)
                    is AtlasPage.Cue -> RecallView(vm, book, book.byCode.getValue(page.code), null, back)
                    is AtlasPage.Round -> {
                        val current = page.run.current
                        if (current == null) RecallSummary(desk, page.run, back)
                        else key(current.code, page.run.results.size) {
                            RecallView(vm, book, current, page.run, back)
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun atlasRoute(desk: AtlasDesk, book: AtlasBook): AtlasRoute {
    val marks = desk.marks(book.course)
    val day = desk.day
    return remember(marks, day, book) { book.route(marks, day) }
}

@Composable internal fun AtlasPicker(items: List<String>, selected: Int, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup().clip(controlShape).background(Wash).padding(4.dp)) {
        items.forEachIndexed { i, label ->
            val on = selected == i
            Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(RoundedCornerShape(11.dp))
                .background(if (on) SurfaceBase else Color.Transparent)
                .selectable(on, role = Role.Tab) { change(i) }.padding(horizontal = 5.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center) {
                Text(label, color = if (on) Pine else Muted, textAlign = TextAlign.Center,
                    fontSize = 15.sp, lineHeight = 21.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

@Composable internal fun SmallFlag(label: String, ink: Color = Pine, background: Color = Mist) {
    Text(label, Modifier.background(background, RoundedCornerShape(7.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
        fontSize = 12.sp, lineHeight = 18.sp, color = ink, fontWeight = FontWeight.Medium)
}

@Composable internal fun AtlasNumber(label: String, ink: Color, bg: Color) {
    Box(Modifier.size(41.dp).background(bg, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
        Text(label, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = ink)
    }
}

@Composable private fun AtlasHome(vm: StudyModel, book: AtlasBook, standalone: Boolean) {
    val desk = vm.atlas
    val plan = atlasRoute(desk, book)
    val resume = desk.resume(book)
    val chapterTarget = resume ?: plan.batch.firstOrNull() ?: book.cards.first()
    val pending = vm.subject?.let { data ->
        val records = vm.records
        remember(data, book, records) { pendingSections(data, book, records) }
    }.orEmpty()
    val search = { desk.go(AtlasPage.Browse(AtlasFilter.All)) }
    if (standalone) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 19.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            BrandMark()
            Spacer(Modifier.width(9.dp))
            Box(Modifier.weight(1f)) { Heading("知屿", 22) }
            Tool(StudyIcons.search, "搜索考点和笔记", click = search)
            Tool(StudyIcons.settings, "设置") { vm.push(Screen.Settings) }
        }
    } else Top("章节图解", vm::back, Course.label(book.course)) {
        Tool(StudyIcons.search, "搜索考点和笔记", click = search)
    }
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (!vm.installed) item {
            AtlasPicker(listOf("科目一", "科目三"), if (book.course == 1) 0 else 1) { desk.choose(if (it == 0) 1 else 3) }
        }
        if (desk.readOnly) item {
            Column(Modifier.fillMaxWidth().background(cream, controlShape).padding(12.dp)) {
                Hint("图解可以继续看。收藏、笔记和自评暂时无法保存。", color = Amber)
                TextButton(onClick = desk::reload) { Text("重试加载") }
            }
        }
        if (standalone) item {
            StudyStartCard(if (resume != null) "上次学到" else "从这里开始", chapterTarget.scene.title,
                "第 ${chapterTarget.scene.chapter} 章 · ${chapterTarget.scene.code}") {
                desk.go(AtlasPage.Section(chapterTarget.scene.code))
            }
        }
        item {
            Column {
                if (plan.batch.isNotEmpty() && !desk.readOnly) QuietRow("回忆 ${plan.batch.size} 张",
                    if (plan.due.isNotEmpty()) "${plan.due.size} 张已到期" else "", StudyIcons.review) { desk.begin(plan.batch) }
                QuietRow("图解实验", symbol = StudyIcons.graph) { desk.go(AtlasPage.Labs) }
                QuietFold("我的记录", symbol = StudyIcons.bookmark) {
                    QuietRow("我的收藏") { desk.go(AtlasPage.Browse(AtlasFilter.Pinned)) }
                    QuietRow("我的笔记") { desk.go(AtlasPage.Browse(AtlasFilter.Notes)) }
                    QuietRow("待回忆", "${plan.due.size} 张") { desk.go(AtlasPage.Browse(AtlasFilter.Due)) }
                    if (resume != null) QuietRow("上次打开的考点卡", resume.goal.label) { desk.go(AtlasPage.Cue(resume.code)) }
                    Hint("已自评 ${plan.reviewed} / ${book.cards.size}")
                }
            }
        }
        if (pending.isNotEmpty()) item {
            QuietFold("从错题回看") { PendingDiagrams(desk, pending) }
        }
        item { Subhead("章节", "${book.chapters.size} 章") }
        items(book.chapters, key = { it.number }) { chapter ->
            QuietRow("${chapter.number}.  ${chapter.label}") { desk.go(AtlasPage.Chapter(chapter.number)) }
        }
        item {
            QuietFold("关于本课程") {
                val source = outlineSource(book.course)
                SourceLink(source.title, source.url)
                Hint("图解与自评不是协会原题或投资建议。自评和笔记单独保存在本机，不计入做题次数。")
                if (!vm.installed) Hint("此安装包可离线看图解，不含个人题库或讲义。")
            }
        }
    }
}
