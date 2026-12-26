/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Plag Launcher: the black and white lava. It is drawn inside the tubes of the install screen and inside the Plag logo of the
 * welcome screen. The lava is white at the top and gets grey at the bottom, its top moves like a wave, dark drops of lava rise
 * inside it and small bright bubbles go up.
 */

/** The size that the "P" mask has (width / height), to give the logo the right shape */
const val PLAG_LOGO_ASPECT = 225f / 417f

/**
 * Draws the lava in the rectangle ([left], [top], [width], [height]), filled up to [level] (0 to 1) from the bottom.
 * [seconds] moves the wave and the drops; give 0 for a still picture. The caller clips it (tube) or masks it (logo).
 */
fun DrawScope.drawPlagLava(left: Float, top: Float, width: Float, height: Float, level: Float, seconds: Float) {
    val lv = level.coerceIn(0f, 1f)
    if (lv <= 0.003f || width <= 0f || height <= 0f) return
    val bottom = top + height
    val surface = top + height * (1f - lv)
    val amp = if (lv >= 0.995f) 0f else minOf(3.4.dp.toPx(), height * 0.03f)

    val path = Path()
    path.moveTo(left, bottom)
    val steps = 18
    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val wave = sin(u * 9f + seconds * 2.4f) * amp + sin(u * 5.2f - seconds * 1.6f) * amp * 0.6f
        path.lineTo(left + width * u, surface + wave)
    }
    path.lineTo(left + width, bottom)
    path.close()
    drawPath(
        path,
        brush = Brush.verticalGradient(
            0f to Color.White,
            0.22f to Color(0xFFEDEDED),
            1f to Color(0xFF6B6B6B),
            startY = surface - amp,
            endY = bottom
        )
    )

    //the heat above the surface
    if (lv < 0.995f) {
        val glow = 14.dp.toPx()
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.40f)),
                startY = surface - glow - amp,
                endY = surface
            ),
            topLeft = Offset(left, surface - glow - amp),
            size = Size(width, glow + amp)
        )
    }

    val lava = (bottom - surface).coerceAtLeast(1f)
    //dark drops that rise slowly and bend from side to side
    for (i in 0 until 5) {
        val radius = width * (0.075f + 0.045f * ((i * 37) % 3) / 2f)
        if (lava < radius * 3.2f) continue
        val phase = (seconds * (0.07f + 0.015f * i) + i * 0.21f) % 1f
        val y = bottom - radius - phase * (lava - radius * 2.4f)
        val x = left + width * (0.5f + 0.26f * sin(seconds * 0.9f + i * 1.7f))
        val squash = 0.75f + 0.25f * sin(phase * PI.toFloat())
        drawCircle(Color.Black.copy(alpha = 0.30f), radius * squash, Offset(x, y))
    }
    //small bright bubbles
    for (i in 0 until 4) {
        if (lava < 20.dp.toPx()) break
        val phase = (seconds * (0.16f + 0.03f * i) + i * 0.27f) % 1f
        val y = bottom - phase * lava
        val x = left + width * (0.25f + 0.5f * ((i * 53) % 10) / 10f) + sin(seconds * 2f + i) * 2.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.55f * (1f - phase)), (1.2f + i % 2).dp.toPx(), Offset(x, y))
    }

    //the bright edge of the surface
    if (amp > 0f) {
        val edge = Path()
        for (i in 0..steps) {
            val u = i / steps.toFloat()
            val wave = sin(u * 9f + seconds * 2.4f) * amp + sin(u * 5.2f - seconds * 1.6f) * amp * 0.6f
            if (i == 0) edge.moveTo(left, surface + wave) else edge.lineTo(left + width * u, surface + wave)
        }
        drawPath(edge, Color.White, style = Stroke(1.6.dp.toPx()))
    }
}

/**
 * A tube of glass with black and white lava inside it, filled up to [level]. With [animated] false (waiting or finished) the picture
 * is still and does not read the clock, so it costs nothing while the other tubes move.
 */
@Composable
fun PlagLavaTube(
    level: Float,
    animated: Boolean,
    clock: MutableLongState,
    modifier: Modifier = Modifier
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val tube = Path().apply { addRoundRect(RoundRect(0f, 0f, w, h, CornerRadius(w / 2f, w / 2f))) }
        drawPath(tube, Color.Black.copy(alpha = 0.62f))
        clipPath(tube) {
            val seconds = if (animated) clock.longValue / 1000f else 0f
            drawPlagLava(0f, 0f, w, h, level, seconds)
            //the shine of the glass on the left side
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.White.copy(alpha = 0.30f),
                    0.22f to Color.White.copy(alpha = 0.04f),
                    0.5f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.25f)
                ),
                size = Size(w, h)
            )
        }
        drawPath(tube, Color.White.copy(alpha = 0.78f), style = Stroke(1.6.dp.toPx()))
        //marks every 25% on the right side
        val markX = w - 7.dp.toPx()
        for (k in 1..3) {
            val y = h * k / 4f
            drawLine(Color.White.copy(alpha = 0.45f), Offset(markX, y), Offset(w - 3.dp.toPx(), y), 1.dp.toPx())
        }
    }
}

/**
 * The Plag logo as a tank: the P is empty glass and the black and white lava fills it from the bottom up to [level].
 * The modifier must give the shape of the logo ([PLAG_LOGO_ASPECT]).
 */
@Composable
fun PlagLavaLogo(
    level: Float,
    clock: MutableLongState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val mask: ImageBitmap = remember {
        BitmapFactory.decodeResource(context.resources, R.drawable.plag_logo_mask).asImageBitmap()
    }
    Box(modifier.aspectRatio(PLAG_LOGO_ASPECT)) {
        //the glow around the logo (a bit bigger than the logo)
        Canvas(Modifier.fillMaxSize()) {
            val grow = 0.07f
            val dstSize = IntSize((size.width * (1f + grow)).roundToInt(), (size.height * (1f + grow)).roundToInt())
            val dstOffset = IntOffset(-((dstSize.width - size.width) / 2f).roundToInt(), -((dstSize.height - size.height) / 2f).roundToInt())
            drawImage(mask, dstOffset = dstOffset, dstSize = dstSize, colorFilter = ColorFilter.tint(Color(0xFFCFE4FF).copy(alpha = 0.16f)))
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            val dst = IntSize(size.width.roundToInt(), size.height.roundToInt())
            //the empty glass
            drawImage(mask, dstSize = dst, colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.13f)))
            //the lava (a rectangle) and then the mask keeps only what is inside the P
            drawPlagLava(0f, 0f, size.width, size.height, level, clock.longValue / 1000f)
            drawImage(mask, dstSize = dst, blendMode = BlendMode.DstIn)
        }
    }
}
