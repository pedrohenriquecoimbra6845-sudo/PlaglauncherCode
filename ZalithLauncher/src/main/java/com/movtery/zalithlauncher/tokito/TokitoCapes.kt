/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.tokito

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.isLocalAccount
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

private const val TAG = "TokitoCapes"

/**
 * Plag Launcher r0.2.5: the Capes category. A library of capes (PNG, 64x32 or a multiple of it) that can be put on the Offline and
 * TokiAuth accounts; a cape can be imported, made from a photo or painted in the launcher itself (see CapeEditorDialog).
 *
 * The official capes are not bundled here (they are Mojang's art): the list "Capas da Mojang" (see TokitoMojangCapes) downloads each
 * picture from the texture server of Mojang. The game shows the cape of the account without any mod (OfflineYggdrasilServer).
 */
object TokitoCapes {
    private const val MAX_CAPES = 40
    private const val MAX_PNG_BYTES = 2L * 1024 * 1024

    /** The face of the cape (the part that is seen on the back) in the texture of 64x32 */
    const val FACE_X = 1
    const val FACE_Y = 1
    const val FACE_W = 10
    const val FACE_H = 16

    val dir: File
        get() = File(PathManager.DIR_FILES_PRIVATE, "plag_capes")

    fun list(): List<File> =
        dir.listFiles { file -> file.isFile && file.extension.equals("png", ignoreCase = true) }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()

    fun nameOf(file: File): String = file.nameWithoutExtension

    fun delete(file: File) {
        file.delete()
    }

    /** A cape texture is 64x32 or a multiple of it (128x64...) */
    private fun validSize(width: Int, height: Int): Boolean =
        width >= 64 && width % 64 == 0 && height == width / 2

    /** Adds a PNG that the player picked. @return the file of the library, or null when it is not a cape or the library is full */
    suspend fun importPicked(context: Context, uri: Uri): File? = withContext(Dispatchers.IO) {
        if (list().size >= MAX_CAPES) return@withContext null
        try {
            val data = context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_PNG_BYTES) return@withContext null
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            if (!validSize(bounds.outWidth, bounds.outHeight)) return@withContext null
            dir.mkdirs()
            val file = uniqueFile(baseName(context, uri))
            file.writeBytes(data)
            file
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warning(TAG, "Failed to import the cape", e)
            null
        }
    }

    /** Makes a cape from a photo: the picture is cut to the proportion of the face of the cape (10x16) */
    suspend fun fromPhoto(context: Context, uri: Uri, name: String): File? = withContext(Dispatchers.IO) {
        if (list().size >= MAX_CAPES) return@withContext null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            var sample = 1
            while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
            val photo = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@withContext null

            //cut the middle of the picture in the proportion 10:16
            val targetRatio = FACE_W.toFloat() / FACE_H
            var cropW = photo.width
            var cropH = (cropW / targetRatio).toInt()
            if (cropH > photo.height) {
                cropH = photo.height
                cropW = (cropH * targetRatio).toInt()
            }
            val cropped = Bitmap.createBitmap(photo, (photo.width - cropW) / 2, (photo.height - cropH) / 2, cropW, cropH)
            val face = Bitmap.createScaledBitmap(cropped, FACE_W, FACE_H, true)
            val pixels = IntArray(FACE_W * FACE_H)
            face.getPixels(pixels, 0, FACE_W, 0, 0, FACE_W, FACE_H)
            save(pixels, name)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warning(TAG, "Failed to make a cape from the photo", e)
            null
        }
    }

    /** Saves a cape painted from the 10x16 pixels of its face (ARGB) */
    suspend fun save(face: IntArray, name: String, replace: File? = null): File? = withContext(Dispatchers.IO) {
        if (face.size != FACE_W * FACE_H) return@withContext null
        val clean = sanitize(name)
        //editing one of the capes of the library with the same name: it is saved over the old one
        val same = replace?.takeIf { it.isFile && it.nameWithoutExtension == clean && it.parentFile?.absolutePath == dir.absolutePath }
        if (same == null && list().size >= MAX_CAPES) return@withContext null
        try {
            dir.mkdirs()
            val file = same ?: uniqueFile(clean)
            file.outputStream().use { buildTexture(face).compress(Bitmap.CompressFormat.PNG, 100, it) }
            file
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warning(TAG, "Failed to save the cape", e)
            null
        }
    }

    /**
     * The texture of 64x32 around a face: the back is the face, the inside is the face a little darker, the sides, the top and the
     * bottom are the edges of the face.
     */
    fun buildTexture(face: IntArray): Bitmap {
        val bitmap = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        fun px(x: Int, y: Int) = face[y * FACE_W + x]
        fun dark(color: Int): Int {
            val a = Color.alpha(color)
            return Color.argb(a, Color.red(color) * 3 / 4, Color.green(color) * 3 / 4, Color.blue(color) * 3 / 4)
        }
        for (y in 0 until FACE_H) {
            for (x in 0 until FACE_W) {
                bitmap.setPixel(FACE_X + x, FACE_Y + y, px(x, y))
                bitmap.setPixel(12 + x, FACE_Y + y, dark(px(x, y)))
            }
            bitmap.setPixel(0, FACE_Y + y, dark(px(0, y)))
            bitmap.setPixel(11, FACE_Y + y, dark(px(FACE_W - 1, y)))
        }
        for (x in 0 until FACE_W) {
            bitmap.setPixel(FACE_X + x, 0, dark(px(x, 0)))
            bitmap.setPixel(11 + x, 0, dark(px(x, FACE_H - 1)))
        }
        return bitmap
    }

    /** The pixels of the face of a cape texture (10x16, ARGB), for the editor */
    fun readFace(file: File): IntArray? = try {
        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
        if (bitmap == null || !validSize(bitmap.width, bitmap.height)) {
            null
        } else {
            val scale = bitmap.width / 64
            IntArray(FACE_W * FACE_H) { i ->
                bitmap.getPixel((FACE_X + i % FACE_W) * scale, (FACE_Y + i / FACE_W) * scale)
            }
        }
    } catch (e: Exception) {
        null
    }

    /** Puts the cape on the account (only the Offline and TokitoAuth accounts take local capes) */
    suspend fun apply(account: Account, cape: File): Boolean = withContext(Dispatchers.IO) {
        if (!account.isLocalAccount()) return@withContext false
        try {
            val target = account.getCapeFile()
            target.parentFile?.mkdirs()
            cape.copyTo(target, overwrite = true)
            AccountsManager.suspendSaveAccount(account)
            AccountsManager.refreshWardrobe()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warning(TAG, "Failed to apply the cape", e)
            false
        }
    }

    /** Takes the cape off the account */
    suspend fun remove(account: Account): Boolean = withContext(Dispatchers.IO) {
        if (!account.isLocalAccount()) return@withContext false
        try {
            account.getCapeFile().delete()
            AccountsManager.suspendSaveAccount(account)
            AccountsManager.refreshWardrobe()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    private fun baseName(context: Context, uri: Uri): String {
        val raw = runCatching {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
        return sanitize(raw?.substringBeforeLast('.'))
    }

    private fun sanitize(name: String?): String {
        val clean = (name ?: "").replace(Regex("[^A-Za-z0-9 _.-]"), "_").trim().take(32)
        return if (clean.isBlank()) "cape" else clean
    }

    private fun uniqueFile(base: String): File {
        var file = File(dir, "$base.png")
        var n = 2
        while (file.exists()) {
            file = File(dir, "$base $n.png")
            n++
        }
        return file
    }
}
