/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.tokito

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * The sound of the welcome, made by the code (no sound file). It copies the background sound of the videos that the player sent
 * (the welcome of a Roblox fishing game). Under the voices and the music that the recordings have, the game makes:
 *  - a heavy boom at the moment of the flash: a deep sound that falls from about 130 Hz to 40 Hz,
 *  - a deep hum all the time (about 52, 80 and 116 Hz) that stays very quiet until the end,
 *  - a crystal shimmer that grows after the flash, made of thin tones at about 3788, 3740, 2932, 2276, 1928 and 1400 Hz
 *    (the two at 3740 and 3788 Hz beat against each other and are the loudest),
 *  - a faint note at 576 Hz and little pings of the same tones that twinkle while the shimmer stays.
 * [com.movtery.zalithlauncher.ui.components.PlagRevealSound] plays it. It lasts about 5.5 seconds.
 */
object PlagWelcomeSound {
    /** The moment of the faint note, in milliseconds after the start; the title of the welcome appears at the same moment */
    const val HIT_MS = 350L

    /** Samples per second of the sound that [synthesize] makes (mono, 16 bits) */
    const val RATE = 22050
    private const val SECONDS = 5.5f

    /** Makes the whole sound. Takes a few milliseconds of work: call it off the main thread. */
    fun synthesize(): ShortArray {
        val count = (RATE * SECONDS).toInt()
        val mix = FloatArray(count)
        val random = Random(2027)
        val twoPi = (2.0 * PI).toFloat()

        // 1) the boom of the flash: a deep sweep that falls, plus a short low rumble
        var boomPhase = 0f
        var rumble = 0f
        for (i in 0 until (1.4f * RATE).toInt()) {
            val t = i / RATE.toFloat()
            val freq = 40f + 90f * exp(-t * 6f)
            boomPhase += twoPi * freq / RATE
            val envelope = exp(-t * 3.0f) * min(1f, t * 120f)
            rumble = rumble * 0.97f + (random.nextFloat() * 2f - 1f) * 0.03f      // noise with only the low part
            mix[i] += sin(boomPhase) * 0.55f * envelope + rumble * 3.2f * exp(-t * 7f) * min(1f, t * 200f)
        }

        // 2) the deep hum: 52, 80 and 116 Hz with a slow flutter; loud at first, very quiet after the shimmer
        var humA = 0f
        var humB = 0f
        var humC = 0f
        for (i in 0 until count) {
            val t = i / RATE.toFloat()
            val flutter = sin(t * 3.7f) * 2f
            humA += twoPi * (52f + flutter) / RATE
            humB += twoPi * (80f + flutter) / RATE
            humC += twoPi * (116f + flutter * 1.5f) / RATE
            val level = 0.22f + 0.78f * exp(-t * 0.9f)
            val envelope = min(1f, t * 10f) * min(1f, (SECONDS - t) / 1.2f) * level
            mix[i] += (sin(humA) * 0.15f + sin(humB) * 0.09f + sin(humC) * 0.07f) * envelope
        }

        // 3) the crystal shimmer: thin tones that grow after the flash, stay until about 2.4 s and fade away until about 4.4 s
        val tones = floatArrayOf(3788f, 3740f, 2932f, 2276f, 1928f, 1400f)
        val volumes = floatArrayOf(0.060f, 0.050f, 0.034f, 0.034f, 0.026f, 0.026f)
        val rates = floatArrayOf(5.1f, 6.1f, 4.3f, 7.9f, 3.6f, 5.8f)
        for ((k, freq) in tones.withIndex()) {
            val step = twoPi * freq / RATE
            var phase = 0f
            for (i in 0 until count) {
                val t = i / RATE.toFloat()
                val rise = ((t - 0.20f) / 0.95f).coerceIn(0f, 1f)
                val fall = ((4.4f - t) / 2.0f).coerceIn(0f, 1f)
                val envelope = rise * rise * (3f - 2f * rise) * fall
                val tremolo = 0.65f + 0.35f * sin(t * rates[k] + k * 1.9f)
                mix[i] += sin(phase) * volumes[k] * envelope * tremolo
                phase += step
            }
        }

        // 4) the faint note when the title appears
        val hitStart = (HIT_MS * RATE / 1000L).toInt()
        addBell(mix, hitStart, 576f, 0.11f, 1.6f)
        addBell(mix, hitStart, 1152f, 0.04f, 1.2f)

        // 5) little pings at the tones of the shimmer, while it stays
        val pings = floatArrayOf(3788f, 2932f, 3740f, 2276f, 1928f)
        var at = 0.7f
        var n = 0
        while (at < 3.6f) {
            addBell(mix, (at * RATE).toInt(), pings[n % pings.size], 0.030f + random.nextFloat() * 0.030f, 0.28f)
            at += 0.12f + random.nextFloat() * 0.22f
            n++
        }

        // soft limiter, a short fade at both ends, then 16 bits
        val out = ShortArray(count)
        val fade = (0.02f * RATE).toInt()
        for (i in 0 until count) {
            var v = tanh(mix[i] * 1.3f) * 0.85f
            if (i < fade) v *= i / fade.toFloat()
            val toEnd = count - 1 - i
            if (toEnd < fade * 4) v *= max(0f, toEnd / (fade * 4f))
            out[i] = (v * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    /** Adds one bell: partials at 1, 2.76, 5.4 and 8.9 times the note, each one that falls faster than the one before */
    private fun addBell(mix: FloatArray, start: Int, freq: Float, volume: Float, seconds: Float) {
        val ratios = floatArrayOf(1f, 2.76f, 5.4f, 8.9f)
        val levels = floatArrayOf(1f, 0.42f, 0.18f, 0.08f)
        val length = (seconds * RATE).toInt()
        for (partial in ratios.indices) {
            val step = (2.0 * PI).toFloat() * freq * ratios[partial] / RATE
            if (freq * ratios[partial] > RATE / 2.2f) continue
            val decay = 3.2f * (1f + partial * 0.9f) / seconds
            var phase = 0f
            for (n in 0 until length) {
                val i = start + n
                if (i >= mix.size) break
                if (i < 0) { phase += step; continue }
                val t = n / RATE.toFloat()
                val envelope = exp(-t * decay) * min(1f, t * 600f)
                mix[i] += sin(phase) * volume * levels[partial] * envelope
                phase += step
            }
        }
    }
}
