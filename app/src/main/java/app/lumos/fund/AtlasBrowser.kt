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
import androidx.compose.ui.platform.LocalFocusManager

@Composable internal fun AtlasBrowser(
    desk: AtlasDesk, book: AtlasBook, initial: AtlasFilter, back: () -> Unit
) {
    val options = AtlasFilter.entries.filter { it != AtlasFilter.Changed || book.course == 1 }
    var current by rememberSaveable { mutableStateOf(initial) }
    var query by rememberSaveable { mutableStateOf("") }
    val marks = desk.marks(book.course)
    val day = desk.day
    val results by produceState<List<AtlasCard>?>(null, book, current, query, marks, day) {
        value = null
        val filter = current
        val search = query
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            book.find(filter, search, marks, day)
        }
    }
    Top("考点检索", back, "${Course.label(book.course)} · $ATLAS_EDITION 年")
    Column(Modifier.padding(horizontal = 19.dp, vertical = 5.dp)) {
        SearchBox(query, if (book.course == 3) "考点编号、笔记或关键词，如 IRR" else "考点编号、笔记或关键词，如托管") { query = it }
        Spacer(Modifier.height(8.dp))
        ChipRail(options.map { it.label }, options.indexOf(current)) { current = options[it] }
    }
    val list = results
    if (list == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    val focus = LocalFocusManager.current
    key(query, current) {
        LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (list.isEmpty()) item {
                Placeholder("暂时没有匹配的考点", when {
                    query.isNotBlank() -> "缩短关键词，或换一个筛选条件。"
                    current == AtlasFilter.Due -> "还没有到期的自评卡。想学新考点，可以切到「全部」。"
                    current == AtlasFilter.Notes -> "打开一张考点卡，点「写笔记」记下你的理解。"
                    current == AtlasFilter.Pinned -> "在考点卡右上角点书签，就会出现在这里。"
                    else -> ""
                })
            } else {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Hint("${list.size} 项" + if (current == AtlasFilter.Required) " · 考纲要求，非自评结果" else "",
                            Modifier.weight(1f))
                        TextButton(enabled = !desk.readOnly, onClick = {
                            focus.clearFocus()
                            desk.begin(focusedRecall(list, marks, day))
                        }) { Text("回忆 ${list.size.coerceAtMost(5)} 张") }
                    }
                }
                items(list, key = { it.code }) { card ->
                    CueRow(desk, card, showNote = current == AtlasFilter.Notes || query.isNotBlank()) {
                        focus.clearFocus()
                    }
                }
            }
        }
    }
}

@Composable internal fun CueRow(
    desk: AtlasDesk, card: AtlasCard, showNote: Boolean = false, before: () -> Unit = {}
) {
    val mark = desk.mark(card)
    val due = mark.due(desk.day)
    Column(Modifier.fillMaxWidth().clip(controlShape).background(Wash).clickable {
        before()
        desk.go(AtlasPage.Cue(card.code))
    }.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(card.goal.label, Modifier.weight(1f), fontSize = 17.sp, lineHeight = 24.sp,
                color = Ink, fontWeight = FontWeight.SemiBold)
            if (mark.pinned) Icon(StudyIcons.bookmark, "已收藏", Modifier.size(18.dp), tint = Pine)
            if (card.lab != null) Icon(StudyIcons.graph, "有图解实验", Modifier.padding(start = 7.dp).size(18.dp), tint = Ocean)
            Icon(StudyIcons.chevronRight, null, Modifier.padding(start = 6.dp).size(17.dp), tint = Muted)
        }
        Spacer(Modifier.height(4.dp))
        val change = when {
            Outline.isNew(card.goal) -> "  ·  新增"
            Outline.updated(card.goal) -> "  ·  调整"
            else -> ""
        }
        val status = when {
            due -> "  ·  待回忆"
            mark.rated -> "  ·  已自评"
            else -> ""
        }
        Hint("${card.code}  ·  ${card.goal.ability}$change$status", color = if (due) Amber else Muted)
        if (showNote && mark.note.isNotBlank()) {
            Text(mark.note, Modifier.padding(top = 7.dp), color = Pine, fontSize = 14.sp,
                lineHeight = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
