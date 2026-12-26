/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.movtery.zalithlauncher.setting.AllSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val SOUND_RATE = 44_100

/** The moment (seconds) when the title lands, the same as in [drawPlagReveal] */
private const val LANDING = 1.1

/**
 * The sound of the welcome, made by the code (no file): a shimmer that goes up and then four little bells when the
 * title lands. It follows the sound switch of the opening video, and stops when the screen goes away.
 */
@Composable
fun PlagRevealSound() {
    LaunchedEffect(Unit) {
        if (!AllSettings.plagIntroSound.getValue()) return@LaunchedEffect
        val samples = withContext(Dispatchers.Default) { buildRevealSound() }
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
                        .setSampleRate(SOUND_RATE)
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
        }.getOrNull()
        try {
            delay(samples.size * 1000L / SOUND_RATE + 100L)
        } finally {
            runCatching { track?.release() }
        }
    }
}

private fun buildRevealSound(): ShortArray {
    val total = (SOUND_RATE * 2.8).toInt()
    val mix = DoubleArray(total)

    //the shimmer that goes up until the title lands
    var phase = 0.0
    val rise = (SOUND_RATE * LANDING).toInt()
    for (i in 0 until rise) {
        val part = i.toDouble() / rise
        phase += 2.0 * PI * (380.0 + 1300.0 * part * part) / SOUND_RATE
        val tremolo = 0.7 + 0.3 * sin(2.0 * PI * 18.0 * i / SOUND_RATE)
        //it fades at the very end, so it does not click
        val end = ((1.0 - part) * 20.0).coerceAtMost(1.0)
        mix[i] += 0.13 * part * end * tremolo * (sin(phase) + 0.35 * sin(phase * 2.01))
    }

    //four bells, one after the other (C, E, G and C)
    val notes = doubleArrayOf(1046.5, 1318.5, 1568.0, 2093.0)
    notes.forEachIndexed { index, note ->
        val start = (SOUND_RATE * (LANDING + index * 0.09)).toInt()
        for (i in start until total) {
            val t = (i - start).toDouble() / SOUND_RATE
            val attack = (t * 250.0).coerceAtMost(1.0)
            val tail = ((total - i).toDouble() / (SOUND_RATE * 0.1)).coerceAtMost(1.0)
            val envelope = attack * tail * exp(-t / 0.42)
            mix[i] += 0.15 * envelope * (sin(2.0 * PI * note * t) + 0.3 * sin(2.0 * PI * note * 2.0 * t))
        }
    }

    return ShortArray(total) { (mix[it].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort() }
}
