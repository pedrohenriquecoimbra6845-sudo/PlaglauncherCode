/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import java.util.Locale

/**
 * The sounds of the launcher that are real recordings, put here at the request of the owner of the project:
 * the sound of the rank (for the prestige cards) and two sounds for the change of page.
 * They come from Brawl Stars (Supercell): the rights belong to their owners (see the credits in the README).
 * They follow the switch "Sons de página e de ranking" of the settings.
 *
 * Each rank has its own sound: all nine come from the same recording (the sting, without the voice), but each one was
 * edited in its own way (pitch, echo, bass or shine, length: soft for the first ranks, deep and long for the last ones),
 * and then the name of the rank is spoken in English by the voice of the phone.
 */
object PlagUiSounds {
    private const val RANKS = 9
    private const val PAGE_IN = RANKS
    private const val PAGE_OUT = RANKS + 1

    /** The names of the ranks, in the order of [PlagTiers], as they are spoken (English) */
    private val spoken = arrayOf("Beginner", "Copper", "Iron", "Gold", "Diamond", "Netherite", "Ultra", "Avaritia", "Addicted")

    private val raw = intArrayOf(
        R.raw.plag_rank_0, R.raw.plag_rank_1, R.raw.plag_rank_2, R.raw.plag_rank_3, R.raw.plag_rank_4,
        R.raw.plag_rank_5, R.raw.plag_rank_6, R.raw.plag_rank_7, R.raw.plag_rank_8,
        R.raw.plag_page_in, R.raw.plag_page_out
    )

    /** When the name of the rank is spoken, after the start of its sound (the sounds have different lengths) */
    private val voiceDelay = longArrayOf(550L, 600L, 650L, 700L, 800L, 950L, 900L, 1000L, 1150L)
    private val ids = IntArray(raw.size)
    private var pool: SoundPool? = null

    private val main = Handler(Looper.getMainLooper())
    private var voice: TextToSpeech? = null
    @Volatile private var voiceReady = false
    private val pending = ArrayList<Runnable>()

    @Synchronized
    private fun ensure(context: Context): SoundPool {
        pool?.let { return it }
        val created = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        val app = context.applicationContext
        for (i in raw.indices) ids[i] = created.load(app, raw[i], 1)
        pool = created
        return created
    }

    /** Loads the sounds before they are needed (the first play of a sound that is still loading is skipped) */
    fun preload(context: Context) {
        runCatching { ensure(context) }
    }

    /** Starts the voice of the phone (only when the rank screen opens, to not keep it running for nothing) */
    fun preloadVoice(context: Context) {
        if (voice != null) return
        runCatching {
            var created: TextToSpeech? = null
            created = TextToSpeech(context.applicationContext) { status ->
                val engine = created
                if (status == TextToSpeech.SUCCESS && engine != null) {
                    val result = engine.setLanguage(Locale.US)
                    voiceReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
                    runCatching {
                        engine.setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build()
                        )
                    }
                }
            }
            voice = created
        }
    }

    /** Frees the voice of the phone (when the rank screen closes) */
    fun releaseVoice() {
        stopPending()
        runCatching { voice?.stop(); voice?.shutdown() }
        voice = null
        voiceReady = false
    }

    private fun stopPending() {
        pending.forEach { main.removeCallbacks(it) }
        pending.clear()
    }

    private fun later(delayMs: Long, block: () -> Unit) {
        val r = Runnable { block() }
        pending.add(r)
        main.postDelayed(r, delayMs)
    }

    private fun play(context: Context, index: Int, volume: Float, rate: Float = 1f) {
        if (!AllSettings.plagUiSounds.getValue()) return
        runCatching {
            //play() answers 0 and plays nothing while the sound is still loading
            ensure(context).play(ids[index], volume, volume, 1, 0, rate.coerceIn(0.5f, 2f))
        }
    }

    /**
     * The sound of the rank [tier] (index of [PlagTiers]): its own edit of the sting, and then the name of the rank in English.
     */
    fun rank(context: Context, tier: Int) {
        if (!AllSettings.plagUiSounds.getValue()) return
        val level = tier.coerceIn(0, spoken.lastIndex)
        stopPending()
        runCatching { voice?.stop() }
        play(context, level, 1f)
        //the name of the rank, after the sting (like the recording did): the higher the rank, the deeper the voice
        later(voiceDelay[level]) { speak(level) }
    }

    private fun speak(level: Int) {
        val engine = voice ?: return
        if (!voiceReady) return
        runCatching {
            //the first ranks are spoken higher and quicker, the last ones deeper and slower
            engine.setPitch(1.15f - 0.07f * level)
            engine.setSpeechRate(1.0f - 0.05f * level)
            val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f) }
            engine.speak(spoken[level], TextToSpeech.QUEUE_FLUSH, params, "plag-rank-$level")
        }
    }

    /** A page that opens */
    fun pageIn(context: Context) = play(context, PAGE_IN, 0.7f)

    /** A page that closes (back) */
    fun pageOut(context: Context) = play(context, PAGE_OUT, 0.7f)
}

/** The sound of a page that opens, for an overlay (dialog) that opens: put it once inside the composable that opens the window */
@androidx.compose.runtime.Composable
fun PlagOverlayOpenSound() {
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) { PlagUiSounds.pageIn(context) }
}
