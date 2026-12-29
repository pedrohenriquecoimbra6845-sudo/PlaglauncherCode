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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.tokito

import android.content.Context
import android.os.Build
import android.os.PerformanceHintManager
import androidx.annotation.RequiresApi
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.lwjgl.glfw.CallbackBridge
import java.io.File

private const val TAG = "TokitoAdpf"

/**
 * Plag Launcher: ADPF hints (Android Dynamic Performance Framework, Android 12 and newer).
 *
 * It tells the Android scheduler which threads draw the frames of the game and how long a frame should take, and
 * at short intervals an exponentially smoothed estimate of frame time. With that, the system can raise the CPU speed when the game is
 * below its target and does not have to guess. It is only a hint: the system may ignore it, and on Android 11 and
 * older (or a phone without the feature) nothing happens and the switch says so.
 */
class TokitoAdpf(private val context: Context) {
    private var session: Any? = null
    private var targetNanos = 0L
    private var smoothedFps = 0.0
    /** The open session also holds the main thread and the render thread of Android (AntiStutter level 3) */
    private var sessionMax = false

    /** true while a hint session is open */
    val active: Boolean get() = session != null

    /** Keeps the session while the game runs and sends smoothed frame-time hints without reacting to one noisy sample. */
    fun launchIn(scope: CoroutineScope, displayHz: () -> Int): Job = scope.launch {
        try {
            while (isActive) {
                //the FPS Estável needs a report every quarter of a second to notice a drop at once
                //also a report every quarter of a second while a finger is on the screen: moving the camera is when the FPS falls
                delay(if (FpsStabilizer.engaged() || TokitoPerf.touchedRecently(CAMERA_TOUCH_MS)) FAST_INTERVAL_MS else SAMPLE_INTERVAL_MS)
                // During AntiStutter's A/B benchmark, keep the FPS stabilizer from boosting every round;
                // otherwise the baseline is already boosted and the comparison is invalid.
                val stable = FpsStabilizer.engaged() && AntiStutter.phase != AntiStutter.Phase.RECORDING
                val wantMax = AntiStutter.level() >= AntiStutter.LEVEL_MAX
                if (!(AllSettings.perfAdpf.getValue() || wantMax || stable) || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    close()
                    continue
                }
                //AntiStutter level 3 adds the main thread and the render thread of Android to the session: a new session
                if (session != null && wantMax != sessionMax) dropSession()
                val measuredFps = if (stable) FpsStabilizer.fastFps() else CallbackBridge.getCurrentFps().toDouble()
                if (measuredFps <= 0.0) continue
                // FPS counters are commonly updated in windows; smooth them to avoid scheduler hints oscillating
                // sharply from one short sample to the next. This is a pacing hint, not an FPS limiter.
                // (the FPS Estável already measures the last half second, so it is used as it is)
                smoothedFps = if (stable || smoothedFps <= 0.0) measuredFps
                    else smoothedFps + (measuredFps - smoothedFps) * FPS_SMOOTHING

                val ceiling = TokitoPerf.effectiveCeiling()
                val hz = displayHz().takeIf { it > 0 } ?: 60

                // Match ADPF's CPU scheduling deadline to the display's actual refresh rate.
                // A 240 FPS target on a 60/90/120 Hz panel can ask the scheduler for needless
                // CPU headroom and increase heat without improving presented frames.
                // This remains a scheduling hint only: it never caps Minecraft's FPS.
                val targetFps = when {
                    //FPS Estável: the goal is the floor of the band; under it the actual time is longer than the goal and
                    //Android raises the CPU speed (above it nothing is asked, so the phone does not heat for nothing)
                    stable -> FpsStabilizer.floor.coerceIn(30, 480)
                    ceiling > 0 -> minOf(ceiling, hz)
                    else -> hz
                }.coerceIn(30, 480)

                runCatching { reportApi31(smoothedFps, targetFps) }
                    .onFailure {
                        Logger.warning(TAG, "ADPF hint failed, it is turned off for this run", it)
                        close()
                        return@launch
                    }
            }
        } finally {
            close()
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun reportApi31(fps: Double, targetFps: Int) {
        val target = 1_000_000_000L / targetFps
        var hint = session as? PerformanceHintManager.Session
        if (hint == null) {
            val manager = context.getSystemService(PerformanceHintManager::class.java) ?: return
            val wantMax = AntiStutter.level() >= AntiStutter.LEVEL_MAX
            val threads = gameThreads(wantMax)
            if (threads.isEmpty()) return
            hint = manager.createHintSession(threads, target) ?: return
            session = hint
            sessionMax = wantMax
            targetNanos = target
            Logger.info(TAG, "ADPF session opened with ${threads.size} thread(s), target ${targetFps} FPS")
        } else if (target != targetNanos) {
            hint.updateTargetWorkDuration(target)
            targetNanos = target
        }
        //never under the goal (Android could lower the CPU speed), and late while the camera moves: see adpfReportedNanos.
        //It is a hint: it never limits or paces the frames.
        hint.reportActualWorkDuration(adpfReportedNanos(fps, target, TokitoPerf.touchedRecently(CAMERA_TOUCH_MS)))
    }

    /** The threads of the game that draw: the render thread (and the server thread of the single player world) */
    private fun gameThreads(withUiThreads: Boolean): IntArray {
        val result = mutableListOf<Int>()
        runCatching {
            File("/proc/self/task").listFiles()?.forEach { dir ->
                val tid = dir.name.toIntOrNull() ?: return@forEach
                val name = runCatching { File(dir, "comm").readText().trim() }.getOrDefault("")
                //"Client thread" is the render thread of the old versions of the game (1.8.9)
                // ADPF should follow the thread that presents Minecraft frames.
                // Including server/Android UI threads can boost unrelated work and
                // create extra CPU contention during chunk generation and combat.
                if (name == "Render thread" || name == "Client thread") {
                    result.add(tid)
                }
            }
        }
        return result.toIntArray()
    }

    /** Closes the session only; the smoothed FPS stays, the next sample opens a new one */
    private fun dropSession() {
        val hint = session
        session = null
        targetNanos = 0L
        if (hint != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { closeApi31(hint) }
        }
    }

    fun close() {
        val hint = session
        session = null
        targetNanos = 0L
        smoothedFps = 0.0
        if (hint != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { closeApi31(hint) }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun closeApi31(hint: Any) {
        (hint as? PerformanceHintManager.Session)?.close()
    }

    companion object {
        // CallbackBridge's FPS counter is refreshed in one-second windows; sample at that
        // cadence instead of repeatedly reporting the same stale value four times.
        private const val SAMPLE_INTERVAL_MS = 1000L
        private const val FAST_INTERVAL_MS = 250L
        /** A touch this recent (ms) counts as "the camera is moving" */
        private const val CAMERA_TOUCH_MS = 500L
        private const val FPS_SMOOTHING = 0.25
        /** Android 12 or newer is needed */
        fun supported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }
}
