/*
 * Tokito Launcher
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

package com.movtery.zalithlauncher.tokito

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.game.launch.DeviceProfile
import com.movtery.zalithlauncher.game.launch.MCOptions
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlin.math.roundToInt

private const val TAG = "TokitoPerf"

/**
 * Plag Launcher: the logic of the Performance category (the options of the "Starling" style list).
 *
 * Everything that is here has a real effect, and it is applied in one of two moments:
 * - **while the game runs:** the critical-heat safety brake, background power behavior, requested display refresh
 *   rate and touch dispatch (see `VMActivity` and `FpsGovernor`);
 * - **when the game starts:** vertical sync and the Super Performance Mode (they are written in the options of the
 *   game and in the environment of the process, see `GameHandler` and `Launcher`).
 *
 * The three "modes" of the Experimental list work on top of the others:
 * - **Battery:** 60 FPS, vertical sync on, screen at 60 Hz.
 * - **Max FPS:** no ceiling, vertical sync off, the highest refresh rate that the phone may ask for.
 * - **Super Performance:** the video options of the game that cost the most go to the lightest value.
 */
object TokitoPerf {
    /** Highest refresh rate of the list on a phone that is not old (the Display refresh rate setting) */
    const val MAX_HZ_NEW_PHONE = 165

    /** A phone from 2020 or before (see [DeviceProfile.isOldPhone]) goes up to 120 Hz */
    const val MAX_HZ_OLD_PHONE = 120

    /** FPS of the Battery mode */
    const val BATTERY_FPS = 60

    // ------------------------------------------------------------------------------ Lighter launcher

    /** The Twitch or YouTube account of the player says that the live is on (read by the Live accounts screen) */
    var detectedLive by mutableStateOf(false)

    /** Android thermal status (API 29+). Information only: it does not stop or reduce any animation. */
    var thermalStatus by mutableIntStateOf(0)
        private set

    /** Detected from GL_RENDERER, not guessed from the phone model or chipset. */
    var maliGpuDetected by mutableStateOf(false)
        private set

    @Volatile
    private var gpuDetectionStarted = false

    /** Query the actual OpenGL renderer on a tiny background EGL context (never on the UI thread). */
    @Synchronized
    fun detectGpu(context: Context) {
        if (gpuDetectionStarted) return
        gpuDetectionStarted = true
        Thread({
            val renderer = runCatching { queryGlRenderer() }.getOrNull().orEmpty()
            val isMali = renderer.contains("mali", ignoreCase = true)
            Handler(Looper.getMainLooper()).post { maliGpuDetected = isMali }
        }, "Plag-GPU-Detect").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    private fun queryGlRenderer(): String {
        val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "No EGL display" }
        val versions = IntArray(2)
        check(EGL14.eglInitialize(display, versions, 0, versions, 1)) { "EGL init failed" }
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        try {
            val configAttrs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, configAttrs, 0, configs, 0, 1, count, 0) && count[0] > 0) { "No EGL config" }
            val config = requireNotNull(configs[0])
            context = EGL14.eglCreateContext(
                display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
            )
            check(context != EGL14.EGL_NO_CONTEXT) { "EGL context failed" }
            surface = EGL14.eglCreatePbufferSurface(
                display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0
            )
            check(surface != EGL14.EGL_NO_SURFACE) { "EGL surface failed" }
            check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "EGL make-current failed" }
            return GLES20.glGetString(GLES20.GL_RENDERER).orEmpty()
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
        }
    }

    /** The phone was detected as old or weak (little memory, few cores, Android 10 or older). Never set by the heat. */
    var weakDevice by mutableStateOf(false)
        private set

    @Volatile
    private var weakChecked = false

    /**
     * Looks once (in the background) at what the phone is: low memory, few cores or an old Android decide that the
     * "Clean" menu is turned on by itself. The temperature does not count: a hot phone keeps every animation, and the
     * animations only rest when the app is minimized (the lifecycle does it).
     */
    @Synchronized
    fun detectWeakDevice(context: Context) {
        if (weakChecked) return
        weakChecked = true
        val app = context.applicationContext
        Thread({
            val weak = runCatching {
                val am = app.getSystemService(ActivityManager::class.java)
                val info = ActivityManager.MemoryInfo()
                am?.getMemoryInfo(info)
                val totalMb = info.totalMem / (1024L * 1024L)
                val cores = java.lang.Runtime.getRuntime().availableProcessors()
                (am?.isLowRamDevice == true) ||
                    (totalMb > 0L && totalMb < 3300L) ||
                    android.os.Build.VERSION.SDK_INT < 26 ||
                    cores <= 4 ||
                    (DeviceProfile.isOldPhone && totalMb < 4600L)
            }.getOrDefault(false)
            Handler(Looper.getMainLooper()).post { weakDevice = weak }
        }, "Plag-Weak-Detect").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    /**
     * The "Clean" menu: 0 = automatic (only on a weak or old phone), 1 = always, 2 = never.
     * It is a state read, so what depends on it changes by itself when the player picks another option.
     */
    fun cleanMenu(): Boolean {
        //Summer mode and a recording or live (lighten option) always give the clean menu, whatever the choice above is
        if (TokitoSummer.on() || TokitoCapture.lightActive()) return true
        return when (AllSettings.plagCleanMenuMode.state) {
            1 -> true
            2 -> false
            else -> weakDevice
        }
    }

    /** Blur glass, scrollbars and the like are skipped in the Clean menu. The heat of the phone does not change this. */
    fun lowGpuMode(): Boolean = cleanMenu()

    /** Kept for the readers of the thermal state (information only): the heat does not stop any animation. */
    fun updateThermalStatus(status: Int) {
        thermalStatus = status.coerceIn(0, 6)
    }

    /** Same as [cleanMenu] (the old name of the gate used by the effects). */
    fun thermalUiConstrained(): Boolean = cleanMenu()

    /**
     * A short lag was seen a moment ago ([PlagFluid]): the animations that move on their own (the flowing colors of the
     * borders, the hue of the theme) are held still for under a second, and then they go on from where they stopped.
     * Nothing else changes (the moving background, the blur and the flames stay as they are). It is a state read,
     * so the animations that read it inside their draw scopes change by themselves.
     */
    fun lightUi(): Boolean = launching || introPlaying || resting || PlagFluid.level >= 1 || lowGpuMode()

    /**
     * true (in the game process) while the game is simply being played: the game menu is closed and the control editor is
     * not open. Nothing of the launcher animates over the game then: the shared animation clock and the slow color shift of
     * the theme sleep, so the main thread of the game screen has nothing to do between two touches.
     */
    @Volatile
    var gameplayUi: Boolean = false

    /**
     * r0.2.5: uptime (ms) of the last touch on the launcher, set by MainActivity. Heavy work that happens by itself every few
     * seconds (the new color scheme of "animate the whole theme") waits until nothing is being touched or scrolled.
     */
    @Volatile
    var lastTouchUptime: Long = 0L

    fun touchedRecently(withinMs: Long = 900L): Boolean =
        android.os.SystemClock.uptimeMillis() - lastTouchUptime < withinMs

    /**
     * true while the game is being opened: the launch screen covers the launcher, so what moves under it
     * (the flowing colors, the hero, the background video) is held still and the phone's effort goes to the game
     */
    var launching by mutableStateOf(false)

    /**
     * true while the Rest mode is on (black screen, lowest brightness): what moves on its own is held still and the
     * background video is paused. The settings of the animations and videos are not touched.
     */
    var resting by mutableStateOf(false)

    /** true while the opening video plays over the launcher (the launcher under it holds its moving colors still) */
    var introPlaying by mutableStateOf(false)

    /**
     * Pause decorative background video only while Minecraft is launching and the launcher is covered.
     * Mali/thermal and transient UI-load modes may reduce expensive glass/decoration effects, but must
     * never freeze the user's animated wallpaper or Mini Wallpapers. The activity lifecycle already
     * pauses playback when the app leaves the foreground.
     */
    fun pauseVideo(): Boolean = (launching && !introPlaying) || resting

    private const val SUPER_BACKUP = "tokito_super_backup.txt"
    private const val UNCAP_BACKUP = "tokito_uncap_backup.txt"
    private const val ABSENT = "~absent~"

    /** Kept for reading old preferences and source compatibility; the manual limiter is not exposed or applied. */
    val ceilingChoices: List<Int> = listOf(0, 30, 45, 60, 90, 120, 144, 165, 240, 260)

    /** The highest refresh rate that the list offers on this phone */
    fun maxSelectableHz(): Int = if (DeviceProfile.isOldPhone) MAX_HZ_OLD_PHONE else MAX_HZ_NEW_PHONE

    /** The refresh rates of the list: 0 (the launcher chooses) and the usual rates up to [maxSelectableHz] */
    fun hzChoices(): List<Int> {
        val max = maxSelectableHz()
        return listOf(0, 60, 90, 120, 144, 165).filter { it == 0 || it <= max }
    }

    /** The refresh rates that the screen really has (the others of the list are only a request) */
    fun supportedRates(context: Context): Set<Int> {
        val display = context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: return emptySet()
        return runCatching {
            display.supportedModes.map { it.refreshRate.roundToInt() }.toSet()
        }.getOrDefault(emptySet())
    }

    fun maxFpsOn(): Boolean = AllSettings.perfMaxFpsMode.getValue()

    fun setMaxFpsMode(on: Boolean) {
        AllSettings.perfMaxFpsMode.save(on)
        if (on) {
            AllSettings.perfSpeedCap.save(false)
        }
    }

    fun setSpeedCap(on: Boolean) {
        AllSettings.perfSpeedCap.save(on)
        if (on) {
            AllSettings.perfMaxFpsMode.save(false)
        }
    }

    /**
     * Plag Launcher: the manual FPS ceiling was removed because it could interfere with the device's
     * own frame pacing. Keep the stored setting for backward compatibility, but never apply it.
     * The critical-temperature safety brake remains a separate, explicit protection.
     */
    fun effectiveCeiling(): Int = 0

    /** Vertical sync that is really used */
    fun effectiveVsync(): Boolean = AllSettings.perfVsync.getValue() && !maxFpsOn() && !AllSettings.perfSpeedCap.getValue()

    /** Android chooses its highest supported display mode; no fixed 120 Hz/FPS ceiling. */
    fun effectiveHz(): Int = 0

    /** Touch dispatch without grouping the events with the frames of the screen */
    //the option is gone from the settings: the touch without delay stays on for ever
    fun zeroLatencyTouch(): Boolean = true

    /** The environment of the game process */
    fun applyEnv(envMap: MutableMap<String, String>) {
        //without this variable the swap interval of the Zink path stays at 0 (see egl_bridge.c)
        if (effectiveVsync()) envMap["POJAV_VSYNC_IN_ZINK"] = "1"
        //the native side logs the frame stalls only when the switch "Registrar travadas no log do jogo" is on:
        //with it off the render loop does not even read the clock for this
        if (AllSettings.perfStallLog.getValue()) envMap["PLAG_STALL_LOG"] = "1"
    }

    /**
     * Performance tuning must not rewrite Minecraft's own video/gameplay options.
     * Chunk distance, simulation distance, particles, clouds, graphics and VSync remain
     * exactly as the player configured them. Runtime optimizations belong in the
     * launcher/game bridge and input/render scheduling code, not options.txt.
     *
     * Kept as a no-op for existing GameHandler call sites and backward compatibility.
     */
    fun applyGameOptions(version: Version) {
        // Apply the explicit VSync preference at game start. SpeedCap/Max FPS takes precedence and disables it.
        MCOptions.set("enableVsync", effectiveVsync().toString())
        TokitoUncap.applyToOptions(version)
    }

}
