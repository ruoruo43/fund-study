package app.lumos.fund

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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

/** One bond, two distinct exchanges. Both the movement and the final counterparties are visible.
 * Coordinates are in the artboard; the explanation below is also available at the user's text size. */
@Composable internal fun TradeHarbor() {
    var phase by rememberSaveable { mutableIntStateOf(0) }
    var replay by remember { mutableIntStateOf(0) }
    val move = remember { Animatable(.5f) }
    LaunchedEffect(phase, replay) {
        if (replay != 0) {
            move.snapTo(0f)
            move.animateTo(1f, tween(1500, easing = FastOutSlowInEasing))
            move.snapTo(.5f)
        }
    }
    val issue = phase == 0
    val payer = picture(if (issue) "investor" else "buyer")
    val payee = picture(if (issue) "issuer" else "investor")
    val harbor = picture("harbor")
    val cash = picture("coins")
    val bond = picture("certificate")
    val money = if (issue) "100 元" else "98 元"
    val left = if (issue) "认购人小林" else "买家小周"
    val right = if (issue) "发行企业" else "卖家小林"
    val text = rememberTextMeasurer()
    val headline = if (issue) "企业收到 100 元" else "小林收到 98 元"
    val explanation = if (issue) "小林认购新发行的债券，钱进了企业。企业融资，小林拥有债权。"
        else "小林把原来的债券卖给小周。这次买卖没有发行新债，企业不再收款。"
    val descriptor = "$left 付 $money 给 $right，$right 将 1 张债券交给 $left。"
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AtlasPicker(listOf("首次发行", "二级转手"), phase) {
            phase = it
            replay++
        }
        Column(Modifier.fillMaxWidth().clip(cardShape).background(SurfaceBase).border(1.dp, Line, cardShape)) {
            Box(Modifier.fillMaxWidth().background(Color(0xffc4ece6)), contentAlignment = Alignment.Center) {
                Canvas(Modifier.widthIn(max = 560.dp).fillMaxWidth().aspectRatio(360f / 206)
                    .semantics { contentDescription = descriptor }
                    .clickable(role = Role.Button, onClickLabel = "播放钱与债券的交换") { replay++ }) {
                    val d = size.width / 360f
                    val sea = Color(0xff074b55)
                    val rust = Color(0xff983f0c)
                    val unit = this
                    drawRect(Brush.verticalGradient(listOf(Color(0xffb7edf4), Color(0xffeafaf1), Color(0xffdbf0ec))))
                    scale(d, pivot = Offset.Zero) {
                        harbor.drawOn(this, 0f, 0f, 360f, 206f)
                        payer.drawOn(this, 3f, 35f, 110f, 110f)
                        payee.drawOn(this, 247f, 35f, 110f, 110f)
                        fun arrow(path: Path, a: Offset, b: Offset, c: Offset, color: Color) {
                            val tip = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y) }
                            for (shape in listOf(path, tip)) {
                                drawPath(shape, Color.White.copy(.85f), style = Stroke(5.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                drawPath(shape, color, style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                        arrow(Path().apply { moveTo(106f, 75f); quadraticTo(180f, 27f, 254f, 75f) },
                            Offset(250f, 61f), Offset(254f, 75f), Offset(240f, 77f), sea)
                        arrow(Path().apply { moveTo(254f, 103f); quadraticTo(180f, 151f, 106f, 103f) },
                            Offset(120f, 101f), Offset(106f, 103f), Offset(110f, 117f), rust)
                        val t = move.value
                        val dy = 96 * t * (1 - t)
                        fun token(art: PaintedPicture, x: Float, y: Float) {
                            drawCircle(Color(0xfffffdf4), 18f, Offset(x, y))
                            art.drawOn(this, x - 15f, y - 15f, 30f, 30f)
                        }
                        token(cash, 106 + 148 * t, 75 - dy)
                        token(bond, 254 - 148 * t, 103 + dy)
                    }
                    fun label(content: String, x: Float, y: Float, fontsize: Float, color: Color, bg: Color? = null) {
                        val measured = text.measure(content, style = TextStyle(color = color,
                            fontWeight = FontWeight.Bold, fontSize = with(unit) { (fontsize * d).toSp() }), maxLines = 1)
                        val p = Offset(x * d - measured.size.width / 2f, y * d - measured.size.height / 2f)
                        if (bg != null) drawRoundRect(bg, p - Offset(10 * d, 3 * d),
                            Size(measured.size.width + 20 * d, measured.size.height + 6 * d), CornerRadius(18 * d))
                        drawText(measured, topLeft = p)
                    }
                    label(money, 180f, 20f, 18f, sea)
                    label("1 张债券", 180f, 161f, 15f, rust, Color(0xfffff2d8))
                    label(left, 58f, 161f, 14f, sea, Color(0xfff8fffa))
                    label(right, 302f, 161f, 14f, sea, Color(0xfff8fffa))
                }
            }
            Column(Modifier.fillMaxWidth().padding(start = 15.dp, end = 13.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(headline, Modifier.weight(1f), color = Pine, fontSize = 19.sp, lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold)
                    TextButton(onClick = { replay++ }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text("重播", fontSize = 14.sp)
                    }
                }
                Text(explanation, color = Ink, fontSize = 16.sp, lineHeight = 25.sp)
                Hint("示例价格，不计利息与费用。", Modifier.padding(top = 5.dp))
            }
        }
    }
}
