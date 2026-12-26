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
import com.movtery.zalithlauncher.tokito.PlagWelcomeSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val SOUND_RATE = PlagWelcomeSound.RATE

/**
 * The sound of the welcome, made by the code (no file), like the background sound of the video that the player sent:
 * a whoosh, a deep hum, a crystal shimmer and a small bell when the title lands (see [PlagWelcomeSound]).
 * It follows the sound switch of the opening video, and stops when the screen goes away.
 */
@Composable
fun PlagRevealSound() {
    LaunchedEffect(Unit) {
        if (!AllSettings.plagIntroSound.getValue()) return@LaunchedEffect
        val samples = withContext(Dispatchers.Default) { PlagWelcomeSound.synthesize() }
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
