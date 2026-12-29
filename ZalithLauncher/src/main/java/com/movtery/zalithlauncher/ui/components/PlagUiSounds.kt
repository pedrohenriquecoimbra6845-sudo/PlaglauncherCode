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
 * two sounds for the change of page. The owner says they come from Brawl Stars (Supercell): the rights belong to
 * their owners (see the credits in the README). They follow the switch "Sons de página e de ranking" of the settings.
 *
 * The ranks have no sound: the owner asked to take it out.
 */
object PlagUiSounds {
    private const val PAGE_IN = 0
    private const val PAGE_OUT = 1

    private val raw = intArrayOf(R.raw.plag_page_in, R.raw.plag_page_out)
    private val ids = IntArray(raw.size)
    private var pool: SoundPool? = null

    @Synchronized
    private fun ensure(context: Context): SoundPool {
        pool?.let { return it }
        val created = SoundPool.Builder()
            .setMaxStreams(4)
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

    /** The ranks have no sound and no voice now; kept so the rank screens do not change */
    @Suppress("UNUSED_PARAMETER")
    fun preloadVoice(context: Context) = Unit

    fun releaseVoice() = Unit

    @Suppress("UNUSED_PARAMETER")
    fun rank(context: Context, tier: Int) = Unit

    private fun play(context: Context, index: Int, volume: Float) {
        if (!AllSettings.plagUiSounds.getValue()) return
        runCatching {
            //play() answers 0 and plays nothing while the sound is still loading
            ensure(context).play(ids[index], volume, volume, 1, 0, 1f)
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
