/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.tokito.PlagWelcomeSound
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Put the picture in src/main/assets with this name; without it, the picture of the first entry is used */
private const val WELCOME_ASSET = "plag_welcome_bg.jpg"

private val RevealBlue = Color(0xFF7FD4FF)
private val RevealPink = Color(0xFFF2B8F0)
private const val TAU = (2.0 * PI).toFloat()

/** The moment when the title lands; the hit of the sound is at the same moment (it is the same as in the video: the light first, the title right after) */
const val PLAG_TITLE_LAND_MS = PlagWelcomeSound.HIT_MS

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

/**
 * The reveal, made like the video that the player sent: a burst of white and blue light with rays, huge thin rings of light that
 * turn fast and fade, a ring of glowing marks on the floor, and then little four-point stars that twinkle for as long as the screen
 * stays open. [ms] is the time since the screen appeared.
 */
fun DrawScope.drawPlagReveal(ms: Long) {
    val md = size.minDimension
    if (md <= 0f) return
    val cx = size.width / 2f
    val cy = size.height * 0.44f
    val t = ms / 1000f
    val center = Offset(cx, cy)

    //1) the flash of the start
    if (ms < 1000L) {
        val f = 1f - ms / 1000f
        val core = f * f
        val radius = md * (0.30f + 0.75f * (1f - f))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.95f * core), RevealBlue.copy(alpha = 0.50f * core), Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }

    //2) the rays of the burst
    if (ms < 1500L) {
        val f = 1f - ms / 1500f
        val grow = (ms / 260f).coerceIn(0f, 1f)
        for (i in 0 until 18) {
            val angle = i / 18f * TAU + t * 0.35f
            val length = md * (0.40f + 0.50f * ((i * 7) % 5) / 4f) * grow
            val end = Offset(cx + cos(angle) * length, cy + sin(angle) * length * 0.78f)
            val color = (if (i % 3 == 0) Color.White else RevealBlue).copy(alpha = 0.75f * f)
            drawLine(color, center, end, (if (i % 2 == 0) 2.4f else 1.2f).dp.toPx(), StrokeCap.Round)
        }
    }

    //3) the ring of glowing marks on the floor
    val appear = (ms / 500f).coerceIn(0f, 1f)
    val rx = md * 0.46f
    val ry = rx * 0.24f
    val floorY = size.height * 0.75f
    drawOval(RevealBlue.copy(alpha = 0.16f * appear), Offset(cx - rx, floorY - ry), Size(rx * 2f, ry * 2f))
    for (i in 0 until 30) {
        val angle = i / 30f * TAU + t * 0.30f
        val pulse = 0.60f + 0.40f * sin(t * 3f + i * 1.3f)
        val x = cx + cos(angle) * rx * 0.86f
        val y = floorY + sin(angle) * ry * 0.86f
        val half = Offset(-sin(angle) * md * 0.024f, cos(angle) * ry * 0.10f)
        val mark = Offset(x, y)
        //each mark is a small stroke with a little cross stroke, like the glowing runes of the video
        drawLine(RevealBlue.copy(alpha = appear * pulse * 0.40f), mark - half, mark + half, 7.dp.toPx(), StrokeCap.Round)
        drawLine(Color.White.copy(alpha = appear * pulse), mark - half, mark + half, 2.dp.toPx(), StrokeCap.Round)
        if (i % 2 == 0) {
            val side = Offset(cos(angle) * md * 0.010f, sin(angle) * ry * 0.05f)
            drawLine(Color.White.copy(alpha = appear * pulse * 0.8f), mark - side, mark + side, 1.5.dp.toPx(), StrokeCap.Round)
        }
    }

    //4) the beam and the huge rings that turn
    if (ms < 2200L) {
        val fade = ((2200L - ms) / 900f).coerceIn(0f, 1f) * (ms / 120f).coerceIn(0f, 1f)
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
        for (k in 0 until 3) {
            rotate(degrees = k * 60f + t * (150f + k * 55f), pivot = center) {
                val width = md * (1.30f - k * 0.16f)
                val height = width * 0.30f
                val topLeft = Offset(cx - width / 2f, cy - height / 2f)
                drawOval(RevealBlue.copy(alpha = 0.30f * fade), topLeft, Size(width, height), style = Stroke(10.dp.toPx()))
                drawOval(Color.White.copy(alpha = 0.90f * fade), topLeft, Size(width, height), style = Stroke(1.6.dp.toPx()))
            }
        }
    }

    //5) the little stars (four points) that float up and twinkle
    if (ms >= PLAG_TITLE_LAND_MS) {
        val since = (ms - PLAG_TITLE_LAND_MS) / 1000f
        val rest = 1f - (since / 0.8f).coerceIn(0f, 1f)
        val out = 1f - rest * rest
        for (i in 0 until 56) {
            val angle = i * 2.399963f
            val reach = md * (0.22f + (i * 37 % 60) / 100f)
            val drift = ((since * 0.035f + i * 0.07f) % 0.28f) * md
            val x = cx + cos(angle) * reach * out * 1.6f
            val y = cy - md * 0.06f + sin(angle) * reach * out * 0.8f - drift * out
            val twinkle = (0.50f + 0.50f * sin(t * (2.5f + i % 4) + i * 1.7f)).coerceIn(0f, 1f)
            val big = i % 7 == 0
            val length = ((if (big) 9 else 3) + i % 4 * 2).dp.toPx() * (0.55f + 0.45f * twinkle)
            val color = (if (i % 3 == 0) RevealPink else if (i % 5 == 0) Color.White else RevealBlue).copy(alpha = twinkle)
            drawLine(color, Offset(x - length, y), Offset(x + length, y), (if (big) 1.8f else 1.3f).dp.toPx(), StrokeCap.Round)
            drawLine(color, Offset(x, y - length * 1.25f), Offset(x, y + length * 1.25f), (if (big) 1.8f else 1.3f).dp.toPx(), StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = twinkle), (if (big) 2.2f else 1.4f).dp.toPx(), Offset(x, y))
        }
    }
}

/**
 * The title like in the video: every letter drops in with a big scale, a white outline and a pink glow, one after the other;
 * a soft pink halo pulses behind it; then the name of the player and the small text fade in under it.
 * @param name the name of the player (when there is an account), shown under the title
 */
@Composable
fun PlagRevealTitle(
    title: String,
    subtitle: String,
    clock: MutableLongState,
    modifier: Modifier = Modifier,
    name: String? = null,
    titleSize: TextUnit = 44.sp,
    subtitleSize: TextUnit = 18.sp
) {
    Column(
        modifier = modifier.drawBehind {
            val part = ((clock.longValue - PLAG_TITLE_LAND_MS) / 500f).coerceIn(0f, 1f)
            if (part > 0f) {
                val pulse = 0.80f + 0.20f * sin(clock.longValue / 1000f * 3f)
                drawOval(
                    brush = Brush.radialGradient(
                        listOf(RevealPink.copy(alpha = 0.34f * part * pulse), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * 0.30f),
                        radius = size.width * 0.62f
                    ),
                    topLeft = Offset(-size.width * 0.12f, -size.height * 0.25f),
                    size = Size(size.width * 1.24f, size.height * 1.15f)
                )
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.Center) {
            title.forEachIndexed { index, letter ->
                if (letter == ' ') {
                    Spacer(Modifier.width(titleSize.value.dp * 0.3f))
                } else {
                    RevealLetter(letter, index, clock, titleSize)
                }
            }
        }
        if (name != null) {
            Text(
                text = name,
                modifier = Modifier.fadeUp(clock, PLAG_TITLE_LAND_MS + 800L),
                style = TextStyle(
                    color = Color.White,
                    fontSize = subtitleSize * 1.25f,
                    fontWeight = FontWeight.Bold,
                    shadow = Shadow(RevealBlue.copy(alpha = 0.95f), Offset.Zero, 22f)
                ),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
        Text(
            text = subtitle,
            modifier = Modifier.fadeUp(clock, PLAG_TITLE_LAND_MS + 1000L),
            style = TextStyle(
                color = Color.White,
                fontSize = subtitleSize,
                fontWeight = FontWeight.SemiBold,
                shadow = Shadow(Color.Black, Offset(0f, 2f), 8f)
            ),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

/** Fades in and rises a little at [at] (milliseconds of the clock); only the layer reads the clock, nothing is composed again */
private fun Modifier.fadeUp(clock: MutableLongState, at: Long): Modifier = graphicsLayer {
    val part = ((clock.longValue - at) / 450f).coerceIn(0f, 1f)
    val ease = 1f - (1f - part) * (1f - part)
    alpha = ease
    translationY = (1f - ease) * 14.dp.toPx()
}

@Composable
private fun RevealLetter(letter: Char, index: Int, clock: MutableLongState, size: TextUnit) {
    Box(
        modifier = Modifier.graphicsLayer {
            val part = ((clock.longValue - PLAG_TITLE_LAND_MS - index * 60L) / 340f).coerceIn(0f, 1f)
            val ease = 1f - (1f - part) * (1f - part) * (1f - part)
            alpha = ease
            val scale = 2.0f - 1.0f * ease
            scaleX = scale
            scaleY = scale
            translationY = -(1f - ease) * 30.dp.toPx()
        }
    ) {
        //the white outline
        Text(
            text = letter.toString(),
            style = TextStyle(
                color = Color.White.copy(alpha = 0.9f),
                fontSize = size,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                drawStyle = Stroke(width = 9f, join = StrokeJoin.Round)
            ),
            maxLines = 1
        )
        //the pink letter with its glow
        Text(
            text = letter.toString(),
            style = TextStyle(
                color = RevealPink,
                fontSize = size,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                shadow = Shadow(RevealPink.copy(alpha = 0.9f), Offset.Zero, 30f)
            ),
            maxLines = 1
        )
    }
}
