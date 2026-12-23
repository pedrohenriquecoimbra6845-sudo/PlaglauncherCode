/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors (Zalith Launcher 2)
 * Modifications Copyright (C) 2026 Plag Launcher contributors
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

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.bridge.ZLBridge
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.lwjgl.glfw.CallbackBridge
import java.util.Locale
import kotlin.math.abs

private const val TAG = "AntiStutter"

/**
 * Plag Launcher: AntiStutter of the camera. There is NO frame limit in any level; nothing here waits, sleeps or caps the FPS.
 *
 * What makes the camera stutter on a phone is almost never the average FPS: it is a few frames that take much longer than the
 * others (a hitch). The levels work on the things that cause those hitches:
 *
 * - 0 off: the game as it is.
 * - 1 smooth camera: the camera receives the exact position of the finger (the original code rounds it to a whole pixel on
 *   every poll, so a slow move "ticks"), and the main thread of the app, which carries the touch events, gets Android's display
 *   priority so a touch is not delayed behind other work.
 * - 2 loaders behind: level 1, and the threads that load things (chunk builders, world workers, particles and file loaders)
 *   run a little behind the render thread, so a chunk or a burst of particles that loads cannot take the CPU away from the
 *   frame that is being drawn. They are never sent to the background group of Android (they would go to the slow cores and the
 *   world would load very late).
 * - 3 maximum: level 2 with the loaders further behind, the fewer background workers of the game (JVM option, next start),
 *   and the ADPF hint session also holds the main thread and the Android render thread.
 *
 * The button "Registrar travadas" of the in-game Performance menu measures the real hitches of this phone with each level
 * while the player moves the camera, and keeps the level that measured best.
 */
object AntiStutter {
    const val LEVEL_OFF = 0
    const val LEVEL_CAMERA = 1
    const val LEVEL_LOADERS = 2
    const val LEVEL_MAX = 3

    /** Seconds of camera movement that each test counts, and the longest a test may last when the player stops moving */
    private const val ROUND_MOVING_MS = 12_000L
    private const val ROUND_WALL_MS = 75_000L
    private const val ROUND_MIN_MOVING_MS = 4_000L
    private const val SETTLE_MS = 1_500L
    private const val SAMPLE_MS = 250L
    private const val MIN_TOTAL_MS = 6_000L

    /** Two passes in opposite order, so a world that gets heavier (or lighter) with time does not favor one level */
    private val ORDER = intArrayOf(0, 1, 2, 3, 3, 2, 1, 0)

    /** Below this (ms lost to hitches in each second of play) the game did not really stutter */
    private const val CALM_LOST_PER_SECOND = 4.0

    /** A level must beat level 0 by this much (10%) to count as an improvement */
    private const val MIN_GAIN = 0.10

    enum class Phase { IDLE, RECORDING, DONE }
    enum class Outcome { NONE, IMPROVED, NO_STUTTER, LITTLE_DIFFERENCE, NOT_ENOUGH_MOVEMENT, ERROR }

    /** true only in the game process, with the game running: the recording needs the frames of the game */
    var available by mutableStateOf(false)
        private set
    var phase by mutableStateOf(Phase.IDLE)
        private set
    var round by mutableIntStateOf(0)
        private set
    var rounds by mutableIntStateOf(ORDER.size)
        private set
    var roundLevel by mutableIntStateOf(0)
        private set
    var movedSeconds by mutableIntStateOf(0)
        private set
    var outcome by mutableStateOf(Outcome.NONE)
        private set
    var resultLevel by mutableIntStateOf(LEVEL_CAMERA)
        private set
    var gainPercent by mutableIntStateOf(0)
        private set

    @Volatile
    private var forced = -1
    private var scope: CoroutineScope? = null
    private var appContext: Context? = null
    private var job: Job? = null

    /** The level that is active now: the one that is being tested, or the saved one */
    fun level(): Int {
        //while the recording tests a level, only that level counts (the help of the FPS Estável would spoil the measure)
        if (forced >= 0) return forced.coerceIn(LEVEL_OFF, LEVEL_MAX)
        //the FPS Estável raises the level for a few seconds when the FPS falls under the floor of its band
        return maxOf(AllSettings.antiStutterLevel.getValue(), FpsStabilizer.assistLevel()).coerceIn(LEVEL_OFF, LEVEL_MAX)
    }

    /** The game (process of the game) is running: the camera option and the recording can work */
    fun attach(context: Context, scope: CoroutineScope) {
        appContext = context.applicationContext
        this.scope = scope
        available = true
        applyCamera()
    }

    fun detach() {
        job?.cancel()
        job = null
        runCatching { ZLBridge.setStallStats(false) }
        forced = -1
        available = false
        phase = Phase.IDLE
        scope = null
        appContext = null
    }

    /** Puts the sub-pixel camera of the native input on or off for the current level (it can change while the game runs) */
    fun applyCamera() {
        runCatching { ZLBridge.setSubPixelCamera(level() >= LEVEL_CAMERA) }
            .onFailure { Logger.warning(TAG, "The sub-pixel camera could not be switched", it) }
    }

    /** The player chose a level by hand */
    fun choose(level: Int) {
        AllSettings.antiStutterLevel.save(level.coerceIn(LEVEL_OFF, LEVEL_MAX))
        if (available) applyCamera()
    }

    fun startRecording() {
        val owner = scope ?: return
        if (phase == Phase.RECORDING) return
        job = owner.launch(Dispatchers.Default) {
            try {
                record()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                Logger.warning(TAG, "The recording of the stutters failed", e)
                outcome = Outcome.ERROR
                phase = Phase.DONE
            } finally {
                runCatching { ZLBridge.setStallStats(false) }
                forced = -1
                if (available) applyCamera()
            }
        }
    }

    fun cancelRecording() {
        job?.cancel()
        job = null
        runCatching { ZLBridge.setStallStats(false) }
        forced = -1
        if (available) applyCamera()
        if (phase == Phase.RECORDING) phase = Phase.IDLE
    }

    private class Totals {
        var frames = 0L
        var hitches = 0L
        var lostMs = 0L
        var totalMs = 0L
        var over50 = 0L
        var worstMs = 0L

        fun add(other: Totals) {
            frames += other.frames
            hitches += other.hitches
            lostMs += other.lostMs
            totalMs += other.totalMs
            over50 += other.over50
            if (other.worstMs > worstMs) worstMs = other.worstMs
        }

        /** The time that the hitches took, in ms, for each second of play */
        fun lostPerSecond(): Double = if (totalMs <= 0L) 0.0 else lostMs * 1000.0 / totalMs
    }

    private suspend fun record() {
        val totals = Array(LEVEL_MAX + 1) { Totals() }
        rounds = ORDER.size
        round = 0
        movedSeconds = 0
        gainPercent = 0
        outcome = Outcome.NONE
        phase = Phase.RECORDING
        toast(R.string.antistutter_toast_start)

        var invalidInARow = 0
        for ((index, level) in ORDER.withIndex()) {
            round = index + 1
            roundLevel = level
            movedSeconds = 0
            forced = level
            applyCamera()
            //the threads follow the new level at their next scan (500 ms) and the hint session at its next sample (1 s)
            delay(SETTLE_MS)
            val roundTotals = Totals()
            val movedMs = measureRound(roundTotals)
            if (movedMs >= ROUND_MIN_MOVING_MS) {
                totals[level].add(roundTotals)
                invalidInARow = 0
            } else {
                invalidInARow++
                if (invalidInARow >= 2) break
            }
        }
        ZLBridge.setStallStats(false)
        forced = -1

        val base = totals[LEVEL_OFF]
        val measured = totals.indices.filter { totals[it].totalMs >= MIN_TOTAL_MS }
        if (LEVEL_OFF !in measured || measured.size < 3) {
            outcome = Outcome.NOT_ENOUGH_MOVEMENT
            phase = Phase.DONE
            applyCamera()
            toast(R.string.antistutter_toast_nomove)
            return
        }

        val baseScore = base.lostPerSecond()
        val candidates = measured.filter { it >= LEVEL_CAMERA }
        val bestScore = candidates.minOf { totals[it].lostPerSecond() }
        //the least intrusive level that is as good as the best one (within 5%)
        val best = candidates.first { totals[it].lostPerSecond() <= bestScore * 1.05 + 0.05 }
        val gain = if (baseScore > 0.0) (baseScore - bestScore) / baseScore else 0.0

        val chosen: Int
        when {
            baseScore < CALM_LOST_PER_SECOND -> {
                outcome = Outcome.NO_STUTTER
                chosen = LEVEL_CAMERA
            }
            gain >= MIN_GAIN -> {
                outcome = Outcome.IMPROVED
                chosen = best
            }
            else -> {
                outcome = Outcome.LITTLE_DIFFERENCE
                chosen = LEVEL_CAMERA
            }
        }
        gainPercent = (gain * 100.0).toInt().coerceIn(0, 100)
        resultLevel = chosen

        val report = measured.joinToString(" | ") { level ->
            String.format(Locale.US, "N%d %.1f ms/s (%d hitches, worst %d ms)", level,
                totals[level].lostPerSecond(), totals[level].hitches, totals[level].worstMs)
        }
        AllSettings.antiStutterLevel.save(chosen)
        AllSettings.antiStutterReport.save(report)
        Logger.info(TAG, "Recorded: $report -> level $chosen (${outcome.name})")
        applyCamera()
        phase = Phase.DONE
        appContext?.let { toast(R.string.antistutter_toast_done, chosen) }
    }

    /**
     * Counts the frames of the game for one test. Only the moments in which the camera moved are counted (the position of the
     * cursor of the game changed), so a player that stands still does not make a level look better than it is.
     * Returns how long the camera moved (ms).
     */
    private suspend fun measureRound(into: Totals): Long {
        ZLBridge.setStallStats(true)
        var previous = LongArray(6)
        var lastX = CallbackBridge.mouseX
        var lastY = CallbackBridge.mouseY
        var moving = 0L
        var wall = 0L
        while (moving < ROUND_MOVING_MS && wall < ROUND_WALL_MS) {
            delay(SAMPLE_MS)
            wall += SAMPLE_MS
            val now = ZLBridge.stallStats()
            if (now == null || now.size < 6) continue
            val x = CallbackBridge.mouseX
            val y = CallbackBridge.mouseY
            val moved = abs(x - lastX) + abs(y - lastY) > 0.5f
            lastX = x
            lastY = y
            if (moved && now[0] > previous[0]) {
                into.frames += now[0] - previous[0]
                into.hitches += now[1] - previous[1]
                into.lostMs += now[2] - previous[2]
                into.totalMs += now[4] - previous[4]
                into.over50 += now[5] - previous[5]
                if (now[3] > into.worstMs) into.worstMs = now[3]
                moving += SAMPLE_MS
                movedSeconds = (moving / 1000L).toInt()
            }
            previous = now
        }
        return moving
    }

    private fun toast(resId: Int, vararg args: Any) {
        val context = appContext ?: return
        Handler(Looper.getMainLooper()).post {
            runCatching { Toast.makeText(context, context.getString(resId, *args), Toast.LENGTH_LONG).show() }
        }
    }
}
