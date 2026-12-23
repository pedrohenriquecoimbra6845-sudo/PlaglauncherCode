/*
 * Plag Launcher
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.components

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.TokitoPerf
import kotlinx.coroutines.delay

/** State of the opening video */
object PlagIntro {
    /**
     * true once the video was handled (played, or left out) during this app process, so it is not repeated when the
     * activity is created again (a turn of the screen, for example)
     */
    @Volatile
    var handledInProcess = false

    /**
     * A tap (or the back button) skips the video only after this time. The video lasts 4.5 s, so a touch while the
     * launcher opens never cuts it; the skip is only there for a video that is stuck (a phone that cannot play it).
     */
    const val SKIP_AFTER_MS = 9000L

    /**
     * true when the video really plays during this app process. The entry screen ([TokitoEntryOverlay]) uses it to go
     * straight to the launcher after the video when there is an account: the video is the loading screen, and the
     * launcher comes right after it, with no second splash (logo, name and welcome) in between.
     */
    @Volatile
    var played = false

    /** Safety timeout for a broken or stalled intro player */
    const val HARD_LIMIT_MS = 25000L

    /** Longest time without a moving picture before the video is given up */
    const val NO_PICTURE_MS = 4000L

    /**
     * A phone that is old, short of memory, in battery saver or already hot plays the light copy of the video (960x540, Main
     * profile, 0.1 MB, the same 4.5 s with the same sound): the full one is 1080p High profile and the decoder of such a phone
     * can stutter or fall behind, and the heat of one more decoder at 1080p does not help a phone that is already hot.
     */
    fun useLiteVideo(context: Context): Boolean = runCatching {
        val app = context.applicationContext
        val activityManager = app.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }
        val power = app.getSystemService(PowerManager::class.java)
        val lowRam = activityManager?.isLowRamDevice == true
        val smallRam = memory.totalMem in 1L until 3_300L * 1024L * 1024L
        val old = Build.VERSION.SDK_INT < Build.VERSION_CODES.O
        val saver = power?.isPowerSaveMode == true
        val hot = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            (power?.currentThermalStatus ?: 0) >= PowerManager.THERMAL_STATUS_MODERATE
        lowRam || smallRam || old || saver || hot
    }.getOrDefault(false)

    fun videoUri(context: Context, lite: Boolean = useLiteVideo(context)): Uri {
        val app = context.applicationContext
        val res = if (lite) R.raw.plag_intro_lite else R.raw.plag_intro
        return Uri.parse("android.resource://${app.packageName}/$res")
    }

    /**
     * Kept for the activities that call it. No decoder is prepared before the video is on the screen: a decoder that
     * starts without a surface and moves to the real one later can give sound without picture on some chips.
     */
    @Suppress("UNUSED_PARAMETER")
    fun preload(context: Context) = Unit
}

/**
 * Plag Launcher: the bundled opening video ("Plag Launcher Studios", with sound), the loading screen of the
 * launcher. It plays over everything the first time the launcher opens in a process, before the entry screen
 * ([TokitoEntryOverlay] waits for it), and a tap on the screen (or the back button) skips it.
 *
 * It is left out only when the player turned the video off. A weak, old or hot phone plays a light copy of it (see
 * [PlagIntro.useLiteVideo]). A video that gives no picture is tried once more with the light copy, then the launcher
 * goes on. The launcher keeps loading under the video, so it costs no extra waiting.
 */
@Composable
fun PlagIntroOverlay() {
    var visible by remember {
        //the video has its own switch: turning off the page animations (what a weak phone does) must not take the video away
        val show = !PlagIntro.handledInProcess &&
            AllSettings.plagIntroVideo.getValue()
        //the video counts as handled only when it ends (see onDone below): if the activity is created again while it
        //plays (the phone turns, a setting recreates the screen), the new screen plays it again from the start
        //instead of dropping it halfway
        if (!show) PlagIntro.handledInProcess = true
        if (show) PlagIntro.played = true
        mutableStateOf(show)
    }

    //the launcher under the video holds its moving colors still while the video plays
    LaunchedEffect(visible) { TokitoPerf.introPlaying = visible }

    if (visible) {
        PlagIntroStage(onDone = {
            PlagIntro.handledInProcess = true
            visible = false
        })
    } else {
        LaunchedEffect(Unit) {
            TokitoEntry.introFinished.value = true
        }
    }
}

@Composable
private fun PlagIntroStage(onDone: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val window = remember(context) { context.findActivity()?.window }

    // Request the device's highest supported display refresh rate only while the intro is visible.
    // This does not change the video's playback speed or invent frames; it lets Android present
    // the 30 FPS source on the fastest available display mode without lowering the launcher rate.
    DisposableEffect(window, view) {
        val previousRate = window?.attributes?.preferredRefreshRate ?: 0f
        //a phone that plays the light copy (old, hot, short of memory) does not need the fastest mode for a 30 FPS video
        val maxRate = if (PlagIntro.useLiteVideo(context)) 0f
        else view.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
        if (window != null && maxRate > 0f) {
            window.attributes = window.attributes.apply { preferredRefreshRate = maxRate }
        }
        onDispose {
            if (window != null) {
                window.attributes = window.attributes.apply { preferredRefreshRate = previousRate }
            }
        }
    }
    var lite by remember { mutableStateOf(PlagIntro.useLiteVideo(context)) }
    val sound = AllSettings.plagIntroSound.state
    val fade = remember { Animatable(1f) }
    var leaving by remember { mutableStateOf(false) }
    var canSkip by remember { mutableStateOf(false) }

    //a video that cannot play (or that never ends) must not hold the launcher
    LaunchedEffect(Unit) {
        delay(PlagIntro.SKIP_AFTER_MS)
        canSkip = true
        delay(PlagIntro.HARD_LIMIT_MS - PlagIntro.SKIP_AFTER_MS)
        leaving = true
    }

    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        //the entry screen starts while the video fades out, so there is no empty moment between them
        TokitoEntry.introFinished.value = true
        fade.animateTo(0f, tween(durationMillis = 260))
        onDone()
    }

    //the back button is taken by the video (it does nothing) until the video may be skipped
    BackHandler(enabled = !leaving) {
        if (canSkip) leaving = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        //a new copy of the video gets a new player and a new view (the old ones are released)
        key(lite) {
            PlagIntroVideo(
                lite = lite,
                sound = sound,
                onFinished = { leaving = true },
                onNoPicture = { if (lite) leaving = true else lite = true }
            )
        }
        //a video cannot be faded with its parent, so a black layer over it does the fade out
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - fade.value }
                .background(Color.Black)
        )
        //on top of the video, so the tap never goes to the player
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { if (canSkip) leaving = true }
        )
    }
}

/**
 * The video itself. It is prepared after the surface of the screen exists, and it starts to play when the first frame
 * is drawn. TextureView, so the fade and touch layers stay above it on every phone.
 */
@OptIn(UnstableApi::class)
@Composable
private fun PlagIntroVideo(
    lite: Boolean,
    sound: Boolean,
    onFinished: () -> Unit,
    onNoPicture: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val finished by rememberUpdatedState(onFinished)
    val noPicture by rememberUpdatedState(onNoPicture)
    var pictureShown by remember { mutableStateOf(false) }

    val player = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(500, 5_000, 250, 500)
            .build()
        ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setLoadControl(loadControl)
            .build().apply {
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build()
                setAudioAttributes(audioAttributes, false)
                setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !sound)
                    .build()
                repeatMode = Player.REPEAT_MODE_OFF
                playWhenReady = false
            }
    }

    val playerView = remember {
        (LayoutInflater.from(context).inflate(R.layout.player_texture_view, null) as PlayerView).apply {
            this.player = player
            // Fit the complete video frame; never crop the intro edges.
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    }

    DisposableEffect(player, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                pictureShown = true
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) player.play()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) finished()
            }

            override fun onPlayerError(error: PlaybackException) {
                noPicture()
            }
        }
        player.addListener(listener)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (pictureShown) player.play()
                Lifecycle.Event.ON_STOP -> player.pause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        //wait (at most 1 s) for the surface of the screen before the decoder starts
        var waited = 0L
        while (player.surfaceSize.width <= 0 && waited < 1_000L) {
            delay(32L)
            waited += 32L
        }
        player.setMediaItem(MediaItem.fromUri(PlagIntro.videoUri(context, lite)))
        player.prepare()

        var still = 0L
        var lastPosition = -1L
        while (player.playbackState != Player.STATE_ENDED) {
            delay(500L)
            //nothing is counted while the launcher is not on the screen
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) continue
            val position = player.currentPosition
            still = if (pictureShown && position != lastPosition) 0L else still + 500L
            lastPosition = position
            if (still >= PlagIntro.NO_PICTURE_MS) {
                noPicture()
                break
            }
        }
    }

    AndroidView(
        factory = { playerView },
        modifier = Modifier.fillMaxSize()
    )
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
