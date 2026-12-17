package app.lumos.fund

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*

/** A peek overlays the explanation instead of opening another question session. Swiping down,
 * Android back and the explicit return all preserve the current question, choices and scroll. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ExplanationDiagram(vm: StudyModel, question: Question) {
    val data = vm.subject ?: return
    val id = question.qid
    if (id in data.flags) return
    val guide = remember(data, id, question.topic) {
        val hint = data.byId[id]?.hint?.ifBlank { question.topic } ?: question.topic
        StudyAtlas.book(data.course).guides.find(hint)
    } ?: return
    val scene = guide.scene
    val card = guide.card
    val inferred = id in data.inferred
    var show by rememberSaveable(id) { mutableStateOf(false) }
    StudyLine(
        "看图解 · ${scene.title}",
        (if (inferred) "按题干推测，供参考" else "按标签关联") + " · " + (card?.goal?.label ?: scene.focus),
        StudyIcons.layoutGrid, Ocean, Sky
    ) { show = true }
    if (!show) return

    key(id, scene.code) {
        var reading by rememberSaveable { mutableStateOf(vm.atlas.reading) }
        val dismiss = { show = false }
        ModalBottomSheet(onDismissRequest = dismiss, containerColor = SurfaceBase,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Heading("${scene.code}  ${scene.title}", 20)
                    Hint(if (inferred) "按题干推测，需核对" else "图解回看 · 不计入做题次数")
                }
                TextButton(onClick = dismiss) { Text("返回本题") }
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), contentPadding = feedPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    AtlasPicker(listOf(scene.kind.label, "顺序阅读"), if (reading) 1 else 0) { reading = it == 1 }
                }
                item { Heading(scene.focus, 19) }
                item {
                    if (reading) ReadingDiagram(scene, vm.readingSize)
                    else SceneDiagram(scene, vm.readingSize)
                }
                if (card != null) item {
                    WhiteCard {
                        Hint("${card.code} · ${card.goal.label}", color = Pine)
                        Spacer(Modifier.height(9.dp))
                        Heading(card.question, 17)
                        Spacer(Modifier.height(7.dp))
                        Text(card.explanation, fontSize = vm.readingSize.sp,
                            lineHeight = (vm.readingSize + 10).sp, color = Ink)
                    }
                }
                item {
                    val source = outlineSource(data.course)
                    SourceLink(source.title, source.url)
                    Hint("这里是按考纲整理的回看材料，不替代题库解析。")
                }
            }
        }
    }
}

@Composable internal fun PendingDiagrams(desk: AtlasDesk, pending: List<WeakSection>) {
    Column {
        Subhead("从错题回看图解")
        Hint("仅关联有明确标签的待复习错题，优先列出累计错次较多的 ${minOf(pending.size, 3)} 节。")
        Spacer(Modifier.height(8.dp))
        Group {
            pending.take(3).forEachIndexed { i, weak ->
                if (i > 0) DividerLine()
                EntryRow("${weak.scene.code}  ${weak.scene.title}",
                    "${weak.questions} 道待复习 · 累计答错 ${weak.misses} 次",
                    { BadgeIcon(StudyIcons.layoutGrid, cream, Amber) }) {
                    desk.go(AtlasPage.Section(weak.scene.code))
                }
            }
        }
    }
}
