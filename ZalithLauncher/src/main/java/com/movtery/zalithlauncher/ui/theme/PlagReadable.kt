/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import java.io.File

/**
 * Letters and icons in black or white, whichever is seen better where they are (the whole launcher reads its colors from
 * the color scheme, so changing the scheme changes every text and every icon).
 *
 * For each pair "surface / text on it" the contrast is measured (WCAG); when it is too low the text becomes black or white,
 * the one that contrasts more. The surfaces of the glass styles are see-through, so they are first put over the average
 * color of the wallpaper of the launcher, which is what is really behind the letters.
 */
internal object PlagReadable {
    private const val MIN_CONTRAST = 4.5f

    private fun contrast(a: Color, b: Color): Float {
        val l1 = a.luminance()
        val l2 = b.luminance()
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05f) / (lo + 0.05f)
    }

    /** The text color that is kept when it reads well on all of [surfaces]; otherwise black or white */
    private fun readable(text: Color, surfaces: List<Color>): Color {
        val worst = surfaces.minOf { contrast(text.copy(alpha = 1f), it) }
        if (worst >= MIN_CONTRAST) return text
        val white = surfaces.minOf { contrast(Color.White, it) }
        val black = surfaces.minOf { contrast(Color.Black, it) }
        return if (white >= black) Color.White else Color.Black
    }

    fun apply(scheme: ColorScheme, wallpaper: Color?): ColorScheme {
        //what is really behind a surface: the surface itself, over the wallpaper when it is see-through
        fun seen(surface: Color): Color =
            if (wallpaper != null && surface.alpha < 1f) surface.compositeOver(wallpaper) else surface.copy(alpha = 1f)

        val containers = listOf(
            scheme.surface, scheme.surfaceContainerLowest, scheme.surfaceContainerLow, scheme.surfaceContainer,
            scheme.surfaceContainerHigh, scheme.surfaceContainerHighest, scheme.surfaceVariant
        ).map(::seen)
        val base = listOf(scheme.background, scheme.surface).map(::seen)

        return scheme.copy(
            onSurface = readable(scheme.onSurface, containers),
            onSurfaceVariant = readable(scheme.onSurfaceVariant, containers),
            onBackground = readable(scheme.onBackground, base),
            onPrimary = readable(scheme.onPrimary, listOf(seen(scheme.primary))),
            onSecondary = readable(scheme.onSecondary, listOf(seen(scheme.secondary))),
            onTertiary = readable(scheme.onTertiary, listOf(seen(scheme.tertiary))),
            onPrimaryContainer = readable(scheme.onPrimaryContainer, listOf(seen(scheme.primaryContainer))),
            onSecondaryContainer = readable(scheme.onSecondaryContainer, listOf(seen(scheme.secondaryContainer))),
            onTertiaryContainer = readable(scheme.onTertiaryContainer, listOf(seen(scheme.tertiaryContainer))),
            onError = readable(scheme.onError, listOf(seen(scheme.error))),
            onErrorContainer = readable(scheme.onErrorContainer, listOf(seen(scheme.errorContainer)))
        )
    }

    /** The average color of the wallpaper (a picture, or a frame of the video); null when it cannot be read */
    fun averageColor(file: File, isVideo: Boolean): Color? {
        if (!file.isFile) return null
        return runCatching {
            val bitmap: Bitmap? = if (isVideo) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(file.absolutePath)
                    retriever.getFrameAtTime(1_000_000L)
                } finally {
                    runCatching { retriever.release() }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val options = BitmapFactory.Options().apply {
                    inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 64)
                }
                BitmapFactory.decodeFile(file.absolutePath, options)
            }
            bitmap?.let { source ->
                val small = Bitmap.createScaledBitmap(source, 8, 8, true)
                var r = 0L
                var g = 0L
                var b = 0L
                for (y in 0 until 8) for (x in 0 until 8) {
                    val p = small.getPixel(x, y)
                    r += (p shr 16) and 0xFF
                    g += (p shr 8) and 0xFF
                    b += p and 0xFF
                }
                if (small !== source) small.recycle()
                source.recycle()
                Color((r / 64).toInt(), (g / 64).toInt(), (b / 64).toInt())
            }
        }.getOrNull()
    }
}
