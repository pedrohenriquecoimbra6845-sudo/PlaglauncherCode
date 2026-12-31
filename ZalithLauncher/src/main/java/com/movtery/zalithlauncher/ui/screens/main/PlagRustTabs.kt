/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import com.movtery.zalithlauncher.game.account.isAuthServerAccount
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.path.DOWNLOAD_OKHTTP_CLIENT
import com.movtery.zalithlauncher.path.createRequestBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.screens.content.FirstLoginMenu
import java.io.File

/** The address of Ely.by for the login of "authentication server" accounts (authlib-injector) */
private const val ELY_BY_AUTH_SERVER = "https://authserver.ely.by/api/authlib-injector"

/**
 * Contas of the Rust Edition: the same accounts of the launcher (Microsoft, offline and Ely.by). The login screens are the
 * ones of the launcher, so the buttons take the player to them and the account chosen there is the one used here.
 */
@Composable
internal fun RustAccounts(openAccounts: (FirstLoginMenu) -> Unit) {
    val context = LocalContext.current
    val account by AccountsManager.currentAccountFlow.collectAsState()
    var note by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Conta em uso", fontWeight = FontWeight.Black, fontSize = 14.sp)
                Text(account?.username ?: "Nenhuma conta ainda", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    when {
                        account == null -> "Entre com uma das contas abaixo."
                        account!!.isMicrosoftAccount() -> "Conta Microsoft"
                        account!!.isAuthServerAccount() -> "Conta de servidor de autenticação (Ely.by e parecidos)"
                        else -> "Conta offline"
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Entrar", fontWeight = FontWeight.Black, fontSize = 14.sp)
                Text(
                    "Os botões abrem a tela de contas do launcher (a mesma da Java Edition) e voltam para cá depois que você escolher. A conta vale para o personagem e a capa daqui; o login do servidor dentro do jogo o motor Rust pede por conta própria.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RustActionButton("Microsoft") { openAccounts(FirstLoginMenu.MICROSOFT) }
                    RustActionButton("Offline") {
                        note = "Na tela que abrir, escolha \"Offline\" (conta local) e digite o nome."
                        openAccounts(FirstLoginMenu.NORMAL)
                    }
                    RustActionButton("Ely.by") {
                        copyText(context, ELY_BY_AUTH_SERVER)
                        note = "Endereço do Ely.by copiado. Na tela que abrir, escolha o servidor de autenticação, cole o endereço e entre com a conta do Ely.by."
                        openAccounts(FirstLoginMenu.NORMAL)
                    }
                }
                note?.let { Text(it, fontSize = 11.sp) }
            }
        }
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ely.by", fontWeight = FontWeight.Black, fontSize = 13.sp)
                Text("Endereço do servidor: $ELY_BY_AUTH_SERVER", fontSize = 11.sp)
                RustActionButton("Copiar endereço") {
                    copyText(context, ELY_BY_AUTH_SERVER)
                    note = "Endereço copiado."
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String) {
    runCatching {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("Ely.by", text))
    }
}

// ---------------------------------------------------------------------------------------------- the config of the game

private fun rustBase(context: Context): File = File(context.getExternalFilesDir(null) ?: context.cacheDir, "plag-rust/horizon")

/** The game folder of a version, laid out like Pojarush: `horizon/game` (26.4.1) and `horizon/game-26.3` (26.3) */
private fun rustGameDir(context: Context, version: String): File =
    File(rustBase(context), if (version.startsWith("26.3")) "game-26.3" else "game").apply { mkdirs() }

/** One line per game folder for the Versão tab: where it is and whether it has files */
internal fun rustFolderLines(context: Context): List<String> =
    listOf("26.4.1" to "game", "26.3" to "game-26.3").map { (version, folder) ->
        val dir = File(rustBase(context), folder)
        val count = dir.list()?.size ?: 0
        "$version: horizon/$folder " + if (count == 0) "(vazia)" else "($count itens)"
    }

/** One of the settings files of the game ("key:value" in each line); the keys that are not known are kept as they are */
private class RustConfigFile(private val file: File) {
    val values = mutableStateMapOf<String, String>()

    init {
        runCatching {
            if (file.isFile) file.readLines().forEach { line ->
                val i = line.indexOf(':')
                if (i > 0) values[line.substring(0, i)] = line.substring(i + 1)
            }
        }
    }

    fun get(key: String, default: String) = values[key] ?: default

    fun set(key: String, value: String) {
        values[key] = value
        runCatching { file.writeText(values.entries.joinToString("\n") { it.key + ":" + it.value } + "\n") }
    }
}

@Composable
private fun rememberRustConfig(name: String): RustConfigFile {
    val context = LocalContext.current
    val version = AllSettings.plagRustVersion.state
    return remember(name, version) { RustConfigFile(File(rustGameDir(context, version), name)) }
}

@Composable
private fun ConfigSwitch(config: RustConfigFile, title: String, key: String, default: Boolean) {
    val on = config.get(key, default.toString()) == "true"
    SwitchRowPublic(title, on) { config.set(key, it.toString()) }
}

@Composable
private fun ConfigChoice(config: RustConfigFile, title: String, key: String, values: List<String>, default: String) {
    val current = config.get(key, default)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            values.forEach { v -> RustChip(v, current == v) { config.set(key, v) } }
        }
    }
}

@Composable
private fun SwitchRowPublic(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Text(title, fontSize = 12.sp, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(checked = checked, onCheckedChange = onChange)
    }
}

/**
 * The same configuration that the Pojarush / Horizon app has (graphics, controller and extras), saved in the same files with
 * the same keys. Plag does not start the Horizon engine by itself yet: the files are ready in the game folder of the Rust
 * Edition (shown below) to be copied to the game folder of the app that runs the game.
 */
@Composable
internal fun RustGameConfig() {
    val context = LocalContext.current
    val version = AllSettings.plagRustVersion.state
    val graphics = rememberRustConfig("horizon-graphics.txt")
    val controller = rememberRustConfig("horizon-controller.txt")
    val extras = rememberRustConfig("horizon-extras.txt")
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Gráficos (Horizon)", fontWeight = FontWeight.Black, fontSize = 14.sp)
            ConfigChoice(graphics, "Escala da resolução (%)", "resolutionScale", listOf("50", "60", "70", "80", "90", "100"), "80")
            ConfigChoice(graphics, "Threads de trabalho", "workers", listOf("2", "4", "6", "8"), "8")
            ConfigChoice(graphics, "Atualizações de chunk por quadro", "chunkUpdates", listOf("16", "32", "64", "96", "128"), "64")
            ConfigSwitch(graphics, "Céu", "sky", true)
            ConfigSwitch(graphics, "Neblina", "fog", false)
            ConfigSwitch(graphics, "Clima (chuva e neve)", "weather", false)
            ConfigSwitch(graphics, "Texturas animadas", "animatedTextures", true)
            ConfigSwitch(graphics, "Culling de cavernas", "caveCulling", true)
            ConfigSwitch(graphics, "Culling de entidades", "entityCulling", true)
            ConfigSwitch(graphics, "FXAA", "fxaa", false)
            ConfigSwitch(graphics, "TAA", "taa", false)
            ConfigSwitch(graphics, "HDR", "hdr", false)
            ConfigSwitch(graphics, "Modo bateria", "batteryMode", false)
        }
    }
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Controle (Horizon)", fontWeight = FontWeight.Black, fontSize = 14.sp)
            ConfigSwitch(controller, "Controle ligado", "enabled", true)
            ConfigSwitch(controller, "Vibração", "vibration", false)
            ConfigSwitch(controller, "Gatilhos adaptativos", "adaptiveTriggers", true)
            ConfigSwitch(controller, "Agachar alternando", "toggleSneak", true)
            ConfigChoice(controller, "Sensibilidade da câmera", "lookSensitivity", listOf("0.2", "0.3", "0.5", "0.7", "1.0"), "0.5")
            ConfigChoice(controller, "Zona morta do movimento", "moveDeadzone", listOf("0.05", "0.10", "0.15", "0.20", "0.30"), "0.15")
        }
    }
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Extras (Horizon)", fontWeight = FontWeight.Black, fontSize = 14.sp)
            ConfigSwitch(extras, "Brilho total (fullbright)", "fullbright", true)
            ConfigSwitch(extras, "Luzes dinâmicas", "dynamicLights", true)
            ConfigSwitch(extras, "Zoom", "zoom", false)
            ConfigChoice(extras, "Nível do zoom", "zoomLevel", listOf("2", "4", "6", "8", "10"), "4")
            ConfigSwitch(extras, "Mostrar FPS", "fps", false)
            ConfigSwitch(extras, "Mostrar FPS mínimos", "fpsLows", false)
            ConfigSwitch(extras, "Mostrar teclas", "keystrokes", false)
            ConfigSwitch(extras, "Minimapa", "minimap", false)
            ConfigSwitch(extras, "Reconectar sozinho", "autoReconnect", false)
            ConfigSwitch(extras, "Meu nome sobre a cabeça", "ownNameTag", true)
            ConfigSwitch(extras, "Mouse Tweaks", "mouseTweaks", false)
            ConfigSwitch(extras, "Presença no Discord", "discordPresence", true)
        }
    }
    Text(
        "Salvo em: " + File(rustGameDir(context, version), "horizon-*.txt").path +
            "\nSão os mesmos arquivos e chaves do Pojarush/Horizon. O motor que roda dentro do Plag (Horizon Android v0.7.8) tem as próprias opções dentro do jogo e guarda os dados dele sozinho; estes arquivos são os do Pojarush e valem para o app dele.",
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}


// ------------------------------------------------------------------------------------------------ Horizon Mods (.hmods)

/** The extensions of Horizon mods: `.hmod` (content and Rust source) and `.hnmod` (native), as the Pojarush page says; `.hmods` is accepted too */
private val MOD_EXTENSIONS = listOf(".hmod", ".hnmod", ".hmods")

private fun isModName(name: String) = MOD_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) && name.length > it.length }

private fun listHmods(dir: File): List<File> =
    (dir.listFiles { f -> f.isFile && isModName(f.name) } ?: emptyArray()).sortedBy { it.name.lowercase() }

/** A safe file name of a Horizon mod, or null when [raw] is not a mod name */
private fun cleanHmodsName(raw: String): String? {
    val base = raw.substringAfterLast('/').substringBefore('?').trim()
    val clean = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
    return if (!clean.startsWith(".") && isModName(clean)) clean else null
}

private fun importHmods(context: Context, uri: android.net.Uri, dir: File): String {
    val shown = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: ""
    val name = cleanHmodsName(shown) ?: return "Esse arquivo não é um mod do Horizon (o nome tem que terminar em .hmod ou .hnmod)."
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return "Não consegui abrir o arquivo."
        input.use { src -> File(dir, name).outputStream().use { out -> src.copyTo(out) } }
        "Instalado: $name"
    } catch (e: Exception) {
        "Não consegui copiar: ${e.message ?: "erro"}"
    }
}

private suspend fun downloadHmods(url: String, dir: File): String = withContext(Dispatchers.IO) {
    val link = url.trim()
    if (!link.startsWith("https://")) return@withContext "Use um link https:// direto para o arquivo .hmod ou .hnmod."
    val name = cleanHmodsName(link.substringBefore('#')) ?: return@withContext "O link tem que terminar em .hmod ou .hnmod."
    try {
        DOWNLOAD_OKHTTP_CLIENT.newCall(createRequestBuilder(link).build()).execute().use { r ->
            if (!r.isSuccessful) return@use "O site respondeu ${r.code}."
            val body = r.body ?: return@use "O site não mandou o arquivo."
            File(dir, name).outputStream().use { out -> body.byteStream().copyTo(out) }
            "Baixado: $name"
        }
    } catch (e: Exception) {
        "Não consegui baixar: ${e.message ?: "erro"}"
    }
}

/**
 * Horizon Mods: the mods of the Rust Edition are `.hmods` files. They are kept in the `mods` folder of the game folder of the
 * Rust Edition (the same `game/mods` of Pojarush / Horizon): added from a file of the phone or from a direct link, listed and removed here.
 */
@Composable
internal fun RustHmods() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = AllSettings.plagRustVersion.state
    val dir = remember(version) { File(rustGameDir(context, version), "mods").apply { mkdirs() } }
    var files by remember(dir) { mutableStateOf(listHmods(dir)) }
    var note by remember { mutableStateOf<String?>(null) }
    var link by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            note = importHmods(context, uri, dir)
            files = listHmods(dir)
        }
    }
    val shape = RoundedCornerShape(10.dp)
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Horizon Mods (.hmod)", fontWeight = FontWeight.Black, fontSize = 14.sp)
            Text(
                "Os mods do Horizon são arquivos .hmod (os nativos, .hnmod) e ficam na pasta mods da versão (horizon/game, ou horizon/game-26.3). Escolha um arquivo do celular ou cole o link direto de um mod para o Plag baixar. O motor embutido (v0.7.8) ainda não carrega mods .hmod; eles ficam guardados aqui para um motor mais novo.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            RustActionButton("Escolher arquivo .hmod") { picker.launch(arrayOf("*/*")) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (link.isEmpty()) Text("https://.../mod.hmods", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BasicTextField(
                    value = link,
                    onValueChange = { link = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            RustActionButton(if (busy) "Baixando..." else "Baixar do link") {
                if (!busy) {
                    busy = true
                    scope.launch {
                        note = downloadHmods(link, dir)
                        files = listHmods(dir)
                        busy = false
                    }
                }
            }
            note?.let { Text(it, fontSize = 11.sp) }
        }
    }
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Instalados (" + files.size + ")", fontWeight = FontWeight.Black, fontSize = 13.sp)
            if (files.isEmpty()) {
                Text("Nenhum mod ainda.", fontSize = 12.sp)
            } else files.forEach { f ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text(
                        f.name + "  (" + (f.length() / 1024) + " KB)",
                        fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    RustActionButton("Remover") {
                        f.delete()
                        files = listHmods(dir)
                    }
                }
            }
            Text("Pasta: " + dir.path, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
