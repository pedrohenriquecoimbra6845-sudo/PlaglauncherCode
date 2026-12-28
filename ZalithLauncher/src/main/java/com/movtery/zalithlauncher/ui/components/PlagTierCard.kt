/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The card of a prestige tier: a tall card with a scenery of its own (an original drawing for every tier), the emblem on
 * top and the name of the tier on a plate at the bottom. The corners are cut in steps, like pixels.
 */

private val Ink = Color(0xFF120A26)
private const val TWO_PI = (PI * 2.0).toFloat()

/** The ms of a card that does not move: any value works, this one has the lights in a good place */
private const val STILL_MS = 1500L

private fun pixelCardPath(w: Float, h: Float, s: Float): Path = Path().apply {
    moveTo(2 * s, 0f)
    lineTo(w - 2 * s, 0f)
    lineTo(w - 2 * s, s)
    lineTo(w - s, s)
    lineTo(w - s, 2 * s)
    lineTo(w, 2 * s)
    lineTo(w, h - 2 * s)
    lineTo(w - s, h - 2 * s)
    lineTo(w - s, h - s)
    lineTo(w - 2 * s, h - s)
    lineTo(w - 2 * s, h)
    lineTo(2 * s, h)
    lineTo(2 * s, h - s)
    lineTo(s, h - s)
    lineTo(s, h - 2 * s)
    lineTo(0f, h - 2 * s)
    lineTo(0f, 2 * s)
    lineTo(s, 2 * s)
    lineTo(s, s)
    lineTo(2 * s, s)
    close()
}

private class PixelCardShape(private val step: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(pixelCardPath(size.width, size.height, with(density) { step.toPx() }))
}

private fun DrawScope.fillOutline(path: Path, fill: Color, width: Float) {
    drawPath(path, fill)
    drawPath(path, Ink, style = Stroke(width, join = StrokeJoin.Round))
}

private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(c.x, c.y - r)
        quadraticTo(c.x, c.y, c.x + r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y + r)
        quadraticTo(c.x, c.y, c.x - r, c.y)
        quadraticTo(c.x, c.y, c.x, c.y - r)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.leaf(base: Offset, length: Float, degrees: Float, fill: Color) {
    val dp = 1.dp.toPx()
    rotate(degrees, base) {
        val path = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(base.x + length * 0.5f, base.y - length * 0.45f, base.x + length, base.y)
            quadraticTo(base.x + length * 0.5f, base.y + length * 0.45f, base.x, base.y)
            close()
        }
        fillOutline(path, fill, 2f * dp)
    }
}

private fun DrawScope.gear(c: Offset, r: Float, teeth: Int, degrees: Float, fill: Color) {
    val dp = 1.dp.toPx()
    val step = TWO_PI / teeth
    val rotation = degrees * PI.toFloat() / 180f
    val path = Path()
    for (k in 0 until teeth) {
        val a = rotation + k * step
        val angles = floatArrayOf(a - 0.5f * step, a - 0.26f * step, a + 0.26f * step, a + 0.5f * step)
        val radii = floatArrayOf(0.78f, 1f, 1f, 0.78f)
        for (j in 0 until 4) {
            val x = c.x + cos(angles[j]) * r * radii[j]
            val y = c.y + sin(angles[j]) * r * radii[j]
            if (k == 0 && j == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
    }
    path.close()
    fillOutline(path, fill, 2.2f * dp)
    drawCircle(Ink, r * 0.34f, c)
    drawCircle(lerp(fill, Ink, 0.45f), r * 0.24f, c)
}

private fun DrawScope.flame(x: Float, baseY: Float, height: Float, width: Float, sway: Float, fill: Color, line: Float) {
    val path = Path().apply {
        moveTo(x - width, baseY)
        cubicTo(x - width * 1.1f, baseY - height * 0.45f, x - width * 0.2f, baseY - height * 0.55f, x + sway, baseY - height)
        cubicTo(x + width * 0.3f, baseY - height * 0.55f, x + width * 1.1f, baseY - height * 0.45f, x + width, baseY)
        close()
    }
    fillOutline(path, fill, line)
}

/** The scenery of every tier: all of them drawn here, none is a copy of anything */
private fun DrawScope.drawTierMotif(level: Int, ms: Long) {
    val w = size.width
    val h = size.height
    val dp = 1.dp.toPx()
    val t = ms / 1000f
    val cx = w / 2f
    when (level) {
        0 -> {
            //a sprout on a hill
            val hill = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.74f)
                quadraticTo(cx, h * 0.58f, w, h * 0.74f)
                lineTo(w, h)
                close()
            }
            fillOutline(hill, Color(0xFF6C8F5B), 2.5f * dp)
            val base = Offset(cx, h * 0.66f)
            val tip = Offset(cx + sin(t * 1.6f) * 2f * dp, h * 0.50f)
            drawLine(Ink, base, tip, 6f * dp, StrokeCap.Round)
            drawLine(Color(0xFF7BD66B), base, tip, 3f * dp, StrokeCap.Round)
            leaf(Offset(cx, h * 0.54f), w * 0.22f, -25f + sin(t * 1.6f) * 6f, Color(0xFF7BD66B))
            leaf(Offset(cx, h * 0.58f), w * 0.20f, 205f - sin(t * 1.6f) * 6f, Color(0xFF5CBF57))
        }
        1 -> {
            //a pile of copper ingots
            val iw = w * 0.24f
            val ih = h * 0.075f
            fun ingot(x: Float, y: Float) {
                val path = Path().apply {
                    moveTo(x + iw * 0.12f, y)
                    lineTo(x + iw * 0.88f, y)
                    lineTo(x + iw, y + ih)
                    lineTo(x, y + ih)
                    close()
                }
                fillOutline(path, Color(0xFFE0894A), 2.2f * dp)
                drawLine(Color.White.copy(alpha = 0.55f), Offset(x + iw * 0.22f, y + ih * 0.3f), Offset(x + iw * 0.6f, y + ih * 0.3f), 2f * dp, StrokeCap.Round)
            }
            val baseY = h * 0.70f
            for (i in 0..2) ingot(cx - iw * 1.65f + i * iw * 1.1f, baseY)
            for (i in 0..1) ingot(cx - iw * 1.1f + i * iw * 1.1f, baseY - ih * 1.15f)
            ingot(cx - iw * 0.55f, baseY - ih * 2.3f)
        }
        2 -> {
            //two gears that turn together
            gear(Offset(w * 0.38f, h * 0.58f), w * 0.18f, 10, t * 20f, Color(0xFFC9D2DA))
            gear(Offset(w * 0.65f, h * 0.48f), w * 0.12f, 8, 11f - t * 30f, Color(0xFF9AA5AF))
        }
        3 -> {
            //a coin in a burst of rays
            val c = Offset(cx, h * 0.56f)
            rotate(t * 12f, c) {
                for (i in 0 until 12) {
                    val a = i * TWO_PI / 12f
                    val spread = 0.13f
                    val ray = Path().apply {
                        moveTo(c.x, c.y)
                        lineTo(c.x + cos(a - spread) * w, c.y + sin(a - spread) * w)
                        lineTo(c.x + cos(a + spread) * w, c.y + sin(a + spread) * w)
                        close()
                    }
                    drawPath(ray, Color(0xFFFFE066).copy(alpha = if (i % 2 == 0) 0.30f else 0.14f))
                }
            }
            val r = w * 0.17f
            drawCircle(Ink, r + 2.5f * dp, c)
            drawCircle(Color(0xFFFFD23F), r, c)
            drawCircle(Color(0xFFD19A00), r * 0.72f, c, style = Stroke(2.2f * dp))
            sparkle(c, r * 0.5f, Color(0xFFD19A00))
            drawArc(Color.White.copy(alpha = 0.7f), 200f, 60f, false, Offset(c.x - r * 0.85f, c.y - r * 0.85f), Size(r * 1.7f, r * 1.7f), style = Stroke(2.4f * dp, cap = StrokeCap.Round))
        }
        4 -> {
            //crystals that grow from the ground
            val baseY = h * 0.80f
            val shards = listOf(Triple(0.28f, 0.28f, 0.20f), Triple(0.50f, 0.40f, 0.26f), Triple(0.72f, 0.25f, 0.18f))
            shards.forEachIndexed { i, (xf, hf, wf) ->
                val sx = w * xf
                val top = baseY - h * hf
                val half = w * wf / 2f
                val shoulder = top + (baseY - top) * 0.28f
                val left = Path().apply {
                    moveTo(sx, top); lineTo(sx - half, shoulder); lineTo(sx - half * 0.8f, baseY); lineTo(sx, baseY); close()
                }
                val right = Path().apply {
                    moveTo(sx, top); lineTo(sx + half, shoulder); lineTo(sx + half * 0.8f, baseY); lineTo(sx, baseY); close()
                }
                drawPath(left, Color(0xFFBFF8FF))
                drawPath(right, Color(0xFF3FB7D8))
                val whole = Path().apply {
                    moveTo(sx, top); lineTo(sx + half, shoulder); lineTo(sx + half * 0.8f, baseY)
                    lineTo(sx - half * 0.8f, baseY); lineTo(sx - half, shoulder); close()
                }
                drawPath(whole, Ink, style = Stroke(2.4f * dp, join = StrokeJoin.Round))
                val glint = 0.5f + 0.5f * sin(t * 2.5f + i * 1.9f)
                sparkle(Offset(sx - half * 0.35f, shoulder), 6f * dp * glint, Color.White.copy(alpha = glint))
            }
        }
        5 -> {
            //dark ground with cracks of lava and embers
            val rock = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.60f)
                lineTo(w * 0.25f, h * 0.55f)
                lineTo(w * 0.5f, h * 0.62f)
                lineTo(w * 0.78f, h * 0.54f)
                lineTo(w, h * 0.60f)
                lineTo(w, h)
                close()
            }
            fillOutline(rock, Color(0xFF3A2030), 2.5f * dp)
            val pulse = 0.65f + 0.35f * sin(t * 3f)
            val cracks = listOf(
                listOf(0.20f to 0.88f, 0.34f to 0.78f, 0.30f to 0.70f, 0.46f to 0.64f),
                listOf(0.80f to 0.90f, 0.66f to 0.80f, 0.72f to 0.72f, 0.58f to 0.66f)
            )
            for (points in cracks) {
                val crack = Path().apply {
                    moveTo(w * points[0].first, h * points[0].second)
                    for (k in 1 until points.size) lineTo(w * points[k].first, h * points[k].second)
                }
                drawPath(crack, Color(0xFFFF7A1A).copy(alpha = 0.35f * pulse), style = Stroke(8f * dp, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(crack, Color(0xFFFFC04D), style = Stroke(2.6f * dp, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            for (i in 0 until 8) {
                val phase = (t * (0.18f + (i % 3) * 0.05f) + i * 0.17f) % 1f
                drawCircle(Color(0xFFFFA040).copy(alpha = 1f - phase), (1.3f + (i % 3)) * dp, Offset(w * (0.18f + i * 0.095f), h * (0.78f - phase * 0.35f)))
            }
        }
        6 -> {
            //lightning
            val flicker = 0.7f + 0.3f * sin(t * 7f)
            drawCircle(Color(0xFFD08CFF).copy(alpha = 0.30f * flicker), w * 0.34f, Offset(cx, h * 0.56f))
            fun bolt(x: Float, top: Float, scale: Float, alpha: Float) {
                val unit = floatArrayOf(0.55f, 0f, 0.15f, 0.55f, 0.45f, 0.55f, 0.25f, 1f, 0.85f, 0.40f, 0.55f, 0.40f, 0.85f, 0f)
                val bw = w * 0.34f * scale
                val bh = h * 0.45f * scale
                val path = Path()
                var i = 0
                while (i < unit.size) {
                    val px = x + (unit[i] - 0.5f) * bw
                    val py = top + unit[i + 1] * bh
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    i += 2
                }
                path.close()
                drawPath(path, Color(0xFFFFF3A0).copy(alpha = alpha))
                drawPath(path, Ink.copy(alpha = alpha), style = Stroke(2.2f * dp, join = StrokeJoin.Round))
            }
            bolt(w * 0.36f, h * 0.36f, 1f, flicker)
            bolt(w * 0.68f, h * 0.46f, 0.75f, 1.2f - flicker)
            for (i in 0 until 5) {
                val twinkle = (sin(t * 3f + i * 1.7f) * 0.5f + 0.5f)
                sparkle(Offset(w * (0.15f + i * 0.17f), h * (0.40f + (i % 2) * 0.28f)), 5f * dp * twinkle, Color.White.copy(alpha = twinkle))
            }
        }
        7 -> {
            //a rainbow of six bands and stars
            val colors = listOf(Color(0xFFFF4B4B), Color(0xFFFF9A1F), Color(0xFFFFE066), Color(0xFF59D96B), Color(0xFF4FB4FF), Color(0xFFB07CFF))
            val c = Offset(cx, h * 0.74f)
            val span = w * 0.05f
            val outer = w * 0.42f
            val mid = outer - span * 2.5f
            drawArc(Ink, 180f, 180f, false, Offset(c.x - mid, c.y - mid), Size(mid * 2f, mid * 2f), style = Stroke(span * 6f + 5f * dp))
            colors.forEachIndexed { i, color ->
                val r = outer - i * span
                drawArc(color, 180f, 180f, false, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(span * 0.95f))
            }
            for (i in 0 until 7) {
                val twinkle = (sin(t * 2.2f + i * 1.3f) * 0.5f + 0.5f)
                sparkle(Offset(w * (0.12f + i * 0.13f), h * (0.30f + (i * 37 % 40) / 100f)), (3f + (i % 3) * 2f) * dp * (0.4f + twinkle), Color.White.copy(alpha = 0.5f + 0.5f * twinkle))
            }
        }
        else -> {
            //fire that does not go out
            val base = h * 0.80f
            for (i in 0 until 2) {
                val side = if (i == 0) -1f else 1f
                flame(cx + side * w * 0.26f, base, h * 0.20f * (1f + 0.1f * sin(t * 8f + i)), w * 0.09f, sin(t * 5f + i) * w * 0.02f, Color(0xFFFF6A2B), 2f * dp)
            }
            flame(cx, base, h * 0.36f * (1f + 0.08f * sin(t * 9f)), w * 0.17f, sin(t * 5f) * w * 0.03f, Color(0xFFFF3B30), 2.4f * dp)
            flame(cx, base, h * 0.27f * (1f + 0.08f * sin(t * 9f + 1f)), w * 0.11f, sin(t * 5f + 1f) * w * 0.025f, Color(0xFFFF9A1F), 2f * dp)
            flame(cx, base, h * 0.17f * (1f + 0.08f * sin(t * 9f + 2f)), w * 0.06f, sin(t * 5f + 2f) * w * 0.02f, Color(0xFFFFE066), 1.6f * dp)
        }
    }
}

@Composable
fun PlagTierCard(
    level: Int,
    reached: Boolean,
    current: Boolean,
    hoursLeft: Long,
    animated: Boolean,
    clock: MutableLongState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val index = level.coerceIn(0, PlagTiers.lastIndex)
    val tier = PlagTiers[index]
    val shape = remember { PixelCardShape(5.dp) }
    Box(
        modifier = modifier
            .alpha(if (reached) 1f else 0.6f)
            .aspectRatio(0.72f)
            .clip(shape)
            .clickable(onClick = onClick)
            .drawWithContent {
                drawContent()
                val path = pixelCardPath(size.width, size.height, 5.dp.toPx())
                if (current) {
                    drawPath(path, Color(0xFFFFD54A), style = Stroke(10.dp.toPx(), join = StrokeJoin.Miter))
                    drawPath(path, Ink, style = Stroke(5.dp.toPx(), join = StrokeJoin.Miter))
                } else {
                    drawPath(path, Ink, style = Stroke(8.dp.toPx(), join = StrokeJoin.Miter))
                }
                drawLine(Color.White.copy(alpha = 0.55f), Offset(16.dp.toPx(), 10.dp.toPx()), Offset(size.width * 0.35f, 10.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val ms = if (animated) clock.longValue else STILL_MS
            drawRect(Brush.verticalGradient(listOf(lerp(tier.second, Color.Black, 0.25f), lerp(tier.second, tier.first, 0.55f))))
            //the flat smoke stays in the background (behind the scenery), in the colors of the tier
            drawPlagSmoke(index, ms)
            drawTierMotif(index, ms)
        }
        Canvas(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
                .size(width = (if (index >= 3) 112 else 52).dp, height = 44.dp)
        ) {
            drawTierBadge(index, Offset(size.width / 2f, size.height / 2f), size.height * 0.40f, if (animated) clock.longValue else -1L)
        }
        if (current) {
            Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 12.dp)) {
                CartoonPlate(listOf(Color(0xFF59D96B), Color(0xFF1E8A3C))) {
                    CartoonText(text = "VOCÊ", fontSize = 9.sp, outlineWidth = 4f)
                }
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            CartoonPlate(listOf(tier.first, tier.second)) {
                CartoonText(text = tier.name.uppercase(), fontSize = 13.sp, outlineWidth = 6f)
            }
            CartoonText(
                text = tier.need + if (!reached) " • faltam $hoursLeft h" else "",
                fontSize = 10.sp,
                outlineWidth = 5f
            )
        }
    }
}
