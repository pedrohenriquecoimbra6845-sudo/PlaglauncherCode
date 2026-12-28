/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.tokito

import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountType
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.game.account.isTokiAuthAccount
import com.movtery.zalithlauncher.path.DOWNLOAD_OKHTTP_CLIENT
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.path.createRequestBuilder
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val TAG = "PlagTopOnline"

/**
 * Plag Launcher: the online side of the Top and of the protected nicknames (server in `server/plag-top`).
 *
 * The Top only works when the player accepted ("Top online" in the Top window or in the settings, off by default):
 * it sends the nickname, the type of the account, the seconds and the days played.
 * The protection of the nicknames between devices has its own switch (on by default, in the settings): it sends only the
 * nickname that is being added (to ask if it has a password) and, when a password is set, its proof.
 * Never a token, an e-mail or a password: the password of a protected nickname becomes a "proof" (PBKDF2, made on the
 * phone) and the server keeps only the SHA-256 of that proof.
 *
 * The address of the server is not in the app: it is read from the file `tokito-top.json` of the repository (so the
 * owner can change it without a new APK). While the file has no address the Top online stays "no server".
 * It works for every version of the launcher that has this code, whatever the Minecraft version is; older launchers
 * cannot send or see anything.
 */
object PlagTopOnline {
    private const val CONFIG_URL =
        "https://raw.githubusercontent.com/pedrohenriquecoimbra6845-sudo/PlaglauncherCode/plag-r003/tokito-top.json"
    private const val CONFIG_TTL_MS = 30L * 60L * 1000L
    private const val REPORT_EVERY_MS = 6L * 60L * 60L * 1000L
    private const val MIN_GAIN_SECONDS = 300L
    private const val PROOF_ROUNDS = 100_000
    private val NAME_RE = Regex("^[A-Za-z0-9_]{3,16}$")
    private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

    data class Entry(val name: String, val type: String, val seconds: Long, val days: Int)

    enum class State { OFF, LOADING, OK, NO_SERVER, ERROR }

    /** The players that the server sent the last time (empty until the first answer) */
    val players = MutableStateFlow<List<Entry>>(emptyList())
    val state = MutableStateFlow(State.OFF)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client by lazy { DOWNLOAD_OKHTTP_CLIENT.newBuilder().callTimeout(12, TimeUnit.SECONDS).build() }

    @Volatile private var cachedUrl: String? = null
    @Volatile private var cachedAt = 0L

    val enabled: Boolean get() = AllSettings.plagTopOnline.getValue()

    /** The protection of the nicknames between devices (it does not depend on the Top online) */
    val nickLockEnabled: Boolean get() = AllSettings.plagNickLockOnline.getValue()

    /** How the protection of a nickname between devices stands: off, no server yet, or ready */
    enum class LockLink { OFF, NO_SERVER, READY }

    suspend fun lockLink(): LockLink = when {
        !nickLockEnabled -> LockLink.OFF
        serverUrl() == null -> LockLink.NO_SERVER
        else -> LockLink.READY
    }

    /** The server already keeps the password of this nickname (this device registered it) */
    fun isRegistered(name: String): Boolean = readStore().optJSONObject("claimed")?.optBoolean(key(name)) == true

    /** The server has ANOTHER password for this nickname (it was set on another device): the one of this device does not count there */
    fun hasConflict(name: String): Boolean = readStore().optJSONObject("conflicts")?.optBoolean(key(name)) == true

    // ---- file with the proofs of the protected nicknames and with what was already sent ----
    private val file: File get() = File(PathManager.DIR_FILES_PRIVATE, "plag_top_online.json")

    @Synchronized
    private fun readStore(): JSONObject = try {
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    } catch (e: Exception) {
        JSONObject()
    }

    @Synchronized
    private fun update(block: (JSONObject) -> Unit) {
        try {
            val json = readStore()
            block(json)
            file.parentFile?.mkdirs()
            file.writeText(json.toString())
        } catch (e: Exception) {
            Logger.warning(TAG, "Could not save the online file", e)
        }
    }

    private fun section(json: JSONObject, key: String): JSONObject =
        json.optJSONObject(key) ?: JSONObject().also { json.put(key, it) }

    private fun key(name: String) = name.trim().lowercase(Locale.ROOT)

    // ---- the proof of a password ----
    /** The proof of [password] for the nickname [name]: what is sent to the server instead of the password */
    fun proof(name: String, password: String): String {
        val spec = PBEKeySpec(password.toCharArray(), ("plag-top:" + key(name)).toByteArray(Charsets.UTF_8), PROOF_ROUNDS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
                .joinToString("") { "%02x".format(it) }
        } finally {
            spec.clearPassword()
        }
    }

    private fun storedProof(name: String): String? = readStore().optJSONObject("proofs")?.optString(key(name))?.takeIf { it.isNotEmpty() }

    // ---- server ----
    /** The address of the server (from `tokito-top.json`), or null while there is none */
    private suspend fun serverUrl(): String? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (cachedAt != 0L && now - cachedAt < CONFIG_TTL_MS) return@withContext cachedUrl
        try {
            client.newCall(createRequestBuilder(CONFIG_URL).header("Cache-Control", "no-cache").build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val text = response.body?.string()?.take(8 * 1024) ?: return@use null
                val url = JSONObject(text).optString("url").trim().trimEnd('/')
                //only secure addresses
                url.takeIf { it.startsWith("https://") && it.length > 12 }
            }.also {
                cachedUrl = it
                cachedAt = now
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warning(TAG, "Could not read tokito-top.json", e)
            cachedUrl
        }
    }

    /** @return the JSON that the server answered (with "_status" added), or null when there is no server or no internet */
    private suspend fun call(method: String, path: String, body: JSONObject? = null): JSONObject? = withContext(Dispatchers.IO) {
        val base = serverUrl() ?: return@withContext null
        try {
            val builder = createRequestBuilder(base + path)
            if (method == "POST") builder.post((body ?: JSONObject()).toString().toRequestBody(JSON_TYPE))
            client.newCall(builder.build()).execute().use { response ->
                val text = response.body?.string()?.take(512 * 1024).orEmpty()
                val json = runCatching { JSONObject(text) }.getOrDefault(JSONObject())
                json.put("_status", response.code)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.warning(TAG, "Request to the server failed: $path", e)
            null
        }
    }

    private fun typeOf(account: Account): String = when {
        account.isMicrosoftAccount() -> "microsoft"
        account.isTokiAuthAccount() -> "tokiauth"
        account.accountType == AccountType.LOCAL.tag -> "offline"
        else -> "other"
    }

    private fun JSONObject.ok() = optInt("_status") in 200..299

    /** Reads the Top from the server (only when the player accepted) */
    suspend fun refresh() {
        if (!enabled) {
            state.value = State.OFF
            return
        }
        state.value = State.LOADING
        if (serverUrl() == null) {
            state.value = State.NO_SERVER
            return
        }
        val answer = call("GET", "/v1/top")
        if (answer == null || !answer.ok()) {
            state.value = State.ERROR
            return
        }
        val list = answer.optJSONArray("players")
        val entries = ArrayList<Entry>()
        if (list != null) {
            for (i in 0 until list.length()) {
                val p = list.optJSONObject(i) ?: continue
                val name = p.optString("name")
                if (!NAME_RE.matches(name)) continue
                entries.add(Entry(name, p.optString("type"), p.optLong("seconds"), p.optInt("days")))
            }
        }
        players.value = entries
        state.value = State.OK
    }

    /**
     * Sends the time played of the accounts of this phone (at most once every 6 hours for each account, and only when
     * it grew by 5 minutes or more), and registers the passwords of the protected nicknames that the server does not know.
     */
    suspend fun reportIfDue(force: Boolean = false) {
        if (!enabled) return
        if (serverUrl() == null) return
        val now = System.currentTimeMillis()
        for (account in AccountsManager.accountsFlow.value) {
            val name = account.username
            if (!NAME_RE.matches(name)) continue
            val seconds = PlagPlayTime.secondsOf(account.uniqueUUID)
            if (seconds <= 0L) continue
            val sent = readStore().optJSONObject("sent")?.optJSONObject(account.uniqueUUID)
            val lastAt = sent?.optLong("t") ?: 0L
            val lastSeconds = sent?.optLong("s") ?: 0L
            val due = force || lastAt == 0L || (now - lastAt >= REPORT_EVERY_MS && seconds - lastSeconds >= MIN_GAIN_SECONDS)
            if (!due) continue
            val body = JSONObject()
                .put("name", name)
                .put("type", typeOf(account))
                .put("seconds", seconds)
                .put("days", PlagPlayTime.daysOf(account.uniqueUUID))
            storedProof(name)?.let { body.put("proof", it) }
            val answer = call("POST", "/v1/report", body) ?: return
            //accepted, or the nickname belongs to someone else / was sent a moment ago: it is not tried again for 6 hours
            if (answer.ok() || answer.optInt("_status") in listOf(403, 429)) {
                update { section(it, "sent").put(account.uniqueUUID, JSONObject().put("t", now).put("s", seconds)) }
            }
        }
    }

    /** Registers on the server the passwords of the nicknames of this device that it does not know yet (when the protection between devices is on) */
    suspend fun syncNicknameLocks() {
        if (!nickLockEnabled || serverUrl() == null) return
        val proofs = readStore().optJSONObject("proofs") ?: return
        val done = readStore().optJSONObject("claimed")
        for (name in proofs.keys().asSequence().toList()) {
            if (done?.optBoolean(name) == true) continue
            claimNow(name, proofs.optString(name))
        }
    }

    private suspend fun claimNow(lname: String, proof: String) {
        val original = AccountsManager.accountsFlow.value.firstOrNull { key(it.username) == lname }?.username ?: lname
        if (!NAME_RE.matches(original)) return
        val answer = call("POST", "/v1/claim", JSONObject().put("name", original).put("proof", proof)) ?: return
        when {
            answer.ok() -> update {
                section(it, "claimed").put(lname, true)
                section(it, "conflicts").remove(lname)
            }
            //the server already has another password for this nickname (set on another device)
            answer.optInt("_status") == 403 -> update {
                section(it, "conflicts").put(lname, true)
                section(it, "claimed").remove(lname)
            }
        }
    }

    // ---- protected nicknames ----
    /** True when the nickname has a password on the server (false when there is no server, no internet or the player did not accept) */
    suspend fun isClaimed(name: String): Boolean {
        if (!nickLockEnabled || !NAME_RE.matches(name)) return false
        val answer = call("GET", "/v1/claim?name=$name") ?: return false
        return answer.ok() && answer.optBoolean("claimed", false)
    }

    /** Checks the password of a nickname that is protected on the server */
    suspend fun verify(name: String, password: String): PlagOfflineLock.Check {
        val answer = withContext(Dispatchers.Default) { proof(name, password) }
            .let { call("POST", "/v1/verify", JSONObject().put("name", name).put("proof", it)) }
            ?: return PlagOfflineLock.Check.WRONG
        return when {
            answer.optInt("_status") == 429 -> PlagOfflineLock.Check.WAIT
            answer.ok() && answer.optBoolean("valid", false) -> PlagOfflineLock.Check.OK
            else -> PlagOfflineLock.Check.WRONG
        }
    }

    /** A password was set for the nickname: its proof is kept and, if the player accepted, the nickname is protected on the server too */
    fun onPasswordSet(name: String, password: String) {
        scope.launch {
            val proof = proof(name, password)
            update {
                section(it, "proofs").put(key(name), proof)
                section(it, "claimed").remove(key(name))
            }
            if (nickLockEnabled) claimNow(key(name), proof)
        }
    }

    /**
     * The right password of a nickname was typed: if this device has no proof of it yet (the password was set before the
     * server existed), the proof is made now, so the nickname can be registered on the server.
     */
    fun learnProof(name: String, password: String) {
        if (storedProof(name) != null) return
        scope.launch {
            val proof = proof(name, password)
            update { section(it, "proofs").put(key(name), proof) }
            runCatching { syncNicknameLocks() }
        }
    }

    /** The password was removed: the protection on the server is removed too (it needs the proof) */
    fun onPasswordRemoved(name: String) {
        val proof = storedProof(name) ?: return
        update {
            section(it, "proofs").remove(key(name))
            section(it, "claimed").remove(key(name))
            section(it, "conflicts").remove(key(name))
        }
        if (!nickLockEnabled) return
        scope.launch {
            call("POST", "/v1/unclaim", JSONObject().put("name", name).put("proof", proof))
        }
    }

    /** Reports in the background (when the launcher opens) */
    fun reportInBackground() {
        scope.launch {
            runCatching { syncNicknameLocks() }
            runCatching { reportIfDue() }
        }
    }
}
