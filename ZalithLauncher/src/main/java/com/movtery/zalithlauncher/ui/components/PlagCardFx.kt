/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Cartoon smoke in flat colors, like the rank cards of an arena game: comic speed lines behind and three banks of
 * puffs with hard edges that roll in from the corners, in the colors of the tier.
 */
fun DrawScope.drawPlagSmoke(tier: Int, ms: Long) {
    val t = PlagTiers[tier.coerceIn(0, PlagTiers.lastIndex)]
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val seconds = ms / 1000f

    //slanted bands behind the player
    for (i in 0 until 3) {
        val x = w * (0.05f + 0.34f * i) + sin(seconds * 0.6f + i) * w * 0.03f
        val band = Path().apply {
            moveTo(x + w * 0.34f, 0f)
            lineTo(x + w * 0.46f, 0f)
            lineTo(x + w * 0.02f, h)
            lineTo(x - w * 0.10f, h)
            close()
        }
        drawPath(band, t.first.copy(alpha = 0.10f))
    }

    smokeBank(lerp(t.second, Color.Black, 0.15f), h * 0.76f, 1.20f, seconds * 0.7f, 0)
    smokeBank(lerp(t.first, t.second, 0.45f), h * 0.84f, 1.00f, seconds, 2)
    smokeBank(lerp(t.first, Color.White, 0.30f), h * 0.93f, 0.78f, seconds * 1.35f, 5)

    //loose puffs that leave the smoke and shrink as they go up
    for (i in 0 until 6) {
        val phase = (ms / (3600f + i * 420f) + i * 0.19f) % 1f
        val x = w * ((i * 37 + 9) % 100) / 100f
        val y = h * (0.80f - 0.30f * phase)
        val radius = w * 0.045f * (1f - phase)
        val center = Offset(x, y)
        drawCircle(lerp(t.first, t.second, 0.3f), radius, center)
        drawCircle(lerp(t.first, Color.White, 0.55f), radius * 0.55f, Offset(x - radius * 0.2f, y - radius * 0.25f))
    }
    //sharp sparks
    for (i in 0 until 5 + tier) {
        val twinkle = sin(seconds * 3f + i * 1.7f).coerceAtLeast(0f)
        if (twinkle <= 0f) continue
        val x = w * ((i * 53 + 17) % 100) / 100f
        val y = h * (0.22f + ((i * 29) % 55) / 100f)
        val r = 7.dp.toPx() * twinkle
        val spark = Path().apply {
            moveTo(x, y - r)
            lineTo(x + r * 0.28f, y)
            lineTo(x, y + r)
            lineTo(x - r * 0.28f, y)
            close()
        }
        drawPath(spark, Color.White.copy(alpha = 0.9f * twinkle))
    }
}

/** One bank of smoke: opaque circles that join into one shape with a scalloped edge, taller at the sides */
private fun DrawScope.smokeBank(color: Color, base: Float, scale: Float, seconds: Float, offset: Int) {
    val w = size.width
    val count = 9
    val half = (count - 1) / 2f
    for (i in 0 until count) {
        val edge = abs(i - half) / half
        val x = w * i / (count - 1f)
        val radius = w * (0.06f + 0.09f * edge) * scale * (1f + 0.08f * sin(seconds * 2.2f + i * 1.3f + offset))
        val y = base - edge * size.height * 0.09f * scale + sin(seconds * 1.4f + i + offset) * 4.dp.toPx()
        drawCircle(color, radius, Offset(x, y))
        drawCircle(color, radius * 0.62f, Offset(x + radius * 0.72f, y - radius * 0.45f))
    }
    drawRect(color, topLeft = Offset(0f, base), size = Size(w, size.height - base))
}

internal const val PLAG_SOUND_RATE = 44_100

/** Plays a short sound that was made by the code, and frees it when it ends */
internal suspend fun playPlagSamples(samples: ShortArray) {
    val track = runCatching {
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(PLAG_SOUND_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
            .apply {
                write(samples, 0, samples.size)
                play()
            }
    }.getOrNull() ?: return
    try {
        delay(samples.size * 1000L / PLAG_SOUND_RATE + 80L)
    } finally {
        runCatching { track.release() }
    }
}

/** The sound of a card: a drum roll that grows, a hit and two brass calls, higher for a higher tier */
suspend fun playPlagCardSound(tier: Int) {
    val samples = withContext(Dispatchers.Default) { buildCardSound(tier) }
    playPlagSamples(samples)
}

private fun buildCardSound(tier: Int): ShortArray {
    val rate = PLAG_SOUND_RATE.toDouble()
    val total = (rate * 1.9).toInt()
    val mix = DoubleArray(total)
    val hit = 0.62
    val random = Random(7)
    var low = 0.0
    var bright = 0.0
    for (i in 0 until total) {
        val t = i / rate
        val noise = random.nextDouble(-1.0, 1.0)
        low += (noise - low) * 0.012
        bright += (noise - bright) * (0.03 + 0.5 * (t / hit).coerceAtMost(1.0).pow(3))
        if (t < hit) {
            //the rumble that grows
            val rise = t / hit
            val roll = 0.7 + 0.3 * sin(2.0 * PI * 26.0 * t)
            mix[i] += roll * (low * 1.8 * rise + bright * 0.35 * rise * rise) + 0.18 * rise * sin(2.0 * PI * (48.0 + 30.0 * rise) * t)
        } else {
            //the hit: a low boom that falls and a crack of noise
            val after = t - hit
            val boom = 2.0 * PI * (40.0 * after + 75.0 * 0.09 * (1.0 - exp(-after / 0.09)))
            mix[i] += 0.55 * exp(-after / 0.22) * sin(boom) + low * 1.2 * exp(-after / 0.3) + noise * 0.14 * exp(-after / 0.04)
        }
    }

    val root = 146.83 * 2.0.pow(tier / 12.0)
    fun brass(start: Double, length: Double, note: Double, gain: Double) {
        val from = (start * rate).toInt()
        val to = min(total, ((start + length) * rate).toInt())
        var phase = 0.0
        for (i in from until to) {
            val t = (i - from) / rate
            phase += 2.0 * PI * note * (1.0 + 0.006 * sin(2.0 * PI * 5.5 * t)) / rate
            //brighter at the attack, like a horn that is blown hard
            val harmonics = 3 + (7.0 * exp(-t / 0.25)).toInt()
            var value = 0.0
            for (h in 1..harmonics) value += sin(phase * h) / h
            val envelope = (t / 0.018).coerceAtMost(1.0) * exp(-t / (length * 0.6)) * ((length - t) / 0.05).coerceIn(0.0, 1.0)
            mix[i] += gain * envelope * value
        }
    }
    brass(hit, 0.17, root * 2.0, 0.16)
    brass(hit, 0.17, root * 3.0, 0.12)
    brass(hit + 0.21, 1.05, root * 2.0, 0.16)
    brass(hit + 0.21, 1.05, root * 3.0, 0.13)
    brass(hit + 0.21, 1.05, root * 4.0, 0.11)
    brass(hit + 0.21, 1.05, root * 5.04, 0.08)

    val peak = mix.maxOf { abs(it) }.coerceAtLeast(1.0)
    return ShortArray(total) { (mix[it] / peak * 0.85 * Short.MAX_VALUE).toInt().toShort() }
}
