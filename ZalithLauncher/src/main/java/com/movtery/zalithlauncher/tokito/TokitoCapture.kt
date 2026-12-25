/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.tokito

import android.app.Activity
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.setting.AllSettings
import java.util.function.Consumer

/**
 * Plag Launcher: Recording and live.
 *
 * While the screen is being recorded (or a live is on) the recorder fights the game for the GPU and the CPU, so what we can do is
 * take work away from the launcher side and keep the clocks steady:
 * - the menu stops its blur, moving backgrounds, animated bars and snow ([TokitoPerf.cleanMenu]);
 * - the game asks Android for the steady clock (sustained performance mode), so the recorder is not hit by the clock jumping.
 *
 * It never limits the FPS of the game and never changes the FPS mode of the player.
 *
 * How it knows: Android 15 or newer tells the app when its window is being recorded (permission DETECT_SCREEN_RECORDING, which is
 * granted at install). An older Android has no such call, so the player can also turn it on by hand.
 */
object TokitoCapture {
    /** Android says that this window is visible in a screen recording (Android 15+) */
    var recording by mutableStateOf(false)
        private set

    /** The player says "I am recording / live now" (the only way on an older Android) */
    var manual by mutableStateOf(false)

    /** true on a phone whose Android can tell by itself that the screen is being recorded */
    val autoDetectSupported: Boolean get() = Build.VERSION.SDK_INT >= 35

    private var callback: Consumer<Int>? = null
    private var manager: WindowManager? = null

    /** A recording or a live is on (seen by Android, by a connected live account, or said by the player) */
    fun active(): Boolean = recording || manual || TokitoPerf.detectedLive

    /** The recording is on and the player left "Lighten during recording and live" turned on */
    fun lightActive(): Boolean = active() && AllSettings.plagCaptureLight.state

    /** Starts to listen to Android (does nothing before Android 15). Safe to call again. */
    fun start(activity: Activity) {
        if (Build.VERSION.SDK_INT < 35 || callback != null) return
        runCatching {
            val wm = activity.getSystemService(WindowManager::class.java) ?: return
            val listener = Consumer<Int> { state ->
                recording = state == WindowManager.SCREEN_RECORDING_STATE_VISIBLE
            }
            val initial = wm.addScreenRecordingCallback(activity.mainExecutor, listener)
            callback = listener
            manager = wm
            recording = initial == WindowManager.SCREEN_RECORDING_STATE_VISIBLE
        }
    }

    /** Stops listening (the activity is going away) */
    fun stop() {
        if (Build.VERSION.SDK_INT < 35) return
        val listener = callback ?: return
        runCatching { manager?.removeScreenRecordingCallback(listener) }
        callback = null
        manager = null
        recording = false
    }
}
