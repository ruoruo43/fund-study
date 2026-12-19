package app.lumos.fund

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

internal val LocalSpacing = staticCompositionLocalOf { 1 }

@Composable
internal fun readingLine(font: Int, compact: Boolean = false): TextUnit {
    val factor = when (LocalSpacing.current) {
        0 -> 1.55f
        2 -> 2.05f
        else -> 1.8f
    }
    return (font * if (compact) factor - .15f else factor).sp
}

internal data class LabeledCell(val label: GridCell?, val body: GridCell)

/**
 * Only collapse a table with unambiguous column labels. A vertically merged
 * first column is a group heading, printed once. No body text is duplicated.
 * Complex spans and partial tables keep the original grid.
 */
internal fun StudyGrid.labeledRows(): List<List<LabeledCell>>? {
    if (columns.size < 2 || rows < 2) return null
    val byRow = cells.groupBy { it.top }
    val headers = byRow[0]?.sortedBy { it.left } ?: return null
    if (headers.size < 2 || headers.any { it.bottom != 1 || it.value.length > 20 }) return null
    if (headers.zipWithNext().any { (a, b) -> a.right != b.left } ||
        headers.first().left !in 0..1 || headers.last().right != columns.size) return null
    val labels = headers.associateBy { it.left to it.right }
    val result = mutableListOf<List<LabeledCell>>()
    var mergedUntil = 1
    for (row in 1 until rows) {
        var left = if (row < mergedUntil) 1 else 0
        val fields = mutableListOf<LabeledCell>()
        val values = byRow[row]?.sortedBy { it.left } ?: return null
        for (cell in values) {
            if (cell.left != left) return null
            if (cell.bottom > row + 1) {
                if (left != 0 || cell.right != 1) return null
                mergedUntil = cell.bottom
            }
            val label = labels[cell.left to cell.right]
            if (label == null && !(left == 0 && cell.right == headers.first().left)) return null
            fields.add(LabeledCell(label, cell))
            left = cell.right
        }
        if (left != columns.size) return null
        result.add(fields)
    }
    return result
}
