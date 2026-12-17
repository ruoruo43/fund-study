package app.lumos.fund

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*

/** All interactions in this file are ephemeral. Only explicit recall buttons write AtlasMark. */
@Composable internal fun SceneDiagram(scene: AtlasScene, size: Int) {
    var selected by rememberSaveable(scene.uid) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        when {
            scene.uid == "1/1.1" -> TradeHarbor()
            scene.uid == "3/1.1" -> EquityLens(scene, selected) { selected = it }
            scene.kind == Diagram.Compare -> Comparison(scene)
            scene.kind == Diagram.Check -> {
                MiniChallenge(scene)
                Checkpoints(scene)
            }
            else -> {
                when (scene.kind) {
                    Diagram.Roles -> Constellation(scene, selected) { selected = it }
                    Diagram.Time -> Timeline(scene, selected) { selected = it }
                    else -> Voyage(scene, selected) { selected = it }
                }
                val stop = scene.stops[selected]
                Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                        Hint("${selected + 1} / ${scene.stops.size}    ${stop.label}", color = Pine)
                        Text(stop.text, Modifier.padding(top = 4.dp), color = Ink,
                            fontSize = size.sp, lineHeight = (size + 9).sp)
                    }
                    FilledTonalIconButton(onClick = { selected = (selected + 1) % scene.stops.size }) {
                        Icon(StudyIcons.arrowRight, "查看下一个节点")
                    }
                }
            }
        }
        if (scene.kind != Diagram.Check) MiniChallenge(scene)
    }
}

private val lagoon = Color(0xff07585b)
private val shell = Color(0xfffffcf0)
private val sunny = Color(0xffffc769)

@Composable private fun LabelledStop(
    scene: AtlasScene, i: Int, active: Boolean, modifier: Modifier, choose: (Int) -> Unit,
    side: Int, onWater: Boolean = false
) {
    val normal = if (onWater) lagoon else Ink
    Column(modifier.clip(controlShape).semantics { traversalIndex = i.toFloat() }
        .selectable(active, role = Role.RadioButton) { choose(i) }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(side.dp).background(if (active) shell else shell.copy(.58f), CircleShape)
            .then(if (active) Modifier.border(2.dp, lagoon, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
            Illustration(scene.case.images[i], Modifier.fillMaxSize(.8f))
        }
        Spacer(Modifier.height(5.dp))
        Text(scene.stops[i].label, Modifier.background(when {
            active -> lagoon
            onWater -> shell.copy(.92f)
            else -> Color.Transparent
        }, RoundedCornerShape(11.dp)).padding(horizontal = 5.dp, vertical = 4.dp),
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center,
            fontSize = 14.sp, lineHeight = 19.sp, color = if (active) Color.White else normal)
    }
}

@Composable private fun Voyage(scene: AtlasScene, selected: Int, choose: (Int) -> Unit) {
    val n = scene.stops.size
    val compact = compactStudyWidth()
    val side = if (compact) 51 else 60
    val harbor = picture("harbor")
    Box(Modifier.fillMaxWidth().clip(cardShape).background(Brush.verticalGradient(
        listOf(Color(0xffbef0ee), Color(0xffe1f8e8), Color(0xff83d3cc))))) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val ratio = maxOf(w / 360f, h / 206f)
            harbor.drawOn(this, (w - 360 * ratio) / 2, (h - 206 * ratio) / 2, 360 * ratio, 206 * ratio)
            val cell = w / n
            fun center(i: Int) = Offset(cell * (i + .5f), (22 + side / 2 + (i % 2) * 34).dp.toPx())
            for (i in 1 until n) {
                val a = center(i - 1)
                val b = center(i)
                val path = Path().apply {
                    moveTo(a.x, a.y)
                    cubicTo(a.x + cell * .5f, a.y, b.x - cell * .5f, b.y, b.x, b.y)
                }
                drawPath(path, Color.White, style = Stroke(5.dp.toPx()))
                drawPath(path, lagoon, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = if (i <= selected) null else PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx()))))
                val m = (a + b) / 2f
                drawCircle(lagoon, 7.dp.toPx(), m)
                val l = 2.5.dp.toPx()
                drawLine(Color.White, m - Offset(l / 2, l), m + Offset(l / 2, 0f), 1.6.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White, m + Offset(l / 2, 0f), m - Offset(l / 2, -l), 1.6.dp.toPx(), StrokeCap.Round)
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup().padding(top = 18.dp, bottom = 19.dp)) {
            scene.stops.indices.forEach { i ->
                LabelledStop(scene, i, i == selected, Modifier.weight(1f).padding(top = ((i % 2) * 34).dp),
                    choose, side, onWater = true)
            }
        }
    }
}

@Composable private fun Constellation(scene: AtlasScene, selected: Int, choose: (Int) -> Unit) {
    val connector = Pine
    val count = scene.stops.size
    val side = if (compactStudyWidth()) 49 else 57
    Box(Modifier.fillMaxWidth().clip(cardShape).background(Brush.radialGradient(listOf(Mist, Wash)))
        .padding(vertical = 8.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val c = center
            drawCircle(connector.copy(.05f), h * .38f, c)
            for (i in 0 until count) {
                val x = if (i == 2 && count == 3) w / 2 else if (i % 2 == 0) w / 4 else w * .75f
                val y = if (i < 2) (side / 2 + 5).dp.toPx() else h - (side / 2 + 38).dp.toPx()
                val path = Path().apply { moveTo(x, y); quadraticTo(x, c.y, c.x, c.y) }
                drawPath(path, connector.copy(if (i == selected) 1f else .36f),
                    style = Stroke(if (i == selected) 2.8.dp.toPx() else 1.4.dp.toPx()))
            }
        }
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            @Composable fun pair(indices: IntRange) {
                Row(Modifier.fillMaxWidth()) {
                    indices.forEach { i -> LabelledStop(scene, i, i == selected, Modifier.weight(1f), choose, side) }
                }
            }
            pair(0..1)
            Text(scene.title, Modifier.align(Alignment.CenterHorizontally).background(lagoon, CircleShape)
                .padding(horizontal = 18.dp, vertical = 9.dp), color = Color.White, fontSize = 16.sp,
                lineHeight = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            pair(2..count - 1)
        }
    }
}

@Composable private fun Timeline(scene: AtlasScene, selected: Int, choose: (Int) -> Unit) {
    val tint = Pine
    val inactive = Muted
    val base = SurfaceBase
    Column(Modifier.fillMaxWidth().clip(cardShape).background(Wash).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Illustration(scene.case.images[selected], Modifier.size(91.dp))
            Column(Modifier.weight(1f).padding(start = 17.dp)) {
                Hint(if (scene.uid == "1/2.3") "行业里程碑" else "阶段 ${selected + 1}", color = Pine)
                Heading(scene.stops[selected].label, 23)
            }
        }
        Spacer(Modifier.height(11.dp))
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            scene.stops.forEachIndexed { i, stop ->
                val active = i == selected
                Column(Modifier.weight(1f).selectable(active, role = Role.RadioButton) { choose(i) }.heightIn(min = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.fillMaxWidth().height(25.dp)) {
                        fun rail(start: Float, end: Float, on: Boolean) {
                            drawLine(if (on) tint else inactive.copy(.4f), Offset(start, center.y), Offset(end, center.y), 2.dp.toPx())
                        }
                        if (i > 0) rail(0f, center.x, i <= selected)
                        if (i < scene.stops.lastIndex) rail(center.x, size.width, i < selected)
                        drawCircle(if (i <= selected) tint else inactive, (if (active) 9.dp else 5.dp).toPx())
                        drawCircle(if (active) sunny else base, (if (active) 5.dp else 3.dp).toPx())
                    }
                    Text(stop.label.removeSuffix(" 年"), textAlign = TextAlign.Center,
                        color = if (active) Pine else Muted, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 14.sp, lineHeight = 22.sp)
                }
            }
        }
    }
}

@Composable private fun Checkpoints(scene: AtlasScene) {
    var checked by rememberSaveable(scene.uid) { mutableIntStateOf(0) }
    Column {
        Subhead("核对思路", "${checked.countOneBits()} / ${scene.stops.size}")
        scene.stops.forEachIndexed { i, stop ->
            val done = checked and (1 shl i) != 0
            Row(Modifier.fillMaxWidth().clip(controlShape).background(if (done) RightBg else Color.Transparent)
                .toggleable(done, role = Role.Checkbox) { checked = checked xor (1 shl i) }
                .padding(vertical = 11.dp, horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Illustration(scene.case.images[i], Modifier.size(43.dp))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text("${i + 1}  ${stop.label}", fontWeight = FontWeight.Bold, color = Ink, fontSize = 16.sp, lineHeight = 25.sp)
                    Text(stop.text, color = Muted, fontSize = 15.sp, lineHeight = 23.sp)
                }
                Box(Modifier.size(23.dp).background(if (done) Good else SurfaceBase, CircleShape)
                    .border(1.dp, if (done) Good else Muted, CircleShape), contentAlignment = Alignment.Center) {
                    if (done) Icon(StudyIcons.check, null, Modifier.size(17.dp), tint = if (isNight) Color.Black else Color.White)
                }
            }
            if (i != scene.stops.lastIndex) HorizontalDivider(Modifier.padding(start = 61.dp), color = Line)
        }
    }
}

@Composable private fun EquityLens(scene: AtlasScene, selected: Int, choose: (Int) -> Unit) {
    val equity = listOf("股东权益", "分红与退出价差", "退出时点通常不确定", "需要寻找买方与议价")
    val debt = listOf("对借款人的债权", "按约收取本息", "通常有约定到期日", "转让也受合同及规则限制")
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AtlasPicker(scene.stops.map { it.label }, selected, choose)
        PairView("issuer", "非上市股权", equity[selected], "certificate", "贷款", debt[selected])
        Hint("同一家企业，出资方式不同，享有的权利也不同。")
    }
}

@Composable private fun PairView(
    a: String, first: String, left: String, b: String, second: String, right: String
) {
    var hidden by rememberSaveable(first, second, left, right) { mutableIntStateOf(0) }
    val compact = compactStudyWidth()
    @Composable fun pane(scope: Modifier, i: Int, art: String, label: String, detail: String) {
        val cover = hidden and (1 shl i) != 0
        val tint = if (i == 0) Pine else Amber
        val bg = if (i == 0) Mist else cream
        Column(scope.background(Brush.verticalGradient(listOf(bg, SurfaceBase)))
            .clickable(onClickLabel = if (cover) "显示要点" else "遮住要点") { hidden = hidden xor (1 shl i) }
            .padding(horizontal = 11.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Illustration(art, Modifier.size(if (compact) 64.dp else 77.dp))
            Spacer(Modifier.height(9.dp))
            Text(label, color = tint, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                fontSize = 17.sp, lineHeight = 23.sp)
            Spacer(Modifier.height(6.dp))
            Text(if (cover) "轻触揭晓" else detail, color = if (cover) tint else Ink,
                textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 23.sp)
        }
    }
    Box(Modifier.fillMaxWidth().clip(cardShape).border(1.dp, Line, cardShape)) {
        if (LocalDensity.current.fontScale > 1.4f) {
            Column(Modifier.fillMaxWidth()) {
                pane(Modifier.fillMaxWidth(), 0, a, first, left)
                pane(Modifier.fillMaxWidth(), 1, b, second, right)
            }
        } else {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                pane(Modifier.weight(1f).fillMaxHeight(), 0, a, first, left)
                pane(Modifier.weight(1f).fillMaxHeight(), 1, b, second, right)
            }
            Box(Modifier.align(Alignment.TopCenter).padding(top = 35.dp).size(31.dp).background(SurfaceBase, CircleShape),
                contentAlignment = Alignment.Center) {
                Text("VS", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable private fun Comparison(scene: AtlasScene) {
    val steps = scene.stops
    var left by rememberSaveable(scene.uid) { mutableIntStateOf(0) }
    var right by rememberSaveable(scene.uid) { mutableIntStateOf(1) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        PairView(scene.case.images[left], steps[left].label, steps[left].text,
            scene.case.images[right], steps[right].label, steps[right].text)
        Hint("点图遮住解释，或换一项对照。")
        steps.indices.chunked(if (compactStudyWidth()) 1 else 2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                pair.forEach { i ->
                    val chosen = i == left || i == right
                    val tint = when (i) { left -> Pine; right -> Amber; else -> Muted }
                    val fill = when (i) { left -> Mist; right -> cream; else -> Wash }
                    Row(Modifier.weight(1f).fillMaxHeight().clip(controlShape).background(fill)
                        .selectable(selected = chosen, role = Role.Button) {
                            if (i == right) {
                                right = left
                                left = i
                            } else if (i != left) {
                                left = right
                                right = i
                            }
                        }.heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Illustration(scene.case.images[i], Modifier.size(27.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(steps[i].label, color = tint, fontSize = 15.sp, lineHeight = 22.sp,
                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable private fun MiniChallenge(scene: AtlasScene) {
    val task = scene.case
    var pick by rememberSaveable(scene.uid) { mutableIntStateOf(-1) }
    val correct = pick == task.answer
    Column(Modifier.fillMaxWidth().clip(cardShape).background(SurfaceBase).border(1.dp, Line, cardShape)
        .padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Illustration(if (scene.kind == Diagram.Check) task.images.first() else "compass", Modifier.size(34.dp))
            Spacer(Modifier.width(8.dp))
            Text("想一想", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Pine)
            Hint("不计入做题次数")
        }
        Text(task.prompt, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 26.sp)
        @Composable fun choice(index: Int, scope: Modifier) {
            val chosen = pick == index
            val positive = pick >= 0 && index == task.answer
            val tint = when { positive -> Good; chosen -> Coral; else -> Ink }
            val fill = when { positive -> RightBg; chosen -> Peach; else -> Wash }
            Row(scope.clip(controlShape).background(fill)
                .selectable(chosen, role = Role.RadioButton) { pick = index }.heightIn(min = 49.dp).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(when { positive -> "✓"; chosen -> "×"; else -> if (index == 0) "A" else "B" },
                    color = tint, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(task.choices[index], Modifier.padding(start = 8.dp), color = tint,
                    fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
        if (compactStudyWidth() || task.choices.any { it.length > 6 }) {
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                task.choices.indices.forEach { choice(it, Modifier.fillMaxWidth()) }
            }
        } else {
            Row(Modifier.fillMaxWidth().selectableGroup().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                task.choices.indices.forEach { choice(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        if (pick >= 0) {
            Text((if (correct) "对了。" else "再想一步：") + task.why,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = if (correct) Good else Ink, fontSize = 15.sp, lineHeight = 24.sp)
        }
    }
}
