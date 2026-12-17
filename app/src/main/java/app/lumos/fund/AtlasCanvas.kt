package app.lumos.fund

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

internal class PaintedPicture(
    private val w: Float, private val h: Float,
    private val shapes: List<Triple<Path, Color, DrawStyle>>
) {
    fun drawOn(scope: DrawScope, x: Float, y: Float, width: Float, height: Float) = with(scope) {
        val f = minOf(width / w, height / h)
        translate(x + (width - f * w) / 2, y + (height - f * h) / 2) {
            scale(f, pivot = Offset.Zero) {
                shapes.forEach { (path, color, style) -> drawPath(path, color, style = style) }
            }
        }
    }
}

// At most the 25 built-in pictures. Parse once per process, not for each frame or LazyColumn cell.
private val pictureCache = mutableMapOf<String, PaintedPicture>()
@Composable internal fun picture(name: String) = remember(name) {
    synchronized(pictureCache) {
        pictureCache.getOrPut(name) {
            val data = Islands.pictures.getValue(name)
            PaintedPicture(data.w.toFloat(), data.h.toFloat(), data.layers.map { layer ->
                val path = PathParser().parsePathString(layer.path).toPath()
                val h = layer.hex
                val argb = if (h.length == 6) "ff" + h else h.takeLast(2) + h.take(6)
                val style = if (layer.stroke == 0f) Fill
                    else Stroke(layer.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                Triple(path, Color(argb.toLong(16)), style)
            })
        }
    }
}

@Composable internal fun Illustration(name: String, modifier: Modifier, description: String = "") {
    val art = picture(name)
    val descriptor = if (description.isEmpty()) Modifier else Modifier.semantics { contentDescription = description }
    Canvas(modifier.then(descriptor)) { art.drawOn(this, 0f, 0f, size.width, size.height) }
}
