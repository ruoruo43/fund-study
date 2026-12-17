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
    Top("第 $number 章", back, Course.label(book.course))
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        item {
            Column {
                Heading(chapter.label, 24)
                Hint(chapter.question, Modifier.padding(top = 5.dp, bottom = 7.dp))
            }
        }
        items(scenes, key = { it.code }) { scene ->
            QuietRow("${scene.code}  ${scene.title}", scene.focus) { desk.go(AtlasPage.Section(scene.code)) }
        }
        item {
            QuietFold("本章回顾", "${cards.size} 个考点") {
                RecallGroup(desk, cards, "本章")
                QuietRow("搜索全部考点", symbol = StudyIcons.search) { desk.go(AtlasPage.Browse(AtlasFilter.All)) }
            }
        }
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
    LaunchedEffect(scene.code) {
        if (!desk.withinRound && desk.resume(book)?.scene?.code != scene.code) desk.visit(cards.first())
    }
    Top("${scene.code}  ${scene.title}", back) {
        TextButton(onClick = desk::toggleReading, contentPadding = PaddingValues(horizontal = 5.dp)) {
            Text(if (desk.reading) "返回图解" else "顺序阅读", fontSize = 14.sp)
        }
    }
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Heading(scene.focus, 22) }
        item {
            if (desk.reading) ReadingDiagram(scene, vm.readingSize)
            else SceneDiagram(scene, vm.readingSize)
        }
        if (desk.reading) items(cards, key = { it.code }) { card -> SequentialCard(vm, card) }
        item {
            QuietFold("本节回顾", if (desk.reading) "" else "${cards.size} 个考点", StudyIcons.cards) {
                RecallGroup(desk, cards, "本节")
                if (!desk.reading) cards.forEach { card ->
                    QuietRow(card.goal.label, "${card.code} · ${card.goal.ability}") { desk.go(AtlasPage.Cue(card.code)) }
                }
            }
        }
        item {
            val at = book.scenes.indexOf(scene)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(-1 to "上一节", 1 to "下一节").forEach { (delta, name) ->
                    val next = book.scenes.getOrNull(at + delta)
                    TextButton(onClick = { next?.let { desk.go(AtlasPage.Section(it.code)) } }, enabled = next != null) {
                        Text(name)
                    }
                }
            }
        }
        item {
            QuietFold("相关内容") {
                labs.forEach { lab ->
                    QuietRow(lab.title, "图解实验", StudyIcons.graph) { desk.go(AtlasPage.Experiment(lab)) }
                }
                QuietRow("${related.code}  ${related.title}", "关联图解") { desk.go(AtlasPage.Section(related.code)) }
                QuietRow("回到本章") { desk.go(AtlasPage.Chapter(scene.chapter)) }
                QuietRow("学习首页") { desk.go(AtlasPage.Home) }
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
