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
    val marks = desk.marks(book.course)
    val plan = atlasRoute(desk, book)
    val resume = desk.resume(book)
    val pending = vm.subject?.let { data ->
        val records = vm.records
        remember(data, book, records) { pendingSections(data, book, records) }
    }.orEmpty()
    val search = { desk.go(AtlasPage.Browse(AtlasFilter.All)) }
    val small = compactStudyWidth()
    if (standalone) {
        Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(start = 19.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            BrandMark()
            Spacer(Modifier.width(9.dp))
            Heading("知屿", 22)
            Spacer(Modifier.width(11.dp))
            Hint("学习地图", Modifier.weight(1f))
            Tool(StudyIcons.search, "搜索考点和笔记", click = search)
            Tool(StudyIcons.settings, "设置") { vm.push(Screen.Settings) }
        }
    } else Top("学习地图", vm::back, "$ATLAS_EDITION 年 · ${Course.label(book.course)}") {
        Tool(StudyIcons.search, "搜索考点和笔记", click = search)
    }
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!vm.installed) item {
            AtlasPicker(
                if (small) listOf("科目一", "科目三") else listOf("科目一 · 基金法规", "科目三 · 股权投资"),
                if (book.course == 1) 0 else 1
            ) { desk.choose(if (it == 0) 1 else 3) }
        }
        if (desk.readOnly) item {
            Column(Modifier.fillMaxWidth().background(cream, controlShape).padding(14.dp)) {
                Hint("本机学习记录暂时无法打开。仍可看图，收藏、笔记和自评暂不可保存。", color = Amber)
                TextButton(onClick = desk::reload) { Text("重试加载") }
            }
        }
        item { DayRoute(desk, book, plan) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Shortcut("图解实验", "chart") { desk.go(AtlasPage.Labs) }
                Shortcut("我的收藏", "folder") {
                    desk.go(AtlasPage.Browse(AtlasFilter.Pinned))
                }
                Shortcut("我的笔记", "ledger") {
                    desk.go(AtlasPage.Browse(AtlasFilter.Notes))
                }
            }
        }
        if (pending.isNotEmpty()) item { PendingDiagrams(desk, pending) }
        if (resume != null) item {
            Row(Modifier.fillMaxWidth().clip(controlShape).clickable { desk.go(AtlasPage.Cue(resume.code)) }
                .heightIn(min = 48.dp).padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(StudyIcons.clock, null, Modifier.size(18.dp), tint = Muted)
                Hint("继续看", Modifier.padding(horizontal = 8.dp))
                Text(resume.goal.label, Modifier.weight(1f), fontSize = 15.sp, lineHeight = 23.sp, color = Ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(StudyIcons.chevronRight, null, Modifier.size(17.dp), tint = Muted)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Subhead("章节路径", "全部考点", search)
                    Hint("$ATLAS_EDITION 年考纲  ·  ${book.chapters.size} 章  ·  ${book.scenes.size} 幅图  ·  ${book.cards.size} 个考点")
                }
                if (!small) ChapterRing(desk, book, plan.reviewed)
            }
        }
        items(book.chapters, key = { it.number }) { chapter ->
            val cards = book.byChapter.getValue(chapter.number)
            val sections = book.scenesByChapter.getValue(chapter.number)
            val seen = cards.count { marks[it.code]?.rated == true }
            val due = cards.count { marks[it.code]?.due(desk.day) == true }
            val tint = if (due > 0) Amber else if (seen > 0) Good else Pine
            Row(Modifier.fillMaxWidth().clip(controlShape).clickable { desk.go(AtlasPage.Chapter(chapter.number)) }
                .padding(vertical = 7.dp), verticalAlignment = Alignment.Top) {
                Illustration(IslandStories.chapter(book.course, chapter.number), Modifier.size(49.dp))
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text("${chapter.number}.  ${chapter.label}", fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                    Hint(chapter.question, Modifier.padding(top = 3.dp))
                    Spacer(Modifier.height(10.dp))
                    Track(seen.toFloat() / cards.size, tint = tint, height = 4)
                    Hint("${sections.size} 幅图  ·  已自评 $seen / ${cards.size}" + if (due > 0) "  ·  待回忆 $due" else "",
                        Modifier.padding(top = 5.dp), if (due > 0) Amber else Muted)
                }
                Icon(StudyIcons.chevronRight, null, Modifier.padding(start = 8.dp, top = 5.dp).size(18.dp), tint = Muted)
            }
        }
        item {
            Column {
                HorizontalDivider(color = Line)
                val source = outlineSource(book.course)
                SourceLink(source.title, source.url)
                Hint("图解与自评是复习辅助，不是协会原题或投资建议。自评和笔记单独保存在本机，不计入做题次数。")
                if (!vm.installed) Hint("当前为离线图解模式，没有个人题库和讲义。", Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable private fun RowScope.Shortcut(label: String, image: String, click: () -> Unit) {
    Column(Modifier.weight(1f).clip(controlShape).clickable(onClick = click)
        .padding(horizontal = 2.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Illustration(image, Modifier.size(47.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, color = Ink, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold)
    }
}

@Composable internal fun BeaconHeader(
    caption: String, title: String, progress: String, onProgress: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit
) {
    val night = isNight
    val dark = Color(0xff07454a)
    val shades = if (night) listOf(Color(0xff203e49), Color(0xff37646a))
        else listOf(Color(0xffe0f5e8), Color(0xff93d9d9))
    val titleInk = if (night) Color.White else dark
    val art = picture("beacon")
    val small = compactStudyWidth()
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(Brush.linearGradient(shades))) {
        Canvas(Modifier.matchParentSize()) {
            val factor = maxOf(size.width / 360, size.height / 222)
            val w = factor * 360
            val h = factor * 222
            art.drawOn(this, (size.width - w) * .46f, (size.height - h) * .2f, w, h)
            if (night) drawRect(Color(0xff143948).copy(.38f))
            drawRect(Brush.horizontalGradient(listOf(shades.first(), shades.first().copy(.94f), Color.Transparent),
                startX = 0f, endX = size.width * .72f))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xff004955).copy(.42f)),
                startY = size.height * .56f))
        }
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Column(Modifier.fillMaxWidth(if (small) .62f else .61f).heightIn(min = 99.dp)) {
                Text(caption, fontSize = 13.sp, lineHeight = 19.sp, color = titleInk.copy(.88f), fontWeight = FontWeight.Medium)
                Text(title, Modifier.padding(top = 5.dp), fontSize = if (small) 21.sp else 24.sp, lineHeight = 31.sp,
                    fontWeight = FontWeight.Bold, color = titleInk)
                Row(Modifier.heightIn(min = 38.dp).then(if (onProgress != null)
                    Modifier.clip(CircleShape).clickable(onClick = onProgress) else Modifier),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(progress, Modifier.weight(1f, fill = false), fontSize = 13.sp,
                        lineHeight = 19.sp, color = titleInk)
                    if (onProgress != null) Icon(StudyIcons.chevronRight, null, Modifier.size(15.dp), tint = titleInk)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp), content = actions)
        }
    }
}

@Composable internal fun RowScope.BeaconButton(label: String, main: Boolean, enabled: Boolean = true, click: () -> Unit) {
    Button(onClick = click, enabled = enabled, shape = controlShape, contentPadding = PaddingValues(5.dp, 9.dp),
        modifier = Modifier.weight(1f).heightIn(min = 49.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (main) Color(0xff084d52) else Color(0xfff7fffc),
            contentColor = if (main) Color.White else Color(0xff084d52))) {
        Text(label, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (main && !compactStudyWidth()) Icon(StudyIcons.arrowRight, null, Modifier.padding(start = 5.dp).size(17.dp))
    }
}

@Composable private fun DayRoute(desk: AtlasDesk, book: AtlasBook, plan: AtlasRoute) {
    val target = plan.batch.firstOrNull()
    val pending = plan.due.size
    BeaconHeader(
        when {
            target == null -> "今天已复习完"
            pending > 0 -> "今日回忆  /  先复习"
            else -> "今日学习  /  ${target.scene.code}"
        },
        target?.scene?.title ?: "全部考点已走过",
        "今日已评 ${plan.today}  ·  待回忆 $pending",
        if (pending > 0) { { desk.go(AtlasPage.Browse(AtlasFilter.Due)) } } else null
    ) {
        if (target != null) {
            BeaconButton("先看图解", main = pending == 0) { desk.go(AtlasPage.Section(target.scene.code)) }
            BeaconButton("回忆 ${plan.batch.size} 张", main = pending > 0, enabled = !desk.readOnly) { desk.begin(plan.batch) }
        } else BeaconButton("自由回看", true) { desk.go(AtlasPage.Browse(AtlasFilter.All)) }
    }
}

@Composable internal fun ChapterRing(desk: AtlasDesk, book: AtlasBook, count: Int) {
    val records = desk.marks(book.course)
    val base = Pine.copy(alpha = .15f)
    val tint = Pine
    val pending = Amber
    Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(5.dp)) {
            val stroke = Stroke(6.dp.toPx(), cap = StrokeCap.Round)
            val gap = 14f
            val step = 360f / book.chapters.size
            book.chapters.forEachIndexed { index, chapter ->
                val cards = book.byChapter.getValue(chapter.number)
                val progress = cards.count { records[it.code]?.rated == true }.toFloat() / cards.size
                val due = cards.any { records[it.code]?.due(desk.day) == true }
                val angle = -90f + index * step + gap / 2
                drawArc(base, angle, step - gap, false, style = stroke)
                if (progress > 0f) drawArc(if (due) pending else tint, angle, (step - gap) * progress, false, style = stroke)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$count/${book.cards.size}", color = Ink, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
            Text("已自评", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}
