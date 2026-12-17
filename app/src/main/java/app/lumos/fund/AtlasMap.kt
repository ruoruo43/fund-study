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
                        Illustration(scene.case.images.first(), Modifier.size(40.dp))
                        Spacer(Modifier.width(11.dp))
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
        TextButton(onClick = desk::toggleReading) { Text(if (desk.reading) "返回图解" else "顺序阅读", fontSize = 14.sp) }
        Tool(StudyIcons.layoutGrid, "回到学习地图") { desk.go(AtlasPage.Home) }
    }
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item { Heading(scene.focus, 22) }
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
        item {
            val at = book.scenes.indexOf(scene)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                listOf(-1, 1).forEach { direction ->
                    val next = book.scenes.getOrNull(at + direction)
                    if (next != null) {
                        OutlinedButton(onClick = { desk.go(AtlasPage.Section(next.code)) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = controlShape,
                            contentPadding = PaddingValues(8.dp)) {
                            Text((if (direction == 1) "下一节" else "上一节") + "  " + next.code,
                                color = Pine, fontSize = 15.sp, lineHeight = 22.sp)
                        }
                    }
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
