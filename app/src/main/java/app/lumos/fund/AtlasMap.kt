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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.traversalIndex

@Composable internal fun AtlasChapterView(vm: StudyModel, book: AtlasBook, number: Int, back: () -> Unit) {
    val desk = vm.atlas
    val chapter = book.chapters[number - 1]
    val scenes = book.scenesByChapter.getValue(number)
    val cards = book.byChapter.getValue(number)
    Top("第 $number 章", back, "${Course.label(book.course)} · ${scenes.size} 幅图") {
        Tool(StudyIcons.search, "搜索全部考点") { desk.go(AtlasPage.Browse(AtlasFilter.All)) }
    }
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Column {
                Heading(chapter.label, 24)
                Hint(chapter.question, Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(14.dp))
                RecallGroup(desk, cards, "本章")
            }
        }
        items(scenes, key = { it.code }) { scene ->
            val local = book.byScene.getValue(scene.code)
            Group {
                Column(Modifier.fillMaxWidth().clickable { desk.go(AtlasPage.Section(scene.code)) }.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${scene.code}  ${scene.title}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp, lineHeight = 26.sp, color = Ink)
                        DiagramBadge(scene.kind)
                        Icon(StudyIcons.chevronRight, null, Modifier.padding(start = 5.dp).size(17.dp), tint = Muted)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(scene.focus, color = Muted, fontSize = 15.sp, lineHeight = 23.sp)
                    Spacer(Modifier.height(12.dp))
                    val seen = local.count { desk.mark(it).rated }
                    val due = local.count { desk.mark(it).due(desk.day) }
                    val lab = local.any { it.lab != null }
                    Hint("已自评 $seen / ${local.size}" + (if (due > 0) "  ·  待回忆 $due" else "") +
                        (if (lab) "  ·  有图解实验" else ""), color = if (due > 0) Amber else Muted)
                }
            }
        }
    }
}

@Composable private fun DiagramBadge(kind: Diagram) {
    when (kind) {
        Diagram.Flow -> SmallFlag(kind.label)
        Diagram.Roles -> SmallFlag(kind.label, Ocean, Sky)
        Diagram.Time -> SmallFlag(kind.label, Plum, lilac)
        Diagram.Check -> SmallFlag(kind.label, Good, RightBg)
        Diagram.Compare -> SmallFlag(kind.label, Amber, cream)
    }
}

@Composable internal fun RecallGroup(desk: AtlasDesk, cards: List<AtlasCard>, name: String) {
    val marks = desk.marks(cards.first().goal.course)
    val day = desk.day
    val batch = remember(cards, marks, day) { focusedRecall(cards, marks, day) }
    Primary("${name}回忆 · ${batch.size} 张", { desk.begin(batch) }, enabled = !desk.readOnly)
}

@Composable internal fun AtlasSectionView(
    vm: StudyModel, book: AtlasBook, scene: AtlasScene, back: () -> Unit
) {
    val desk = vm.atlas
    val cards = book.byScene.getValue(scene.code)
    val related = book.sceneIndex.getValue(scene.related)
    val labs = cards.mapNotNull { it.lab }.distinct()
    Top("${scene.code}  ${scene.title}", back, "${Course.label(book.course)} · ${scene.kind.label}") {
        Tool(StudyIcons.layoutGrid, "回到学习地图") { desk.go(AtlasPage.Home) }
    }
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            AtlasPicker(listOf(scene.kind.label, "顺序阅读"), if (desk.reading) 1 else 0) {
                if ((it == 1) != desk.reading) desk.toggleReading()
            }
        }
        item { Heading(scene.focus, 21) }
        item {
            if (desk.reading) ReadingDiagram(scene, vm.readingSize)
            else SceneDiagram(scene, vm.readingSize)
        }
        items(labs, key = { "lab-" + it.name }) { lab ->
            Group {
                EntryRow(lab.title, lab.prompt, { BadgeIcon(StudyIcons.graph, Sky, Ocean) }, "实验") {
                    desk.go(AtlasPage.Experiment(lab))
                }
            }
        }
        item { RecallGroup(desk, cards, "本节") }
        item { Subhead("本节考点", "${cards.size} 项") }
        items(cards, key = { it.code }) { card ->
            if (desk.reading) SequentialCard(vm, card) else CueRow(desk, card)
        }
        item {
            HorizontalDivider(color = Line)
            Spacer(Modifier.height(12.dp))
            Subhead("串起来学")
            Group {
                EntryRow("${related.code}  ${related.title}", related.focus,
                    { BadgeIcon(StudyIcons.cards, Mist, Pine) }) { desk.go(AtlasPage.Section(related.code)) }
                DividerLine()
                EntryRow("第 ${scene.chapter} 章 · ${book.chapters[scene.chapter - 1].label}") {
                    desk.go(AtlasPage.Chapter(scene.chapter))
                }
            }
        }
    }
}

@Composable internal fun ReadingDiagram(scene: AtlasScene, size: Int) {
    val paragraph = scene.stops.mapIndexed { index, stop -> "${index + 1}. ${stop.label}：${stop.text}。" }
    SelectionContainer {
        Text(paragraph.joinToString("\n\n"), color = Ink, fontSize = size.sp, lineHeight = (size + 11).sp)
    }
}

@Composable private fun SequentialCard(vm: StudyModel, card: AtlasCard) {
    var show by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text("${card.code}  ${card.goal.label} · ${card.goal.ability}", fontSize = 15.sp, color = Pine,
            lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        val size = vm.readingSize
        SelectionContainer {
            Text(card.question + (if (show) "\n\n" + card.explanation else ""), color = Ink,
                fontSize = size.sp, lineHeight = (size + 11).sp)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { show = !show }) { Text(if (show) "收起思路" else "查看思路") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.atlas.go(AtlasPage.Cue(card.code)) }) { Text("自评与笔记") }
        }
        HorizontalDivider(color = Line)
    }
}

@Composable internal fun SceneDiagram(scene: AtlasScene, size: Int) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val stops = scene.stops
    val kind = scene.kind
    val narrow = compactStudyWidth()
    when {
        kind == Diagram.Check -> CheckPath(stops)
        kind == Diagram.Time -> TimePath(stops)
        kind == Diagram.Compare -> ComparePanels(stops, narrow)
        else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            if (narrow || stops.size !in 3..4) {
                stops.forEachIndexed { i, stop ->
                    FocusStop(stop.label, i, i == selected, Modifier.fillMaxWidth()) { selected = i }
                }
            } else if (kind == Diagram.Roles) RoleTree(scene, selected) { selected = it }
            else FlowPath(stops, selected) { selected = it }
            val current = stops[selected]
            Row(Modifier.fillMaxWidth().background(Wash, controlShape).padding(start = 15.dp, end = 3.dp,
                top = 13.dp, bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Hint("${selected + 1} / ${stops.size}  ·  ${current.label}", color = Pine)
                    Text(current.text, Modifier.padding(top = 4.dp), color = Ink, fontSize = size.sp,
                        lineHeight = (size + 9).sp)
                }
                Tool(StudyIcons.arrowRight, "查看下一个节点", Pine) { selected = (selected + 1) % stops.size }
            }
        }
    }
}

@Composable private fun FocusStop(label: String, index: Int, selected: Boolean, modifier: Modifier, choose: () -> Unit) {
    Row(modifier.clip(controlShape).background(if (selected) Pine else Mist).heightIn(min = 53.dp)
        .semantics { traversalIndex = index.toFloat() }.selectable(selected, role = Role.RadioButton, onClick = choose)
        .padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center) {
        val color = if (selected) OnPine else Pine
        Text("${index + 1}", fontSize = 13.sp, color = color, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(7.dp))
        Text(label, color = color, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable private fun FlowPath(stops: List<AtlasStop>, selected: Int, choose: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup().semantics { isTraversalGroup = true }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FocusStop(stops[0].label, 0, selected == 0, Modifier.weight(1f)) { choose(0) }
            Icon(StudyIcons.arrowRight, null, Modifier.size(32.dp).padding(5.dp), tint = Pine)
            FocusStop(stops[1].label, 1, selected == 1, Modifier.weight(1f)) { choose(1) }
        }
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(32.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Icon(StudyIcons.arrowRight, null, Modifier.size(29.dp).rotate(90f).padding(4.dp), tint = Pine)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (stops.size == 4) {
                FocusStop(stops[3].label, 3, selected == 3, Modifier.weight(1f)) { choose(3) }
                Icon(StudyIcons.arrowLeft, null, Modifier.size(32.dp).padding(5.dp), tint = Pine)
            }
            FocusStop(stops[2].label, 2, selected == 2, Modifier.weight(1f)) { choose(2) }
        }
    }
}

@Composable private fun RoleTree(scene: AtlasScene, selected: Int, choose: (Int) -> Unit) {
    val connector = Pine.copy(.5f)
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        @Composable fun pair(indices: IntRange) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                indices.forEach { i ->
                    FocusStop(scene.stops[i].label, i, i == selected, Modifier.weight(1f)) { choose(i) }
                }
            }
        }
        @Composable fun forks(up: Boolean, single: Boolean) {
            Canvas(Modifier.fillMaxWidth().height(25.dp)) {
                val w = size.width
                val h = size.height
                val start = if (up) 0f else h
                val end = h - start
                fun edge(a: Offset, b: Offset) = drawLine(connector, a, b, strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
                val mid = Offset(w / 2, h / 2)
                if (!single) {
                    listOf(.245f, .755f).forEach { x ->
                        edge(Offset(w * x, start), Offset(w * x, h / 2))
                        edge(Offset(w * x, h / 2), mid)
                    }
                } else edge(Offset(w / 2, start), mid)
                edge(mid, Offset(w / 2, end))
            }
        }
        pair(0..1)
        forks(up = true, single = false)
        Text(scene.title, Modifier.align(Alignment.CenterHorizontally).background(Sky, CircleShape)
            .padding(horizontal = 21.dp, vertical = 8.dp), fontSize = 16.sp, color = Ocean, fontWeight = FontWeight.Bold)
        forks(up = false, single = scene.stops.size == 3)
        pair(2..scene.stops.lastIndex)
    }
}

@Composable private fun ComparePanels(stops: List<AtlasStop>, narrow: Boolean) {
    var concealed by rememberSaveable { mutableIntStateOf(0) }
    val colors = listOf(Pine, Ocean, Good, Plum, Amber)
    val bases = listOf(Mist, Sky, RightBg, lilac, cream)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        stops.indices.chunked(if (narrow) 1 else 2).forEach { group ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                group.forEach { i ->
                    val hidden = (concealed and (1 shl i)) != 0
                    val label = if (hidden) "显示要点" else "遮住要点"
                    Column(Modifier.weight(1f).fillMaxHeight().clip(controlShape).background(bases[i])
                        .clickable(onClickLabel = label) { concealed = concealed xor (1 shl i) }.padding(13.dp)) {
                        Text(stops[i].label, fontSize = 17.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, color = colors[i])
                        Spacer(Modifier.height(7.dp))
                        Text(if (hidden) "轻触揭晓" else stops[i].text, fontSize = 15.sp, lineHeight = 23.sp,
                            color = if (hidden) colors[i] else Ink)
                    }
                }
            }
        }
        Hint("轻触任意一格遮住要点，先试着说出区别。")
    }
}

@Composable private fun CheckPath(stops: List<AtlasStop>) {
    var checked by rememberSaveable { mutableIntStateOf(0) }
    Column {
        stops.forEachIndexed { i, step ->
            val on = (checked and (1 shl i)) != 0
            Row(Modifier.fillMaxWidth().clip(controlShape).background(if (on) RightBg else Wash)
                .toggleable(value = on, role = Role.Checkbox) { checked = checked xor (1 shl i) }
                .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(33.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(25.dp).rotate(45f).background(if (on) Good else Mist, RoundedCornerShape(6.dp)))
                    if (on) Icon(StudyIcons.check, null, Modifier.size(19.dp), tint = if (isNight) Color.Black else Color.White)
                    else Text("${i + 1}", color = Pine, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(step.label, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 23.sp, color = Ink)
                    Text(step.text, color = Muted, fontSize = 15.sp, lineHeight = 23.sp)
                }
            }
            if (i != stops.lastIndex) Box(Modifier.padding(start = 30.dp).size(2.dp, 11.dp).background(Line))
        }
        Hint(if (checked.countOneBits() == stops.size) "路径核对完毕。试试不看提示，完整复述一遍。"
            else "边想边勾选，核对判断顺序。勾选不计入自评。", Modifier.padding(top = 10.dp))
    }
}

@Composable private fun TimePath(stops: List<AtlasStop>) {
    val tint = Plum
    val base = lilac
    Column {
        stops.forEachIndexed { index, stop ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Canvas(Modifier.width(31.dp).fillMaxHeight()) {
                    val dot = Offset(11.dp.toPx(), 15.dp.toPx())
                    if (index > 0) drawLine(tint.copy(.4f), dot.copy(y = 0f), dot, 2.dp.toPx())
                    if (index < stops.lastIndex) drawLine(tint.copy(.4f), dot, dot.copy(y = size.height), 2.dp.toPx())
                    drawCircle(base, 10.dp.toPx(), dot)
                    drawCircle(tint, 5.dp.toPx(), dot)
                }
                Column(Modifier.weight(1f).padding(bottom = 11.dp)) {
                    Text(stop.label, color = Plum, fontSize = 17.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                    Text(stop.text, color = Ink, fontSize = 16.sp, lineHeight = 24.sp)
                }
            }
        }
    }
}
