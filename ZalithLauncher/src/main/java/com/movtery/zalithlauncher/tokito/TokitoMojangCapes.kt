/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.tokito

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "TokitoMojangCapes"

/** One official cape of Minecraft: the name that the game shows and the id of its texture on the servers of Mojang */
data class OfficialCape(val name: String, val hash: String)

/**
 * Plag Launcher r0.2.5: "Capas da Mojang". The official capes of Minecraft.
 *
 * The images are NOT inside the launcher (they are Mojang's art): the list has only the name and the texture id of each cape,
 * and the picture is downloaded from the texture server of Mojang (textures.minecraft.net) when the player opens the list, then
 * kept on the phone. The ids come from the Minecraft Wiki (page of each cape).
 *
 * A cape put on an Offline or TokiAuth account is only seen by the player on this phone: the other players only see the capes
 * that the server of Mojang gave to their own account.
 */
object TokitoMojangCapes {
    private const val BASE = "https://textures.minecraft.net/texture/"
    private const val MAX_BYTES = 1024 * 1024

    /** At most four downloads at the same time, so opening the list does not flood the phone */
    private val gate = Semaphore(4)

    val dir: File
        get() = File(PathManager.DIR_FILES_PRIVATE, "plag_capes_official")

    val all: List<OfficialCape> = listOf(
        OfficialCape("Migrator", "2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933"),
        OfficialCape("Vanilla", "f9a76537647989f9a0b6d001e320dac591c359e9e61a31f4ce11c88f207f0ad4"),
        OfficialCape("Pan", "28de4a81688ad18b49e735a273e086c18f1e3966956123ccb574034c06f5d336"),
        OfficialCape("Common", "5ec930cdd2629c8771655c60eebeb867b4b6559b0e6d3bc71c40c96347fa03f0"),
        OfficialCape("Founder's", "99aba02ef05ec6aa4d42db8ee43796d6cd50e4b2954ab29f0caeb85f96bf52a1"),
        OfficialCape("Cherry Blossom", "afd553b39358a24edfe3b8a9a939fa5fa4faa4d9a9c3d6af8eafb377fa05c2bb"),
        OfficialCape("Follower's", "569b7f2a1d00d26f30efe3f9ab9ac817b1e6d35f4f3cfb0324ef2d328223d350"),
        OfficialCape("Purple Heart", "cb40a92e32b57fd732a00fc325e7afb00a7ca74936ad50d8e860152e482cfbde"),
        OfficialCape("15th Anniversary", "cd9d82ab17fd92022dbd4a86cde4c382a7540e117fae7b9a2853658505a80625"),
        OfficialCape("MCC 15th Year", "56c35628fe1c4d59dd52561a3d03bfa4e1a76d397c8b9c476c2f77cb6aebb1df"),
        OfficialCape("Mojang Office", "5c29410057e32abec02d870ecb52ec25fb45ea81e785a7854ae8429d7236ca26"),
        OfficialCape("Home", "1de21419009db483900da6298a1e6cbf9f1bc1523a0dcdc16263fab150693edd"),
        OfficialCape("Menace", "dbc21e222528e30dc88445314f7be6ff12d3aeebc3c192054fba7e3b3f8c77b1"),
        OfficialCape("Yearn", "308b32a9e303155a0b4262f9e5483ad4a22e3412e84fe8385a0bdd73dc41fa89"),
        OfficialCape("Copper", "5e6f3193e74cd16cdd6637d9bae5484e3a37ff2a14c2d157c659a07810b1bdca"),
        OfficialCape("Zombie Horse", "a3f6e4f14801f3ea55e3d95b9b4ef3b5e8802d947f669de93d6ec4b9354a436b"),
        OfficialCape("Mojang Studios", "9e507afc56359978a3eb3e32367042b853cddd0995d17d0da995662913fb00f7"),
        OfficialCape("Mojang", "5786fe99be377dfb6858859f926c4dbc995751e91cee373468c5fbf4865e7151"),
        OfficialCape("Mojang Classic", "8f120319222a9f4a104e2f5cb97b2cda93199a2ee9e1585cb8d09d6f687cb761"),
        OfficialCape("MINECON 2011", "953cac8b779fe41383e675ee2b86071a71658f2180f56fbce8aa315ea70e2ed6"),
        OfficialCape("MINECON 2012", "a2e8d97ec79100e90a75d369d1b3ba81273c4f82bc1b737e934eed4a854be1b6"),
        OfficialCape("MINECON 2013", "153b1a0dfcbae953cdeb6f2c2bf6bf79943239b1372780da44bcbb29273131da"),
        OfficialCape("MINECON 2015", "b0cc08840700447322d953a02b965f1d65a13a603bf64b17c803c21446fe1635"),
        OfficialCape("MINECON 2016", "e7dfea16dc83c97df01a12fabbd1216359c0cd0ea42f9999b6e97c584963e980"),
        OfficialCape("Minecraft Experience", "7658c5025c77cfac7574aab3af94a46a8886e3b7722a895255fbf22ab8652434"),
        OfficialCape("Cobalt", "ca35c56efe71ed290385f4ab5346a1826b546a54d519e6a3ff01efa01acce81"),
        OfficialCape("Birthday", "2056f2eebd759cce93460907186ef44e9192954ae12b227d817eb4b55627a7fc"),
        OfficialCape("Translator", "1bf91499701404e21bd46b0191d63239a4ef76ebde88d27e4d430ac211df681e"),
        OfficialCape("Chinese Translator", "2262fb1d24912209490586ecae98aca8500df3eff91f2a07da37ee524e7e3cb6"),
        OfficialCape("Realms MapMaker", "17912790ff164b93196f08ba71d0e62129304776d0f347334f8a6eae509f8a56"),
        OfficialCape("Moderator", "ae677f7d98ac70a533713518416df4452fe5700365c09cf45d0d156ea9396551"),
        OfficialCape("Scrolls Champion", "3efadf6510961830f9fcc077f19b4daf286d502b5f5aafbd807c7bbffcaca245"),
        OfficialCape("Millionth Customer", "70efffaf86fe5bc089608d3cb297d3e276b9eb7a8f9f2fe6659c23a2d8b18edf"),
        OfficialCape("Turtle", "5048ea61566353397247d2b7d946034de926b997d5e66c86483dfb1e031aee95"),
        OfficialCape("Prismarine", "d8f8d13a1adf9636a16c31d47f3ecc9bb8d8533108aa5ad2a01b13b1a0c55eac"),
    )

    /** The file of a cape that is already on the phone, or null */
    fun cached(cape: OfficialCape): File? = File(dir, cape.hash + ".png").takeIf { it.isFile && it.length() > 0 }

    /**
     * The picture of the cape (64x32 or a multiple): from the phone if it is there, otherwise downloaded from Mojang.
     * null when the phone is offline or the texture server does not have it. It never throws.
     */
    suspend fun fetch(cape: OfficialCape): File? = withContext(Dispatchers.IO) {
        cached(cape)?.let { return@withContext it }
        gate.withPermit {
            cached(cape)?.let { return@withPermit it }
            try {
                val data = download(BASE + cape.hash) ?: return@withPermit null
                val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size) ?: return@withPermit null
                val normal = normalize(bitmap) ?: return@withPermit null
                dir.mkdirs()
                val target = File(dir, cape.hash + ".png")
                val temp = File(dir, cape.hash + ".tmp")
                temp.outputStream().use { normal.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                target
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.warning(TAG, "Could not get the cape ${cape.name}", e)
                null
            }
        }
    }

    /**
     * The old capes are 22x17 pixels (and the HD ones a multiple of it). The game and the launcher want the texture of 64x32
     * (or a multiple of it) with the cape in the corner, so a small one is put in the corner of a transparent 64x32 picture.
     */
    private fun normalize(bitmap: Bitmap): Bitmap? {
        val w = bitmap.width
        val h = bitmap.height
        if (w >= 64 && w % 64 == 0 && h == w / 2) return bitmap
        if (w >= 22 && w % 22 == 0 && h == w / 22 * 17) {
            val k = w / 22
            val out = Bitmap.createBitmap(64 * k, 32 * k, Bitmap.Config.ARGB_8888)
            Canvas(out).drawBitmap(bitmap, 0f, 0f, null)
            return out
        }
        return null
    }

    private fun download(link: String): ByteArray? {
        val connection = URL(link).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        return try {
            if (connection.responseCode != 200) return null
            connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BYTES) return null
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }
}
