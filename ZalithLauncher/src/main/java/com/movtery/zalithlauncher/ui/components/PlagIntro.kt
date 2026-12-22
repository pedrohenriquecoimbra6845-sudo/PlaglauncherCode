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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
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

    /**
     * Safety timeout for a broken or stalled intro player. The bundled Plag intro is longer than the
     * original 4.5-second placeholder, so the timeout must leave enough room for the complete video.
     * Normal playback leaves the intro through STATE_ENDED; this limit is only a failure fallback.
     */
    const val HARD_LIMIT_MS = 25000L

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

    fun videoUri(context: Context): Uri {
        val app = context.applicationContext
        val res = if (useLiteVideo(app)) R.raw.plag_intro_lite else R.raw.plag_intro
        return Uri.parse("android.resource://${app.packageName}/$res")
    }

    @Volatile
    private var preloadedPlayer: ExoPlayer? = null

    /** Prepare the bundled video while startup checks run; no network or download is involved. */
    fun preload(context: Context) {
        if (!AllSettings.plagIntroVideo.getValue() || handledInProcess) return
        synchronized(this) {
            if (preloadedPlayer != null) return
            runCatching {
                val appContext = context.applicationContext
                val uri = videoUri(appContext)
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build()
                // The bundled intro is local. A short startup buffer makes the first frame appear sooner
                // while keeping enough headroom to avoid stalls during normal playback.
                val loadControl = DefaultLoadControl.Builder()
                    .setBufferDurationsMs(500, 5_000, 250, 500)
                    .build()
                preloadedPlayer = ExoPlayer.Builder(
                    appContext,
                    DefaultRenderersFactory(appContext).setEnableDecoderFallback(true)
                ).setLoadControl(loadControl).build().apply {
                    setAudioAttributes(audioAttributes, false)
                    setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
                    trackSelectionParameters = trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !AllSettings.plagIntroSound.getValue())
                        .build()
                    repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
                    setMediaItem(MediaItem.fromUri(uri))
                    prepare()
                }
            }
        }
    }

    fun takePreloadedPlayer(): ExoPlayer? = synchronized(this) {
        preloadedPlayer.also { preloadedPlayer = null }
    }

    fun releasePreloadedPlayer() {
        synchronized(this) {
            preloadedPlayer?.release()
            preloadedPlayer = null
        }
    }
}

/**
 * Plag Launcher: the bundled opening video ("Plag Launcher Studios", with sound), the loading screen of the
 * launcher. It plays over everything the first time the launcher opens in a process, before the entry screen
 * ([TokitoEntryOverlay] waits for it), and a tap on the screen (or the back button) skips it.
 *
 * It is left out only when the player turned the video off. A weak, old or hot phone plays a light copy of it (see
 * [PlagIntro.useLiteVideo]) and a video that stalls or cannot play lets the launcher go on after 3 s. The launcher keeps
 * loading under the video, so it costs no extra waiting.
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
            PlagIntro.releasePreloadedPlayer()
            TokitoEntry.introFinished.value = true
        }
    }
}

@OptIn(UnstableApi::class)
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
    val preparedPlayer = remember { PlagIntro.takePreloadedPlayer() }
    val uri = remember { PlagIntro.videoUri(context) }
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
        //Plag OverFix: use TextureView for the intro so Android/Compose can reliably layer the
        //full-frame video, fade layer and touch layer together. SurfaceView has a separate
        //composition plane and can cover or mis-layer those UI elements on some devices.
        VideoPlayer(
            videoUri = uri,
            modifier = Modifier.fillMaxSize(),
            autoPlay = true,
            loop = false,
            muted = !sound,
            // Fit the complete video frame; never crop the intro edges.
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
            preparedPlayer = preparedPlayer,
            ignoreAdaptivePause = true,
            useSurfaceView = false,
            //a decoder that does not start, or that stops in the middle, must not keep a black screen: go on to the launcher
            stallTimeoutMs = 3_000L,
            onEnded = { leaving = true }
        )
        //a video on a surface cannot be faded with its parent, so a black layer over it does the fade out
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


private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
