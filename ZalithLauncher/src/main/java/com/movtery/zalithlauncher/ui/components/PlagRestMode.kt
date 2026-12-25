/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.tokito.PlagFluid
import com.movtery.zalithlauncher.tokito.TokitoPerf
import com.movtery.zalithlauncher.tokito.TokitoSummer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/**
 * Plag Launcher: the little cluster at the top, beside the navigation bar: the clock, the FPS of the menu and the button of
 * the Rest mode. [panel] and [shape] are the ones of the navigation bar, so it looks like part of it.
 */
@Composable
fun PlagStatusCluster(
    panel: Modifier,
    shape: Shape,
    modifier: Modifier = Modifier
) {
    val clock = rememberClockText()
    val fps = rememberMenuFps()
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .then(panel)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = clock,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = stringResource(R.string.rest_mode_fps, fps),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        //Summer mode (cooling): the sun, lit while the mode is on
        Icon(
            painter = painterResource(R.drawable.ic_plag_sun),
            contentDescription = stringResource(R.string.plag_summer_button),
            tint = if (TokitoSummer.on()) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            modifier = Modifier
                .size(30.dp)
                .clip(shape)
                .clickable { TokitoSummer.toggle() }
                .padding(4.dp)
        )
        Icon(
            painter = painterResource(R.drawable.ic_plag_moon),
            contentDescription = stringResource(R.string.rest_mode_button),
            modifier = Modifier
                .size(30.dp)
                .clip(shape)
                .clickable { TokitoPerf.resting = true }
                .padding(4.dp)
        )
    }
}

/** HH:mm, refreshed on the turn of each minute, only while the screen is shown. */
@Composable
private fun rememberClockText(): String {
    val owner = LocalLifecycleOwner.current
    var text by remember { mutableStateOf(nowText()) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                text = nowText()
                delay(60_000L - (System.currentTimeMillis() % 60_000L) + 50L)
            }
        }
    }
    return text
}

private fun nowText(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

/**
 * The frames per second that the menu is really presenting. It only listens to the frames that the window presents
 * (FrameMetrics), it never asks for one, so reading the number costs nothing and does not keep the screen awake.
 */
@Composable
private fun rememberMenuFps(): Int {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val frames = remember { AtomicInteger(0) }
    var fps by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        val window: Window? = context.findActivityOrNull()?.window
        if (window == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            onDispose { }
        } else {
            val listener = Window.OnFrameMetricsAvailableListener { _, _, _ -> frames.incrementAndGet() }
            val ok = runCatching {
                window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
            }.isSuccess
            onDispose {
                if (ok) runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
            }
        }
    }

    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            frames.set(0)
            var since = android.os.SystemClock.elapsedRealtime()
            while (true) {
                delay(500L)
                val now = android.os.SystemClock.elapsedRealtime()
                val dt = (now - since).coerceAtLeast(1L)
                fps = (frames.getAndSet(0) * 1000f / dt).roundToInt()
                since = now
            }
        }
    }
    return fps
}

/**
 * Rest mode: the screen goes black and as dark as the phone allows and the launcher stops drawing what it can, so the phone
 * cools down. Nothing is turned off for good: the settings of the animations and videos stay as they are and everything
 * comes back when the player leaves the mode (double tap on the screen, or Back).
 */
@Composable
fun PlagRestOverlay(modifier: Modifier = Modifier) {
    val resting = TokitoPerf.resting
    val context = LocalContext.current

    DisposableEffect(resting) {
        val activity = context.findActivityOrNull()
        if (resting && activity != null) {
            val window = activity.window
            runCatching {
                val lp = window.attributes
                lp.screenBrightness = 0.01f
                window.attributes = lp
                //let the system choose the lowest refresh rate that suits a black screen
                PlagFluid.clearWindowRate(window)
            }
            onDispose {
                runCatching {
                    val lp = window.attributes
                    lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    window.attributes = lp
                    PlagFluid.applyMaxHz(activity)
                }
            }
        } else {
            onDispose { }
        }
    }

    if (resting) {
        BackHandler { TokitoPerf.resting = false }
        var hint by remember { mutableStateOf(true) }
        LaunchedEffect(hint) {
            if (hint) {
                delay(4_000L)
                hint = false
            }
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .zIndex(100f)
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { TokitoPerf.resting = false },
                        onTap = { hint = true }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (hint) {
                Text(
                    text = stringResource(R.string.rest_mode_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.3f)
                )
            }
        }
    }
}

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}
