/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings

/**
 * The sounds of the launcher that are real recordings, put here at the request of the owner of the project:
 * the sound of the rank (for the prestige cards) and two sounds for the change of page.
 * They come from Brawl Stars (Supercell): the rights belong to their owners (see the credits in the README).
 * They follow the switch "Sons de página e de ranking" of the settings.
 */
object PlagUiSounds {
    private const val RANK = 0
    private const val PAGE_IN = 1
    private const val PAGE_OUT = 2

    private val raw = intArrayOf(R.raw.plag_rank, R.raw.plag_page_in, R.raw.plag_page_out)
    private val ids = IntArray(raw.size)
    private var pool: SoundPool? = null

    @Synchronized
    private fun ensure(context: Context): SoundPool {
        pool?.let { return it }
        val created = SoundPool.Builder()
            .setMaxStreams(3)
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

    private fun play(context: Context, index: Int, volume: Float) {
        if (!AllSettings.plagUiSounds.getValue()) return
        runCatching {
            //play() answers 0 and plays nothing while the sound is still loading
            ensure(context).play(ids[index], volume, volume, 1, 0, 1f)
        }
    }

    /** The sound of the rank: for the prestige cards */
    fun rank(context: Context) = play(context, RANK, 1f)

    /** A page that opens */
    fun pageIn(context: Context) = play(context, PAGE_IN, 0.7f)

    /** A page that closes (back) */
    fun pageOut(context: Context) = play(context, PAGE_OUT, 0.7f)
}
