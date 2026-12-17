package app.lumos.fund

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared visual hierarchy: one start card, plain actions, information on request. */
@Composable internal fun StudyStartCard(kicker: String, title: String, page: String?, open: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(cardShape).background(Mist).padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Hint(kicker, color = Pine)
                Spacer(Modifier.height(4.dp))
                Heading(title, 24)
                if (!page.isNullOrBlank()) Hint(page, Modifier.padding(top = 3.dp))
            }
            Illustration("sail", Modifier.padding(start = 10.dp).size(58.dp))
        }
        Spacer(Modifier.height(12.dp))
        Primary("继续学习", open)
    }
}

@Composable internal fun QuietRow(
    title: String, detail: String = "", symbol: ImageVector? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().clip(controlShape)
            .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .heightIn(min = 49.dp).padding(horizontal = 3.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (symbol != null) {
            Icon(symbol, null, Modifier.size(19.dp), tint = Pine)
            Spacer(Modifier.width(11.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, lineHeight = 23.sp, color = Ink, fontWeight = FontWeight.SemiBold)
            if (detail.isNotBlank()) Hint(detail, Modifier.padding(top = 2.dp))
        }
        if (onClick != null) Icon(StudyIcons.chevronRight, null, Modifier.padding(start = 6.dp).size(16.dp), tint = Muted)
    }
}

/** Collapsed content is not composed, so focus and screen readers see only the summary. */
@Composable internal fun QuietFold(
    title: String, supporting: String = "", symbol: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clip(controlShape)
                .semantics { stateDescription = if (open) "已展开" else "已折叠" }
                .clickable(role = Role.Button) { open = !open }
                .heightIn(min = 48.dp).padding(horizontal = 3.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (symbol != null) {
                Icon(symbol, null, Modifier.size(19.dp), tint = Pine)
                Spacer(Modifier.width(11.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, lineHeight = 23.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                if (supporting.isNotBlank()) Hint(supporting, Modifier.padding(top = 2.dp))
            }
            Icon(StudyIcons.chevronDown, null, Modifier.size(16.dp).rotate(if (open) 180f else 0f), tint = Muted)
        }
        if (open) Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp), content = content)
        HorizontalDivider(color = Line)
    }
}
