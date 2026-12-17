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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable internal fun ExperimentList(desk: AtlasDesk, book: AtlasBook, back: () -> Unit) {
    Top("图解实验", back, "${Course.label(book.course)} · ${book.labCards.size} 组")
    LazyColumn(contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Column {
                Heading("先猜一次，再动手算", 22)
                Hint("滑动参数或切换情境，比较哪些量会变、哪些保持不变。所有数值为教学假设。", Modifier.padding(top = 6.dp))
            }
        }
        items(book.labCards, key = { it.code }) { card ->
            val lab = requireNotNull(card.lab)
            Group {
                Column(Modifier.fillMaxWidth().clickable { desk.go(AtlasPage.Experiment(lab)) }.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(lab.title, Modifier.weight(1f), fontSize = 18.sp, lineHeight = 26.sp,
                            color = Ink, fontWeight = FontWeight.SemiBold)
                        Icon(StudyIcons.arrowUpRight, null, Modifier.padding(start = 7.dp).size(20.dp), tint = Pine)
                    }
                    Hint(lab.prompt, Modifier.padding(top = 5.dp))
                    val preview = remember(lab) { lab.evaluate(lab.experiment().start) }
                    Spacer(Modifier.height(14.dp))
                    Chart(preview.plot, miniature = true)
                    Spacer(Modifier.height(11.dp))
                    Hint("${card.code} · ${card.goal.label}", color = Pine)
                }
            }
        }
        item { Hint("另一科目的实验可在学习首页切换科目后查看。") }
    }
}

@Composable internal fun ExperimentView(vm: StudyModel, book: AtlasBook, lab: AtlasLab, back: () -> Unit) {
    val spec = lab.experiment()
    val related = remember(lab, book) { book.cards.filter { it.lab == lab } }
    var ticks by rememberSaveable(lab) { mutableStateOf(spec.start.toIntArray()) }
    val result = remember(lab, ticks) { lab.evaluate(ticks.toList()) }
    val scroll = rememberLazyListState()
    val scrolled by remember { derivedStateOf { scroll.firstVisibleItemIndex > 0 } }
    Top(lab.title, back, if (scrolled) "${result.label} · ${result.value}" else "${Course.label(book.course)} · 图解实验") {
        TextButton(onClick = { ticks = spec.start.toIntArray() }) { Text("重置") }
    }
    LazyColumn(state = scroll, contentPadding = feedPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(Wash, cardShape).padding(16.dp)) {
                Text(lab.prompt, fontSize = 16.sp, lineHeight = 24.sp, color = Ink, fontWeight = FontWeight.SemiBold,
                    style = LocalTextStyle.current.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Heading))
                Spacer(Modifier.height(10.dp))
                Hint(result.label, color = Pine)
                Text(result.value, color = Pine, fontSize = 29.sp, lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = (-.4).sp)
                Spacer(Modifier.height(9.dp))
                Chart(result.plot)
                Spacer(Modifier.height(10.dp))
                SelectionContainer { Text(result.formula, color = Ink, fontSize = 15.sp, lineHeight = 23.sp) }
            }
        }
        item {
            val choices = listOf(LabPreset("初始值", spec.start)) + spec.presets
            ChipRail(choices.map { it.label }, choices.indexOfFirst { it.values == ticks.toList() }) { i ->
                ticks = choices[i].values.toIntArray()
            }
        }
        item {
            Column {
                spec.controls.forEachIndexed { i, control ->
                    TickSlider(control, ticks[i]) { next -> ticks = ticks.copyOf().also { it[i] = next } }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().background(RightBg, controlShape).padding(15.dp)) {
                Text("怎么理解", color = Good, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 25.sp)
                SelectionContainer {
                    Text(result.meaning, Modifier.padding(top = 5.dp), color = Ink, fontSize = vm.readingSize.sp,
                        lineHeight = (vm.readingSize + 10).sp)
                }
            }
        }
        item {
            Column {
                Subhead("计算前提")
                Hint(spec.assumption + " 图中按原值计算，显示保留至多两位小数。")
                SourceLink("核对参考资料", lab.url)
            }
        }
        item { Subhead("对应考点") }
        items(related, key = { it.code }) { CueRow(vm.atlas, it) }
    }
}

@Composable private fun TickSlider(control: LabControl, tick: Int, update: (Int) -> Unit) {
    val formatted = control.format(tick)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(control.label, Modifier.weight(1f), color = Ink, fontSize = 15.sp, lineHeight = 21.sp)
        Text(formatted, color = Pine, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 23.sp)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { update(tick - 1) }, enabled = tick > control.min,
            modifier = Modifier.semantics { contentDescription = "减少" + control.label }) {
            Text("−", fontSize = 22.sp)
        }
        Slider(value = tick.toFloat(), onValueChange = {
            val next = it.roundToInt().coerceIn(control.min, control.max)
            if (next != tick) update(next)
        }, valueRange = control.min.toFloat()..control.max.toFloat(),
            modifier = Modifier.weight(1f).semantics { contentDescription = control.label; stateDescription = formatted })
        IconButton(onClick = { update(tick + 1) }, enabled = tick < control.max,
            modifier = Modifier.semantics { contentDescription = "增加" + control.label }) {
            Text("+", fontSize = 21.sp)
        }
    }
}

@Composable private fun Chart(plot: AtlasPlot, miniature: Boolean = false) {
    val colors = listOf(Pine, Good, Amber)
    val grey = Line
    val loss = Coral
    val descriptor = Modifier.semantics { contentDescription = plot.summary }
    when (plot) {
        is AtlasPlot.Parts -> {
            val total = plot.points.sum()
            Canvas(Modifier.fillMaxWidth().height(if (miniature) 11.dp else 19.dp).clip(CircleShape)
                .background(grey).then(descriptor)) {
                if (total == 0.0) return@Canvas
                var x = 0f
                plot.points.forEachIndexed { index, part ->
                    val width = size.width * (part / total).toFloat()
                    if (width > 0f) drawRect(colors[index], Offset(x, 0f), Size(width, size.height))
                    x += width
                }
            }
            if (!miniature) {
                Spacer(Modifier.height(8.dp))
                plot.legend.forEachIndexed { index, text ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).background(colors[index], CircleShape))
                        Text(text, Modifier.padding(start = 8.dp), color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
                    }
                }
            }
        }
        is AtlasPlot.Curve -> {
            val points = plot.points
            Canvas(Modifier.fillMaxWidth().height(if (miniature) 42.dp else 84.dp)
                .padding(horizontal = 7.dp, vertical = 6.dp).then(descriptor)) {
                val low = minOf(0.0, points.min())
                val high = maxOf(0.0, points.max())
                val range = (high - low).takeIf { it > .000001 } ?: 1.0
                fun xy(i: Int, value: Double) = Offset(
                    size.width * i / points.lastIndex,
                    if (high == low) size.height / 2f else size.height * ((high - value) / range).toFloat()
                )
                val zero = xy(0, 0.0).y
                for (i in 0..2) {
                    val y = size.height * i / 2f
                    drawLine(grey, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                val tint = if (points[plot.focus] < 0.0) loss else colors.first()
                val shaded = Path().apply {
                    moveTo(0f, zero)
                    points.forEachIndexed { i, v -> val p = xy(i, v); lineTo(p.x, p.y) }
                    lineTo(size.width, zero); close()
                }
                drawPath(shaded, tint.copy(.10f))
                points.forEachIndexed { i, value ->
                    val p = xy(i, value)
                    if (i > 0) drawLine(tint, xy(i - 1, points[i - 1]), p, 2.dp.toPx(), StrokeCap.Round)
                    if (i == plot.focus) {
                        drawLine(tint.copy(.55f), p, Offset(p.x, zero), 1.dp.toPx())
                        drawCircle(tint.copy(.15f), 8.dp.toPx(), p)
                    }
                    drawCircle(tint, (if (i == plot.focus) 5.dp else 2.dp).toPx(), p)
                }
            }
            if (!miniature) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Hint(plot.tick(0))
                Hint(plot.tick(points.lastIndex))
            }
        }
        is AtlasPlot.Bridge -> {
            val p = plot.points
            val starts = listOf(0.0, p[0], p[0] + p[1], 0.0)
            val ends = starts.zip(p, Double::plus)
            Canvas(Modifier.fillMaxWidth().height(if (miniature) 45.dp else 87.dp)
                .padding(vertical = 5.dp).then(descriptor)) {
                val low = minOf(0.0, ends.min())
                val high = maxOf(0.0, ends.max())
                val span = (high - low).coerceAtLeast(1.0)
                fun height(v: Double) = size.height * ((high - v) / span).toFloat()
                val column = size.width / p.size
                val bar = column * .53f
                drawLine(grey, Offset(0f, height(0.0)), Offset(size.width, height(0.0)), 2.dp.toPx())
                p.indices.forEach { i ->
                    val y1 = height(starts[i])
                    val y2 = height(ends[i])
                    val x = column * (i + .5f) - bar / 2f
                    if (i < p.lastIndex) drawLine(colors[0].copy(.45f), Offset(x + bar, y2),
                        Offset(x + column, y2), 1.dp.toPx())
                    val color = if (p[i] < 0) loss else if (i == 2) colors[1] else colors[0]
                    drawRoundRect(color, Offset(x, minOf(y1, y2)), Size(bar, abs(y1 - y2)), CornerRadius(3.dp.toPx()))
                }
            }
            if (!miniature) Row(Modifier.fillMaxWidth()) {
                plot.labels.forEachIndexed { i, title ->
                    Text("$title\n${p[i].toInt()} 万", Modifier.weight(1f), color = if (p[i] < 0) loss else Muted,
                        fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
