/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.tokito

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.bridge.ZLBridge
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.lwjgl.glfw.CallbackBridge

private const val TAG = "FpsStabilizer"

/**
 * Plag Launcher r0.2.4: "FPS Estável". THERE IS NO FPS LIMIT HERE: nothing waits, sleeps or caps a frame, the game runs as fast as
 * the phone can and the band only moves up when the phone can do more.
 *
 * What it does, in order:
 *
 * 1. Every 250 ms it reads the real number of frames that the game showed (a native counter, one add per frame) and turns it
 *    into FPS; a second of those windows is the "current FPS".
 * 2. For [LEARN_MS] of play (about 8 seconds, so it locks fast) it learns where the phone plays: the FPS that the game does
 *    not go below (the lower quarter of what it measured) is rounded to a band of 10 FPS. 124, 126 and 129 FPS become the band
 *    120 to 130, and the FLOOR of the band is 120.
 * 3. From then on, when the FPS (the last half second) falls below the floor, strong help starts at once (level 2), goes to the
 *    maximum (level 3) after 750 ms and is only released after ten calm seconds. The help is what the phone can
 *    do without touching the game or the FPS: the priority of the threads of the game and of the main thread (see
 *    [TokitoThreadBoost]), the loaders of chunks and particles run behind the render thread, and the ADPF hint session of Android
 *    ([TokitoAdpf]) gets the floor as its goal and a report every 250 ms, so Android raises the CPU speed when the game is below it.
 * 4. The band follows the phone: when the lower quarter of the last 5 seconds is in a higher band, the floor goes up (it can jump
 *    more than one band); when the phone cannot hold the floor for 20 seconds even with the help, the floor goes down one band
 *    (and comes back up by itself when the phone holds more again). A promise of "never below" that the hardware cannot keep would
 *    be a lie, so the band is honest about what the phone does.
 *
 * It is a hint to the scheduler of Android, not a promise: a phone that is hot or already at its limit cannot be pushed.
 */
object FpsStabilizer {
    /** The bands are 10 FPS wide */
    const val STEP = 10

    private const val SAMPLE_MS = 250L
    private const val LEARN_MS = 8_000L
    private const val MIN_VALID_FPS = 20.0
    private const val MIN_FLOOR = 30

    /** FPS of jitter that is not a drop (119.7 is 120) */
    private const val TOLERANCE = 2.0

    /** 40 seconds of samples */
    private const val HISTORY = 160
    /** 5 seconds of samples */
    private const val RAISE_SAMPLES = 20
    /** 10 seconds of samples */
    private const val LOWER_SAMPLES = 40

    private const val RAISE_COOLDOWN_MS = 3_000L
    private const val LOWER_AFTER_DIP_MS = 20_000L
    /** 0: the first drop already gets the strong help */
    private const val LEVEL2_AFTER_MS = 0L
    private const val LEVEL3_AFTER_MS = 750L
    private const val RELEASE_AFTER_CALM_MS = 10_000L

    /** The switch is on and the game is running */
    var active by mutableStateOf(false)
        private set

    /** Still learning where the phone plays */
    var learning by mutableStateOf(false)
        private set

    /** 0 to 100 while learning */
    var learnPercent by mutableIntStateOf(0)
        private set

    /** The floor of the band (0 until it is learned) */
    var floor by mutableIntStateOf(0)
        private set

    /** Current FPS (the last second), rounded */
    var fps by mutableIntStateOf(0)
        private set

    /** The help that is active now: 0 none, 1 to 3 */
    var assist by mutableIntStateOf(0)
        private set

    @Volatile
    private var foreground = true
    @Volatile
    private var halfSecondFps = 0.0

    /** The loop of the game is running, the switch is on and the floor is known */
    fun engaged(): Boolean = active && !learning && floor > 0

    /** The help level for [TokitoThreadBoost] and [TokitoAdpf] (0 while it is learning or the switch is off) */
    fun assistLevel(): Int = if (engaged()) assist else 0

    /** FPS of the last half second: faster to notice a drop than the counter of one second */
    fun fastFps(): Double = halfSecondFps

    fun setForeground(value: Boolean) {
        foreground = value
    }

    /** The FPS that goes with a band: 124 is band 120 (the jitter of [TOLERANCE] FPS is allowed) */
    private fun bandOf(value: Double): Int =
        (((value + TOLERANCE) / STEP).toInt() * STEP).coerceAtLeast(STEP)

    private fun percentile(values: DoubleArray, count: Int, fraction: Double): Double {
        if (count <= 0) return 0.0
        val copy = values.copyOf(count)
        copy.sort()
        return copy[((count - 1) * fraction).toInt().coerceIn(0, count - 1)]
    }

    private fun reset() {
        active = false
        learning = false
        learnPercent = 0
        floor = 0
        fps = 0
        assist = 0
        halfSecondFps = 0.0
    }

    /** Runs while the game runs; it does nothing while the switch "FPS Estável" is off. */
    fun launchIn(scope: CoroutineScope): Job = scope.launch(Dispatchers.Default) {
        //the one-second history that decides the band (only frames of a game that is really drawing)
        val history = DoubleArray(HISTORY)
        var count = 0
        fun push(value: Double) {
            if (count == HISTORY) {
                System.arraycopy(history, 1, history, 0, HISTORY - 1)
                count--
            }
            history[count++] = value
        }
        fun lastSamples(n: Int): DoubleArray {
            val take = minOf(n, count)
            return history.copyOfRange(count - take, count)
        }

        val windows = DoubleArray(4)
        var windowCount = 0
        var lastFrames = -1L
        var lastNs = 0L
        var nativeCounter = true

        var learnedMs = 0L
        var dipMs = 0L
        var calmMs = 0L
        var sinceChangeMs = RAISE_COOLDOWN_MS

        try {
            while (isActive) {
                delay(SAMPLE_MS)
                if (!AllSettings.perfFpsStable.getValue() || !foreground) {
                    if (active || count > 0 || windowCount > 0) {
                        reset()
                        count = 0
                        windowCount = 0
                        learnedMs = 0L
                        dipMs = 0L
                        calmMs = 0L
                        lastFrames = -1L
                    }
                    continue
                }
                active = true

                //----- the FPS of this window of 250 ms
                val nowNs = System.nanoTime()
                val window: Double
                if (nativeCounter) {
                    val frames = try {
                        ZLBridge.frameCount()
                    } catch (e: Throwable) {
                        nativeCounter = false
                        Logger.warning(TAG, "The native frame counter is not there, the FPS of one second is used instead", e)
                        -1L
                    }
                    if (frames < 0L) continue
                    if (lastFrames < 0L || frames < lastFrames) {
                        lastFrames = frames
                        lastNs = nowNs
                        continue
                    }
                    val seconds = (nowNs - lastNs) / 1_000_000_000.0
                    val delta = frames - lastFrames
                    lastFrames = frames
                    lastNs = nowNs
                    //a window that came very late: the app was paused or the phone was busy, it is not a sample
                    if (seconds <= 0.0 || seconds > 1.0) {
                        windowCount = 0
                        continue
                    }
                    window = delta / seconds
                } else {
                    window = CallbackBridge.getCurrentFps().toDouble()
                }

                //keep the last four windows (one second)
                if (windowCount < windows.size) {
                    windows[windowCount++] = window
                } else {
                    System.arraycopy(windows, 1, windows, 0, windows.size - 1)
                    windows[windows.size - 1] = window
                }
                halfSecondFps = if (windowCount >= 2) (windows[windowCount - 1] + windows[windowCount - 2]) / 2.0 else window
                val oneSecond = windows.take(windowCount).average()
                fps = oneSecond.toInt()

                //----- learning: the first seconds of a game that really draws
                if (floor == 0) {
                    learning = true
                    if (oneSecond >= MIN_VALID_FPS && windowCount >= windows.size) {
                        push(oneSecond)
                        learnedMs += SAMPLE_MS
                    }
                    learnPercent = (learnedMs * 100L / LEARN_MS).toInt().coerceIn(0, 100)
                    if (learnedMs >= LEARN_MS && count > 0) {
                        floor = bandOf(percentile(history, count, 0.25)).coerceAtLeast(MIN_FLOOR)
                        learning = false
                        learnPercent = 100
                        sinceChangeMs = 0L
                        Logger.info(TAG, "Band locked: $floor to ${floor + STEP} FPS")
                    }
                    continue
                }

                //----- a game that is not drawing (loading, paused) is not a sample for the band
                if (oneSecond >= MIN_VALID_FPS && windowCount >= windows.size) push(oneSecond)
                sinceChangeMs += SAMPLE_MS

                //----- a drop under the floor: the help starts now
                val dipping = halfSecondFps < floor - TOLERANCE
                if (dipping) {
                    dipMs += SAMPLE_MS
                    calmMs = 0L
                    val wanted = when {
                        dipMs >= LEVEL3_AFTER_MS -> 3
                        dipMs >= LEVEL2_AFTER_MS -> 2
                        else -> 1
                    }
                    if (wanted > assist) assist = wanted
                } else {
                    dipMs = 0L
                    calmMs += SAMPLE_MS
                    if (assist > 0 && calmMs >= RELEASE_AFTER_CALM_MS) assist = 0
                }

                //----- the band follows the phone
                if (dipMs >= LOWER_AFTER_DIP_MS && floor > MIN_FLOOR) {
                    //it could not hold the floor even with the help: down to what it does (never more than one band at once)
                    val typical = bandOf(percentile(lastSamples(LOWER_SAMPLES), minOf(LOWER_SAMPLES, count), 0.5))
                    val lowered = minOf(floor - STEP, typical).coerceAtLeast(MIN_FLOOR)
                    Logger.info(TAG, "The phone did not hold $floor FPS for ${dipMs / 1000} s: the floor goes to $lowered")
                    floor = lowered
                    dipMs = 0L
                    sinceChangeMs = 0L
                } else if (sinceChangeMs >= RAISE_COOLDOWN_MS && count >= RAISE_SAMPLES) {
                    val recent = lastSamples(RAISE_SAMPLES)
                    val candidate = bandOf(percentile(recent, recent.size, 0.25))
                    if (candidate > floor) {
                        Logger.info(TAG, "The phone holds more: the floor goes from $floor to $candidate FPS")
                        floor = candidate
                        sinceChangeMs = 0L
                    }
                }
            }
        } finally {
            reset()
        }
    }
}
