/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.movtery.zalithlauncher.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Put the picture in src/main/assets with this name; without it, the picture of the first entry is used */
private const val WELCOME_ASSET = "plag_welcome_bg.jpg"

private val RevealBlue = Color(0xFF7FD4FF)
private val RevealPink = Color(0xFFF2B8F0)
private const val TAU = (2.0 * PI).toFloat()

/** The picture behind the welcome and the downloads, darker at the top and at the bottom */
@Composable
fun PlagPhotoBackground(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val model: Any = remember {
        if (runCatching { context.assets.open(WELCOME_ASSET).close() }.isSuccess) {
            "file:///android_asset/$WELCOME_ASSET"
        } else {
            R.drawable.plag_first_entry
        }
    }
    Box(modifier) {
        AsyncImage(
            model = ImageRequest.Builder(context).data(model).build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.40f),
                        0.5f to Color.Black.copy(alpha = 0.22f),
                        1f to Color.Black.copy(alpha = 0.80f)
                    )
                )
        )
    }
}

/** Milliseconds since it appeared, about 60 times a second. Read it only while drawing. */
@Composable
fun rememberDrawClock(): MutableLongState {
    val time = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var start = 0L
        var last = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (start == 0L) start = nanos
                if (nanos - last >= 16_000_000L) {
                    last = nanos
                    time.longValue = (nanos - start) / 1_000_000L
                }
            }
        }
    }
    return time
}

/** The reveal: a ring of glowing marks on the floor, rings of light that turn at the start, then sparkles */
fun DrawScope.drawPlagReveal(ms: Long) {
    val md = size.minDimension
    if (md <= 0f) return
    val cx = size.width / 2f
    val cy = size.height * 0.52f
    val t = ms / 1000f

    val appear = (ms / 700f).coerceIn(0f, 1f)
    val rx = md * 0.46f
    val ry = rx * 0.24f
    val floorY = size.height * 0.75f
    drawOval(RevealBlue.copy(alpha = 0.18f * appear), Offset(cx - rx, floorY - ry), Size(rx * 2f, ry * 2f))
    for (i in 0 until 26) {
        val angle = i / 26f * TAU + t * 0.35f
        val pulse = 0.65f + 0.35f * sin(t * 3f + i)
        val x = cx + cos(angle) * rx * 0.86f
        val y = floorY + sin(angle) * ry * 0.86f
        val half = Offset(-sin(angle) * md * 0.022f, cos(angle) * ry * 0.09f)
        val center = Offset(x, y)
        drawLine(RevealBlue.copy(alpha = appear * pulse * 0.4f), center - half, center + half, 7.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = appear * pulse), center - half, center + half, 2.dp.toPx(), StrokeCap.Round)
    }

    if (ms < 1800L) {
        val fade = ((1800L - ms) / 600f).coerceIn(0f, 1f) * (ms / 250f).coerceIn(0f, 1f)
        val beam = md * 0.09f
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, RevealBlue.copy(alpha = 0.45f * fade), Color.White.copy(alpha = 0.7f * fade), RevealBlue.copy(alpha = 0.45f * fade), Color.Transparent),
                startX = cx - beam,
                endX = cx + beam
            ),
            topLeft = Offset(cx - beam, 0f),
            size = Size(beam * 2f, floorY)
        )
        val pivot = Offset(cx, cy)
        for (k in 0 until 3) {
            rotate(degrees = k * 60f + t * (130f + k * 45f), pivot = pivot) {
                val width = md * (1.05f - k * 0.14f)
                val height = width * 0.32f
                val topLeft = Offset(cx - width / 2f, cy - height / 2f)
                drawOval(RevealBlue.copy(alpha = 0.3f * fade), topLeft, Size(width, height), style = Stroke(9.dp.toPx()))
                drawOval(Color.White.copy(alpha = 0.85f * fade), topLeft, Size(width, height), style = Stroke(1.5.dp.toPx()))
            }
        }
    }

    if (ms >= 1100L) {
        val since = (ms - 1100L) / 1000f
        val rest = 1f - (since / 0.9f).coerceIn(0f, 1f)
        val out = 1f - rest * rest
        for (i in 0 until 40) {
            val angle = i * 2.399963f
            val reach = md * (0.25f + (i * 37 % 50) / 100f)
            val drift = ((since * 0.04f + i * 0.07f) % 0.25f) * md
            val x = cx + cos(angle) * reach * out * 1.5f
            val y = cy - md * 0.08f + sin(angle) * reach * out * 0.8f - drift * out
            val twinkle = (0.55f + 0.45f * sin(t * 4f + i * 1.7f)).coerceIn(0f, 1f)
            val length = (3 + i % 4 * 2).dp.toPx() * (0.6f + 0.4f * twinkle)
            val color = (if (i % 3 == 0) RevealPink else RevealBlue).copy(alpha = twinkle)
            drawLine(color, Offset(x - length, y), Offset(x + length, y), 1.4.dp.toPx(), StrokeCap.Round)
            drawLine(color, Offset(x, y - length), Offset(x, y + length), 1.4.dp.toPx(), StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = twinkle), 1.5.dp.toPx(), Offset(x, y))
        }
    }
}

/** The big title that lands on the screen with the sparkles, and the name under it */
@Composable
fun PlagRevealTitle(title: String, subtitle: String, clock: MutableLongState, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.graphicsLayer {
            val part = ((clock.longValue - 1100L) / 380f).coerceIn(0f, 1f)
            val ease = 1f - (1f - part) * (1f - part)
            alpha = part
            scaleX = 1.7f - 0.7f * ease
            scaleY = 1.7f - 0.7f * ease
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = RevealPink,
                fontSize = 44.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                shadow = Shadow(RevealPink.copy(alpha = 0.85f), Offset.Zero, 28f)
            ),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            text = subtitle,
            style = TextStyle(
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                shadow = Shadow(Color.Black, Offset(0f, 2f), 8f)
            ),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}
