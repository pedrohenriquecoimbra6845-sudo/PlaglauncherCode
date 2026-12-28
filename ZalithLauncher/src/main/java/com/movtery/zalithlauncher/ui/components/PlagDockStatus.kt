/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Window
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.movtery.zalithlauncher.R
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

private val DockShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 6f)

/** The clock of the bottom of the screen (HH:mm), with no panel around it */
@Composable
fun PlagDockClock(modifier: Modifier = Modifier) {
    val owner = LocalLifecycleOwner.current
    var text by remember { mutableStateOf("") }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                delay(60_000L - (System.currentTimeMillis() % 60_000L) + 50L)
            }
        }
    }
    Text(
        modifier = modifier,
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(shadow = DockShadow),
        fontWeight = FontWeight.Bold,
        maxLines = 1
    )
}

/** The frames per second that the menu is presenting; it only listens, it never asks for a frame */
@Composable
fun PlagDockFps(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val frames = remember { AtomicInteger(0) }
    var fps by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        var current: Context = context
        while (current is ContextWrapper && current !is Activity) current = current.baseContext
        val window: Window? = (current as? Activity)?.window
        if (window == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            onDispose { }
        } else {
            val listener = Window.OnFrameMetricsAvailableListener { _, _, _ -> frames.incrementAndGet() }
            val added = runCatching {
                window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
            }.isSuccess
            onDispose {
                if (added) runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
            }
        }
    }

    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            frames.set(0)
            var since = SystemClock.elapsedRealtime()
            while (true) {
                delay(500L)
                val now = SystemClock.elapsedRealtime()
                fps = (frames.getAndSet(0) * 1000f / (now - since).coerceAtLeast(1L)).roundToInt()
                since = now
            }
        }
    }

    Text(
        modifier = modifier,
        text = stringResource(R.string.rest_mode_fps, fps),
        style = MaterialTheme.typography.labelLarge.copy(shadow = DockShadow),
        maxLines = 1
    )
}
