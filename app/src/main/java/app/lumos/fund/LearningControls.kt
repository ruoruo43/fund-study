package app.lumos.fund

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.*

/** Indent continuation lines of enumerated statements without splitting copied text. */
private val enumeration = Regex("(?m)^[ \\t]*([ⅠⅡⅢⅣⅤⅥⅦⅧⅨⅩ]+|[IVX]{1,4})(?=[.．、：:） \\t]|正确|错误)")

internal data class QuestionParagraph(val body: String, val label: IntRange?)

/** Only split at existing line breaks. A paragraph style spanning a newline in Compose
 * would paint an additional empty line between every two consecutive statements. */
internal fun questionParagraphs(text: String): List<QuestionParagraph> {
    if (!enumeration.containsMatchIn(text)) return listOf(QuestionParagraph(text, null))
    return text.split('\n').map { line ->
        QuestionParagraph(line, enumeration.find(line)?.groups?.get(1)?.range)
    }
}

@Composable
internal fun PracticeText(text: String, font: Int, stem: Boolean) {
    val pack = LocalPack.current
    val accent = Pine
    val parts = remember(text) { questionParagraphs(text) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((body, label) in parts) {
            val value = remember(body, label, pack, accent) {
                val original = if (pack?.english != null) legacySpans(body, pack) else AnnotatedString(body)
                if (label == null) original else AnnotatedString.Builder(original).apply {
                    addStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold), label.first, label.last + 1)
                }.toAnnotatedString()
            }
            val indent = if (label == null) TextIndent.None else TextIndent(restLine = 1.3.em)
            androidx.compose.material3.Text(value, color = Ink, fontSize = font.sp,
                lineHeight = readingLine(font, compact = label != null), letterSpacing = .12.sp,
                style = LocalTextStyle.current.copy(lineBreak = LineBreak.Paragraph, textIndent = indent),
                fontWeight = if (stem && label == null) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

@Composable
internal fun QuestionProgress(session: Session, keys: Map<String, String>) {
    val count = session.slots.size
    val fraction = (session.pos + 1f) / count
    if (count > 16) {
        Track(fraction, Modifier.padding(horizontal = 18.dp, vertical = 4.dp), height = 4)
        return
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp)
        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) },
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            val tone = when (session.resultAt(i, keys)) {
                1 -> Good
                2 -> Coral
                3 -> if (isNight) Ocean else Plum
                else -> if (i == session.pos) Pine else Line
            }
            val width = if (i == session.pos) 1.55f else 1f
            Spacer(Modifier.weight(width).height(4.dp).background(tone, CircleShape))
        }
    }
}

@Composable
internal fun LearningFooter(
    previous: String, center: String, next: String, canGoBack: Boolean,
    onPrevious: () -> Unit, onCenter: () -> Unit, onNext: () -> Unit, middleIcon: ImageVector? = null
) {
    val narrow = compactStudyWidth()
    HorizontalDivider(color = Line, thickness = .75.dp)
    Row(Modifier.background(SurfaceBase).fillMaxWidth()
        .padding(horizontal = if (narrow) 8.dp else 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onPrevious, enabled = canGoBack, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            contentPadding = PaddingValues(1.dp)) {
            if (!narrow) {
                Icon(StudyIcons.arrowLeft, null, Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(previous, fontSize = 15.sp, color = if (canGoBack) Ink else Muted.copy(alpha = .65f))
        }
        TextButton(onClick = onCenter, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            shape = controlShape, colors = ButtonDefaults.textButtonColors(containerColor = Mist, contentColor = Pine),
            contentPadding = PaddingValues(2.dp)) {
            if (middleIcon != null && !narrow) {
                Icon(middleIcon, null, Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(center, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Button(onClick = onNext, shape = controlShape, modifier = Modifier.weight(1.22f).heightIn(min = 48.dp),
            contentPadding = PaddingValues(2.dp)) {
            Text(next, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (!narrow && next != "完成") {
                Spacer(Modifier.width(6.dp))
                Icon(StudyIcons.arrowRight, null, Modifier.size(16.dp))
            }
        }
    }
}
