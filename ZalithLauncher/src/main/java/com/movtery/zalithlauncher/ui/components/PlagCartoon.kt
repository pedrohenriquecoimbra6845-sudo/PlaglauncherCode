/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** The cartoon look of the cards: sky, sun or moon, clouds that drift, hills with a thick outline, and details of the scenery */

enum class SceneBody { None, Sun, Moon }

enum class SceneDecor { None, Trees, Snow, Embers }

class CartoonScene(
    val name: String,
    val skyTop: Color,
    val skyBottom: Color,
    val cloud: Color,
    val cloudShade: Color,
    val hillFar: Color,
    val hillNear: Color,
    val outline: Color,
    val body: SceneBody,
    val bodyColor: Color,
    val stars: Boolean,
    val decor: SceneDecor
)

/** The sceneries the player can choose for the Battle card */
val CartoonScenes = listOf(
    CartoonScene(
        "Céu azul", Color(0xFF3FA9FF), Color(0xFFBDEBFF), Color.White, Color(0xFFCBE3F7),
        Color(0xFF7BD66B), Color(0xFF4DB84A), Color(0xFF173A5C), SceneBody.Sun, Color(0xFFFFE066), false, SceneDecor.None
    ),
    CartoonScene(
        "Pôr do sol", Color(0xFF5B3AA8), Color(0xFFFFA45C), Color(0xFFFFE3D0), Color(0xFFF2A9A0),
        Color(0xFF8E3F8B), Color(0xFF5A2A73), Color(0xFF2B1038), SceneBody.Sun, Color(0xFFFFD27A), false, SceneDecor.None
    ),
    CartoonScene(
        "Noite de lua", Color(0xFF0B1240), Color(0xFF3A4FA0), Color(0xFFB9C4F2), Color(0xFF7D8CCB),
        Color(0xFF26356E), Color(0xFF16204A), Color(0xFF050A22), SceneBody.Moon, Color(0xFFFFF4C2), true, SceneDecor.None
    ),
    CartoonScene(
        "Floresta", Color(0xFF6FD1B0), Color(0xFFE9F9C8), Color.White, Color(0xFFD3EFD0),
        Color(0xFF3FA45B), Color(0xFF237A3F), Color(0xFF0E3A22), SceneBody.Sun, Color(0xFFFFF2A0), false, SceneDecor.Trees
    ),
    CartoonScene(
        "Nether", Color(0xFF2A0508), Color(0xFFB8321A), Color(0xFF8A7A78), Color(0xFF5E4B49),
        Color(0xFF6A1A12), Color(0xFF3C0C0A), Color(0xFF140203), SceneBody.None, Color.Transparent, false, SceneDecor.Embers
    ),
    CartoonScene(
        "Neve", Color(0xFF6EA8E8), Color(0xFFE6F4FF), Color.White, Color(0xFFC9DDF3),
        Color(0xFFE9F3FF), Color(0xFFCFE2F6), Color(0xFF1E3A5F), SceneBody.Sun, Color(0xFFFFF6C8), false, SceneDecor.Snow
    )
)

/** The fixed sceneries of the special cards */
val MediaScene = CartoonScene(
    "Palco", Color(0xFF2A0A3A), Color(0xFFB0307A), Color(0xFFFFB3D9), Color(0xFFD968A8),
    Color(0xFF4B1766), Color(0xFF2A0A3A), Color(0xFF10031C), SceneBody.None, Color.Transparent, true, SceneDecor.None
)

val CherryScene = CartoonScene(
    "Cerejeiras", Color(0xFFFF9EC4), Color(0xFFFFE6EF), Color(0xFFFFF4F8), Color(0xFFF8C6D8),
    Color(0xFFE56E9B), Color(0xFFC24B7C), Color(0xFF4A1230), SceneBody.Sun, Color(0xFFFFF0B0), false, SceneDecor.None
)

private class CloudSpec(val y: Float, val size: Float, val speed: Float, val phase: Float, val layer: Int)

private val Clouds = listOf(
    CloudSpec(0.13f, 0.075f, 0.007f, 0.85f, 0),
    CloudSpec(0.21f, 0.090f, 0.010f, 0.10f, 0),
    CloudSpec(0.34f, 0.075f, 0.008f, 0.55f, 0),
    CloudSpec(0.40f, 0.125f, 0.018f, 0.30f, 1),
    CloudSpec(0.27f, 0.115f, 0.016f, 0.75f, 1),
    CloudSpec(0.63f, 0.170f, 0.026f, 0.05f, 2),
    CloudSpec(0.57f, 0.145f, 0.022f, 0.60f, 2)
)

private const val TAU = (PI * 2.0).toFloat()

private fun frac(value: Float): Float = value - floor(value)

/** A four point star with curved sides: cheap and it reads well when small */
private fun DrawScope.drawSparkle(c: Offset, r: Float, color: Color) {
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

/** One cloud with a thick outline, a shaded belly and a little shine. [s] is the size, [cy] the line of its belly */
private fun DrawScope.drawCartoonCloud(cx: Float, cy: Float, s: Float, fill: Color, shade: Color, outline: Color) {
    val o = (s * 0.085f).coerceAtLeast(1.5f)
    val bumps = floatArrayOf(
        -0.60f, 0.02f, 0.30f,
        -0.20f, -0.20f, 0.42f,
        0.30f, -0.10f, 0.36f,
        0.66f, 0.06f, 0.26f
    )
    val baseLeft = cx - 0.90f * s
    val baseTop = cy - 0.02f * s
    val baseSize = Size(1.82f * s, 0.32f * s)
    val baseCorner = CornerRadius(0.16f * s)
    //the outline first: every part a little bigger, in the dark color
    var i = 0
    while (i < bumps.size) {
        drawCircle(outline, bumps[i + 2] * s + o, Offset(cx + bumps[i] * s, cy + bumps[i + 1] * s))
        i += 3
    }
    drawRoundRect(outline, Offset(baseLeft - o, baseTop - o), Size(baseSize.width + 2 * o, baseSize.height + 2 * o), CornerRadius(0.16f * s + o))
    //the body
    i = 0
    while (i < bumps.size) {
        drawCircle(fill, bumps[i + 2] * s, Offset(cx + bumps[i] * s, cy + bumps[i + 1] * s))
        i += 3
    }
    drawRoundRect(fill, Offset(baseLeft, baseTop), baseSize, baseCorner)
    //the belly in shade and the shine on the top
    drawRoundRect(shade, Offset(baseLeft + 0.05f * s, baseTop + 0.17f * s), Size(baseSize.width - 0.10f * s, 0.15f * s), CornerRadius(0.08f * s))
    drawCircle(Color.White.copy(alpha = 0.85f), 0.07f * s, Offset(cx - 0.34f * s, cy - 0.36f * s))
    drawCircle(Color.White.copy(alpha = 0.85f), 0.04f * s, Offset(cx - 0.18f * s, cy - 0.42f * s))
}

private fun DrawScope.drawSceneClouds(scene: CartoonScene, t: Float) {
    val w = size.width
    val h = size.height
    for (cloud in Clouds) {
        val s = cloud.size * w
        val span = w + 1.9f * s
        val x = ((cloud.phase * span + t * cloud.speed * w) % span) - 0.95f * s
        //the far ones fade into the sky, so the scenery has depth
        val far = when (cloud.layer) {
            0 -> 0.45f
            1 -> 0.2f
            else -> 0f
        }
        drawCartoonCloud(
            cx = x,
            cy = cloud.y * h + sin(t * 0.8f + cloud.phase * 9f) * 2.dp.toPx(),
            s = s,
            fill = lerp(scene.cloud, scene.skyBottom, far),
            shade = lerp(scene.cloudShade, scene.skyBottom, far),
            outline = lerp(scene.outline, scene.skyBottom, far * 1.4f)
        )
    }
}

private fun DrawScope.drawSceneFace(c: Offset, r: Float, outline: Color) {
    val dp = 1.dp.toPx()
    drawCircle(outline, r * 0.09f, Offset(c.x - r * 0.33f, c.y - r * 0.05f))
    drawCircle(outline, r * 0.09f, Offset(c.x + r * 0.33f, c.y - r * 0.05f))
    drawCircle(Color(0xFFFF8FA3).copy(alpha = 0.55f), r * 0.14f, Offset(c.x - r * 0.55f, c.y + r * 0.2f))
    drawCircle(Color(0xFFFF8FA3).copy(alpha = 0.55f), r * 0.14f, Offset(c.x + r * 0.55f, c.y + r * 0.2f))
    drawArc(
        color = outline,
        startAngle = 25f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(c.x - r * 0.28f, c.y - r * 0.02f),
        size = Size(r * 0.56f, r * 0.42f),
        style = Stroke(1.6f * dp, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawSceneBody(scene: CartoonScene, t: Float) {
    if (scene.body == SceneBody.None) return
    val dp = 1.dp.toPx()
    val r = size.width * 0.06f
    val c = Offset(size.width * 0.84f, size.height * 0.16f + sin(t * 1.2f) * 2.dp.toPx())
    if (scene.body == SceneBody.Sun) {
        rotate(degrees = t * 14f, pivot = c) {
            for (i in 0 until 10) {
                val a = i * TAU / 10f
                val inner = r * 1.3f
                val outer = r * (if (i % 2 == 0) 1.8f else 1.55f)
                val from = c + Offset(cos(a) * inner, sin(a) * inner)
                val to = c + Offset(cos(a) * outer, sin(a) * outer)
                drawLine(scene.outline, from, to, 5f * dp, StrokeCap.Round)
                drawLine(scene.bodyColor, from, to, 2.4f * dp, StrokeCap.Round)
            }
        }
    }
    drawCircle(scene.outline, r + 2.6f * dp, c)
    drawCircle(scene.bodyColor, r, c)
    drawCircle(Color.White.copy(alpha = 0.45f), r * 0.5f, c + Offset(-r * 0.3f, -r * 0.32f))
    if (scene.body == SceneBody.Moon) {
        //craters
        val crater = lerp(scene.bodyColor, scene.skyBottom, 0.3f)
        drawCircle(crater, r * 0.2f, c + Offset(r * 0.45f, -r * 0.45f))
        drawCircle(crater, r * 0.14f, c + Offset(r * 0.5f, r * 0.5f))
    }
    drawSceneFace(c, r, scene.outline)
}

private fun DrawScope.drawSceneStars(t: Float) {
    val w = size.width
    val h = size.height
    val dp = 1.dp.toPx()
    for (i in 0 until 16) {
        val x = frac(i * 0.381966f + 0.11f) * w
        val y = frac(i * 0.618034f + 0.3f) * h * 0.55f
        val twinkle = 0.5f + 0.5f * sin(t * 2f + i * 1.7f)
        drawSparkle(Offset(x, y), (2.5f + (i % 3)) * dp * (0.6f + 0.6f * twinkle), Color.White.copy(alpha = 0.55f + 0.45f * twinkle))
    }
}

private fun DrawScope.drawPine(x: Float, baseY: Float, height: Float, outline: Color) {
    val dp = 1.dp.toPx()
    val trunk = height * 0.12f
    drawRect(Color(0xFF6B4423), Offset(x - trunk / 2f, baseY - height * 0.2f), Size(trunk, height * 0.2f))
    for (i in 0 until 3) {
        val width = height * (0.56f - i * 0.14f)
        val top = baseY - height * (0.22f + 0.26f * (i + 1))
        val bottom = baseY - height * (0.12f + 0.26f * i)
        val triangle = Path().apply {
            moveTo(x, top)
            lineTo(x + width / 2f, bottom)
            lineTo(x - width / 2f, bottom)
            close()
        }
        drawPath(triangle, Color(0xFF2E9A4D))
        drawPath(triangle, outline, style = Stroke(1.8f * dp, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawHills(scene: CartoonScene) {
    val w = size.width
    val h = size.height
    val dp = 1.dp.toPx()
    val far = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.83f)
        cubicTo(w * 0.22f, h * 0.74f, w * 0.42f, h * 0.88f, w * 0.64f, h * 0.80f)
        cubicTo(w * 0.80f, h * 0.74f, w * 0.92f, h * 0.80f, w, h * 0.76f)
        lineTo(w, h)
        close()
    }
    drawPath(far, scene.hillFar)
    drawPath(far, scene.outline, style = Stroke(2.5f * dp, join = StrokeJoin.Round))
    if (scene.decor == SceneDecor.Trees) {
        drawPine(w * 0.13f, h * 0.81f, h * 0.17f, scene.outline)
        drawPine(w * 0.07f, h * 0.83f, h * 0.12f, scene.outline)
        drawPine(w * 0.87f, h * 0.79f, h * 0.16f, scene.outline)
    }
    val near = Path().apply {
        moveTo(0f, h)
        lineTo(0f, h * 0.92f)
        cubicTo(w * 0.28f, h * 0.84f, w * 0.52f, h * 0.97f, w * 0.74f, h * 0.89f)
        cubicTo(w * 0.88f, h * 0.84f, w * 0.95f, h * 0.88f, w, h * 0.86f)
        lineTo(w, h)
        close()
    }
    drawPath(near, scene.hillNear)
    drawPath(near, scene.outline, style = Stroke(2.5f * dp, join = StrokeJoin.Round))
}

/** Little things that fall or rise in the sceneries of snow and of the Nether */
private fun DrawScope.drawSceneDecor(scene: CartoonScene, t: Float) {
    val w = size.width
    val h = size.height
    val dp = 1.dp.toPx()
    when (scene.decor) {
        SceneDecor.Snow -> for (i in 0 until 26) {
            val speed = 0.05f + (i % 5) * 0.018f
            val y = frac(i * 0.37f + t * speed) * h
            val x = frac(i * 0.137f + 0.2f) * w + sin(t * 0.9f + i) * 6.dp.toPx()
            drawCircle(Color.White, (1.2f + (i % 3) * 0.8f) * dp, Offset(x, y))
        }
        SceneDecor.Embers -> for (i in 0 until 22) {
            val speed = 0.06f + (i % 4) * 0.02f
            val phase = frac(i * 0.29f + t * speed)
            val x = frac(i * 0.211f + 0.05f) * w + sin(t * 1.4f + i) * 5.dp.toPx()
            drawCircle(Color(0xFFFFA040).copy(alpha = 1f - phase), (1.3f + (i % 3) * 0.8f) * dp, Offset(x, h * (1.02f - phase)))
        }
        else -> Unit
    }
}

/**
 * The whole scenery of a card. Over a photo ([sky] false) only the sparkles are drawn, so the photo is not hidden.
 */
fun DrawScope.drawCartoonScene(scene: CartoonScene, ms: Long, sky: Boolean = true) {
    val t = ms / 1000f
    val dp = 1.dp.toPx()
    if (sky) {
        drawRect(Brush.verticalGradient(listOf(scene.skyTop, scene.skyBottom)))
        if (scene.stars) drawSceneStars(t)
        drawSceneBody(scene, t)
        drawSceneClouds(scene, t)
        drawHills(scene)
        drawSceneDecor(scene, t)
    }
    //sparkles that blink around the card
    for (i in 0 until 6) {
        val x = frac(i * 0.447f + 0.13f) * size.width
        val y = frac(i * 0.731f + 0.21f) * size.height * 0.8f
        val blink = (sin(t * 2.4f + i * 2.1f) * 0.5f + 0.5f)
        if (blink > 0.35f) drawSparkle(Offset(x, y), (3f + (i % 2) * 2f) * dp * blink, Color.White.copy(alpha = 0.9f * blink))
    }
}

/** Only the clouds, to float over something that already has its own background (the Top card) */
fun DrawScope.drawCartoonClouds(scene: CartoonScene, ms: Long) {
    drawSceneClouds(scene, ms / 1000f)
}

/** A soft platform under the feet of the player */
fun DrawScope.drawCartoonPlatform(outline: Color) {
    val dp = 1.dp.toPx()
    val w = size.width * 0.36f
    val h = size.height * 0.055f
    val top = Offset((size.width - w) / 2f, size.height * 0.775f)
    drawOval(Color.Black.copy(alpha = 0.28f), top + Offset(0f, 3f * dp), Size(w, h))
    drawOval(outline.copy(alpha = 0.55f), top, Size(w, h), style = Stroke(2f * dp))
}

/** The thick dark border and the shine of a cartoon card; call it after the content, inside the clip of the card */
fun DrawScope.drawCartoonFrame(ms: Long, accent: Color) {
    val dp = 1.dp.toPx()
    val corner = CornerRadius(18.dp.toPx())
    val stroke = 4.dp.toPx()
    drawRoundRect(
        color = Color(0xFF120A26),
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = corner,
        style = Stroke(stroke)
    )
    val inner = stroke + 0.75f * dp
    drawRoundRect(
        color = accent.copy(alpha = 0.7f),
        topLeft = Offset(inner, inner),
        size = Size(size.width - inner * 2f, size.height - inner * 2f),
        cornerRadius = CornerRadius(14.dp.toPx()),
        style = Stroke(1.5f * dp)
    )
    //the shine on the top left
    val glossY = stroke + 5.dp.toPx()
    drawLine(Color.White.copy(alpha = 0.6f), Offset(22.dp.toPx(), glossY), Offset(size.width * 0.3f, glossY), 2.4f * dp, StrokeCap.Round)
    drawCircle(Color.White.copy(alpha = 0.6f), 1.6f * dp, Offset(size.width * 0.3f + 8.dp.toPx(), glossY))
    //a sparkle that pulses in the corner
    val pulse = 0.6f + 0.4f * sin(ms / 1000f * 3f)
    drawSparkle(Offset(size.width - 20.dp.toPx(), 22.dp.toPx()), 7.dp.toPx() * pulse, Color.White.copy(alpha = 0.9f))
}

/** Text with a thick dark outline, like the letters of a cartoon */
@Composable
fun CartoonText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    outline: Color = Color(0xFF140A28),
    outlineWidth: Float = 7f,
    maxLines: Int = 1
) {
    Box(modifier) {
        Text(
            text = text,
            color = outline,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(drawStyle = Stroke(width = outlineWidth, join = StrokeJoin.Round))
        )
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 3f), 0f))
        )
    }
}

/** The ribbon behind the name: a gradient, a thick border and a shine */
@Composable
fun CartoonPlate(colors: List<Color>, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(colors))
            .border(3.dp, Color(0xFF140A28), shape)
            .drawWithContent {
                drawContent()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f),
                    topLeft = Offset(6.dp.toPx(), 4.dp.toPx()),
                    size = Size(size.width - 12.dp.toPx(), size.height * 0.30f),
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
            }
            .padding(horizontal = 14.dp, vertical = 1.dp)
    ) {
        content()
    }
}
