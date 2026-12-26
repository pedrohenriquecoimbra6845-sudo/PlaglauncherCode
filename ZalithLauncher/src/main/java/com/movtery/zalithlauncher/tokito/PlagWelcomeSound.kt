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
 * The sound of the welcome, made by the code (no sound file). It copies the background sound of the video that the player sent.
 * The loud part of that video, after 2.2 seconds, is the voice of the person who recorded it (it is not used); under it the game has:
 *  - a quiet whoosh at the very start (noise above 4 kHz that dies in a tenth of a second),
 *  - a deep hum all the time (55 to 116 Hz),
 *  - a crystal shimmer that grows from the first half second to about 1.4 s, made of thin tones at about 1.25k, 1.4k, 2.3k, 2.9k and 3.7k Hz
 *    (the two at 3741 and 3789 Hz beat against each other), and one small bell at 1.4 s (about 350 and 620 Hz).
 * Here the bell is moved to [HIT_MS], the moment when the title of the welcome lands, so the sound and the picture meet.
 * [com.movtery.zalithlauncher.ui.components.PlagRevealSound] plays it. It lasts about 3.2 seconds.
 */
object PlagWelcomeSound {
    /** The moment of the bell, in milliseconds after the start; the title of the welcome lands at the same moment */
    const val HIT_MS = 450L

    /** Samples per second of the sound that [synthesize] makes (mono, 16 bits) */
    const val RATE = 22050
    private const val SECONDS = 3.2f

    /** Makes the whole sound (about 3.2 seconds). Takes a few milliseconds of work: call it off the main thread. */
    fun synthesize(): ShortArray {
        val count = (RATE * SECONDS).toInt()
        val mix = FloatArray(count)
        val random = Random(2027)
        val twoPi = (2.0 * PI).toFloat()

        // 1) the whoosh of the start: noise without the low part, gone in a tenth of a second
        var previous = 0f
        for (i in 0 until (0.30f * RATE).toInt()) {
            val t = i / RATE.toFloat()
            val noise = random.nextFloat() * 2f - 1f
            val high = noise - previous * 0.85f           // takes the low part away
            previous = noise
            val envelope = exp(-t * 14f) * min(1f, t * 250f)
            mix[i] += high * 0.30f * envelope
        }

        // 2) the deep hum, all the time: 58 Hz with its octave and a note in between, with a slow flutter
        var humA = 0f
        var humB = 0f
        var humC = 0f
        for (i in 0 until count) {
            val t = i / RATE.toFloat()
            val flutter = sin(t * 4.4f) * 3f
            humA += twoPi * (58f + flutter) / RATE
            humB += twoPi * (116f + flutter * 2f) / RATE
            humC += twoPi * 96f / RATE
            val envelope = min(1f, t * 8f) * min(1f, (SECONDS - t) / 0.9f)
            mix[i] += (sin(humA) * 0.16f + sin(humB) * 0.07f + sin(humC) * 0.04f) * envelope
        }

        // 3) the crystal shimmer: thin tones that grow from 0.4 s, stay until about 1.9 s and then fade away
        val tones = floatArrayOf(1249f, 1396f, 2291f, 2934f, 3741f, 3789f)
        val rates = floatArrayOf(5.1f, 6.7f, 4.3f, 7.9f, 3.6f, 5.8f)
        for ((k, freq) in tones.withIndex()) {
            val step = twoPi * freq / RATE
            var phase = 0f
            for (i in 0 until count) {
                val t = i / RATE.toFloat()
                val rise = ((t - 0.35f) / 0.9f).coerceIn(0f, 1f)
                val fall = ((SECONDS - 0.2f - t) / 1.3f).coerceIn(0f, 1f)
                val envelope = rise * rise * (3f - 2f * rise) * fall
                val tremolo = 0.65f + 0.35f * sin(t * rates[k] + k * 1.9f)
                mix[i] += sin(phase) * 0.040f * envelope * tremolo
                phase += step
            }
        }

        // 4) the small bell when the title lands (the two notes of the video, and a quiet one above them)
        val hitStart = (HIT_MS * RATE / 1000L).toInt()
        addBell(mix, hitStart, 352f, 0.26f, 1.7f)
        addBell(mix, hitStart, 624f, 0.22f, 1.5f)
        addBell(mix, hitStart + (0.06f * RATE).toInt(), 1249f, 0.10f, 1.1f)

        // 5) sparkles: tiny pings at the tones of the shimmer, until near the end
        var at = 0.9f
        val pings = floatArrayOf(2291f, 3741f, 2934f, 3789f, 1396f)
        var n = 0
        while (at < SECONDS - 0.5f) {
            addBell(mix, (at * RATE).toInt(), pings[n % pings.size], 0.045f + random.nextFloat() * 0.035f, 0.30f)
            at += 0.10f + random.nextFloat() * 0.18f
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
