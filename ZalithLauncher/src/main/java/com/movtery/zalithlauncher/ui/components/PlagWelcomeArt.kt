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
