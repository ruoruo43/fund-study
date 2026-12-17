package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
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
                        Illustration(lab.pictureName, Modifier.size(44.dp))
                        Spacer(Modifier.width(12.dp))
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
        item { Heading(lab.prompt, 19) }
        item {
            ResultFigure(lab, result, ticks) { index ->
                ticks = lab.selectPoint(ticks.toList(), index).toIntArray()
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

private val AtlasLab.pictureName get() = when (this) {
    AtlasLab.UnitValue -> "fund"
    AtlasLab.Exposure -> "shield"
    AtlasLab.PriceEarnings -> "issuer"
    AtlasLab.Weight -> "scales"
    AtlasLab.Units -> "certificate"
    AtlasLab.Redemption -> "coins"
    AtlasLab.Equity -> "bank"
    AtlasLab.Discount -> "clock"
    AtlasLab.Ownership -> "partners"
    AtlasLab.Timing -> "calendar"
    AtlasLab.Returns -> "chart"
    AtlasLab.Waterfall -> "ledger"
}

@Composable private fun ResultFigure(lab: AtlasLab, result: LabResult, ticks: IntArray, onPoint: (Int) -> Unit) {
    val loss = result.value.startsWith('-')
    val accent = if (loss) Coral else Pine
    val surface = if (loss) Peach else Mist
    Column(Modifier.fillMaxWidth().clip(cardShape).background(SurfaceBase).border(1.dp, Line, cardShape)) {
        Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(surface, Wash)))
            .padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Hint(result.label, color = accent)
                Text(result.value, color = accent, fontSize = 32.sp, lineHeight = 41.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp)
            }
            Illustration(if (lab == AtlasLab.Timing) "clock" else lab.pictureName, Modifier.size(63.dp))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 13.dp)) {
            if (lab == AtlasLab.Timing) {
                CashJourney(ticks[0], ticks[1])
                Spacer(Modifier.height(12.dp))
            }
            Chart(result.plot, onPoint = onPoint)
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Line)
            Spacer(Modifier.height(9.dp))
            SelectionContainer {
                Text(result.formula, color = Ink, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable private fun CashJourney(amount: Int, years: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        @Composable fun balance(label: String, value: String, align: Alignment.Horizontal) {
            Column(horizontalAlignment = align) {
                Hint(label)
                Text(value, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp)
            }
        }
        balance("今天投入", "100 万", Alignment.Start)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Hint("$years 年", color = Pine)
            val ink = Pine
            Canvas(Modifier.fillMaxWidth().height(15.dp)) {
                val end = Offset(size.width - 2.dp.toPx(), center.y)
                drawLine(ink.copy(.7f), Offset(0f, center.y), end, 1.6.dp.toPx(), StrokeCap.Round)
                val a = 4.dp.toPx()
                drawLine(ink, end, end - Offset(a, a), 1.6.dp.toPx(), StrokeCap.Round)
                drawLine(ink, end, end - Offset(a, -a), 1.6.dp.toPx(), StrokeCap.Round)
                for (i in 0 until years) {
                    drawCircle(ink, 2.6.dp.toPx(), Offset(size.width * i / years, center.y))
                }
            }
        }
        balance("到期收回", "$amount 万", Alignment.End)
    }
}

@Composable private fun Breakdown(
    plot: AtlasPlot.Parts, colors: List<Color>, descriptor: Modifier
) {
    val total = plot.points.sum()
    val base = Line
    val small = compactStudyWidth()
    val size = if (small) 88.dp else 110.dp
    @Composable fun donut() {
        Box(Modifier.size(size).then(descriptor), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                val pen = Stroke(14.dp.toPx())
                drawArc(base, 0f, 360f, false, style = pen)
                if (total <= 0) return@Canvas
                var start = -90f
                plot.points.forEachIndexed { i, amount ->
                    val sweep = (amount * 360.0 / total).toFloat()
                    if (sweep > 0) drawArc(colors[i], start, sweep, false, style = pen)
                    start += sweep
                }
            }
            Illustration(when {
                plot.labels.first().startsWith("DPI") -> "chart"
                plot.labels.first() == "新投资人" -> "partners"
                plot.unit == "%" -> "scales"
                else -> "coins"
            }, Modifier.size(size * .47f))
        }
    }
    @Composable fun keyList() {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            plot.legend.forEachIndexed { i, label ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(colors[i], CircleShape))
                    Text(label, Modifier.padding(start = 8.dp), color = Ink, fontSize = 14.sp, lineHeight = 21.sp)
                }
            }
            if (total == 0.0) Hint("各部分均为 0，暂无占比。")
        }
    }
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) { donut(); keyList() }
    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        donut()
        Spacer(Modifier.width(15.dp))
        Box(Modifier.weight(1f)) { keyList() }
    }
}

@Composable private fun CurveChart(plot: AtlasPlot.Curve, descriptor: Modifier, miniature: Boolean, onPoint: ((Int) -> Unit)?) {
    val points = plot.points
    val base = Line
    val accent = if (points[plot.focus] < 0.0) Coral else Pine
    val muted = Muted
    val surface = SurfaceBase
    val text = rememberTextMeasurer()
    val low = minOf(0.0, points.min())
    val high = maxOf(0.0, points.max())
    val span = high - low
    val numb = remember(high, low, plot.unit) {
        listOf(high, (high + low) / 2.0, low).map { it.display() + plot.unit }
    }
    val labels = if (miniature) emptyList() else numb.map {
        text.measure(it, style = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp,
            color = muted, fontFamily = FontFamily.SansSerif), maxLines = 1)
    }
    val labelWidth = labels.maxOfOrNull { it.size.width } ?: 0
    val tap = if (onPoint == null) Modifier else {
        val current by rememberUpdatedState(onPoint)
        Modifier.pointerInput(points.size, labelWidth) {
            detectTapGestures { touch ->
                val start = (labelWidth + 9.dp.toPx()).coerceAtMost(size.width * .47f)
                val width = (size.width - 6.dp.toPx() - start).coerceAtLeast(1f)
                val fraction = ((touch.x - start) / width).coerceIn(0f, 1f)
                current((fraction * points.lastIndex).roundToInt())
            }
        }
    }
    Canvas(Modifier.fillMaxWidth().height(if (miniature) 50.dp else 126.dp)
        .padding(horizontal = 3.dp, vertical = if (miniature) 5.dp else 12.dp).then(descriptor).then(tap)) {
        val left = (labelWidth + 9.dp.toPx()).coerceAtMost(size.width * .47f)
        val right = size.width - 6.dp.toPx()
        val width = right - left
        fun xy(i: Int, value: Double) = Offset(
            left + width * i / points.lastIndex,
            if (span < .000001) size.height / 2f else size.height * ((high - value) / span).toFloat()
        )
        val zero = xy(0, 0.0).y
        for (j in 0..2) {
            val y = size.height * j / 2
            if (span < .000001 && j != 1) continue
            drawLine(base, Offset(left, y), Offset(right, y), if (y == zero) 1.5.dp.toPx() else 1.dp.toPx())
            if (!miniature) {
                val label = labels[j]
                drawText(label, topLeft = Offset(0f, y - label.size.height / 2f))
            }
        }
        val area = Path().apply {
            moveTo(left, zero)
            points.forEachIndexed { i, v -> val p = xy(i, v); lineTo(p.x, p.y) }
            lineTo(right, zero); close()
        }
        val shades = listOf(accent.copy(.23f), accent.copy(.025f))
        drawPath(area, Brush.verticalGradient(if (low < 0) shades.reversed() else shades))
        val point = xy(plot.focus, points[plot.focus])
        drawLine(accent.copy(.6f), point.copy(y = 0f), point.copy(y = size.height), 1.3.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
        points.forEachIndexed { i, value ->
            val p = xy(i, value)
            if (i > 0) drawLine(accent, xy(i - 1, points[i - 1]), p, 2.4.dp.toPx(), StrokeCap.Round)
        }
        points.forEachIndexed { i, value ->
            val p = xy(i, value)
            if (i == plot.focus) {
                drawCircle(accent.copy(.18f), 9.dp.toPx(), p)
                drawCircle(surface, 6.5.dp.toPx(), p)
                drawCircle(accent, 4.6.dp.toPx(), p)
            } else if (points.size <= 12) {
                drawCircle(accent, 2.8.dp.toPx(), p)
                drawCircle(surface, 1.3.dp.toPx(), p)
            }
        }
    }
    if (!miniature) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Hint("${plot.first} ${plot.xUnit}")
            SmallFlag(plot.tick(plot.focus), accent, if (low < 0) Peach else Mist)
            Hint("${plot.first + points.lastIndex} ${plot.xUnit}")
        }
        if (onPoint != null) Hint("点曲线可切换${plot.xLabel}，或用下方滑杆调整。", Modifier.padding(top = 5.dp))
    }
}

@Composable private fun Chart(plot: AtlasPlot, miniature: Boolean = false, onPoint: ((Int) -> Unit)? = null) {
    val colors = listOf(Pine, Color(0xffe4962e), if (isNight) Color(0xff92bdeb) else Color(0xff497ab0))
    val grey = Line
    val loss = Coral
    val descriptor = Modifier.semantics { contentDescription = plot.summary }
    when (plot) {
        is AtlasPlot.Parts -> {
            if (!miniature) { Breakdown(plot, colors, descriptor); return }
            val total = plot.points.sum()
            Canvas(Modifier.fillMaxWidth().height(11.dp).clip(CircleShape)
                .background(grey).then(descriptor)) {
                if (total == 0.0) return@Canvas
                var x = 0f
                plot.points.forEachIndexed { index, part ->
                    val width = size.width * (part / total).toFloat()
                    if (width > 0f) drawRect(colors[index], Offset(x, 0f), Size(width, size.height))
                    x += width
                }
            }
        }
        is AtlasPlot.Curve -> CurveChart(plot, descriptor, miniature, onPoint)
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
