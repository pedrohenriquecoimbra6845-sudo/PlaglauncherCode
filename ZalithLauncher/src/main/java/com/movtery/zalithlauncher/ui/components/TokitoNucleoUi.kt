package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionFolders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipFile

private const val NUCLEO_RELEASE = "https://github.com/pedrohenriquecoimbra6845-sudo/PlaglauncherCode/releases/download/nucleo-latest/"

private data class PlagModsTarget(val version: Version, val minecraft: String, val loader: String, val jar: String) {
    val label: String get() = "Minecraft " + minecraft + " · " + loader
}

/** Downloads Núcleo Plag directly into the selected instance. Its JAR is not bundled in the launcher APK. */
@Composable
fun TokitoPlagModsDialog(versions: List<Version>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val targets = remember(versions) { versions.mapNotNull(::plagModsTarget) }
    var selectedName by remember(targets) { mutableStateOf(targets.firstOrNull()?.version?.getVersionName()) }
    var busy by remember { mutableStateOf(false) }
    var installed by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val selected = targets.firstOrNull { it.version.getVersionName() == selectedName }

    com.movtery.zalithlauncher.ui.components.pixel.PixelTheme {
    AlertDialog(
        properties = androidx.compose.ui.window.DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = { if (!busy) onDismiss() },
        title = { com.movtery.zalithlauncher.ui.components.pixel.PlagDialogWindow(full = false); Text(stringResource(R.string.tokito_main_item_nucleo), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.plagmods_intro), style = MaterialTheme.typography.bodySmall)
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.plagmods_nucleo_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.plagmods_nucleo_description), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(stringResource(R.string.plagmods_select_version), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (targets.isEmpty()) {
                    Text(stringResource(R.string.plagmods_no_compatible), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                } else targets.forEach { target ->
                    val active = target.version.getVersionName() == selectedName
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .clickable(enabled = !busy) { selectedName = target.version.getVersionName(); error = null }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(active, enabled = !busy, onClick = { selectedName = target.version.getVersionName(); error = null })
                        Column(Modifier.weight(1f)) {
                            Text(target.version.getVersionName(), fontWeight = FontWeight.SemiBold)
                            Text(target.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (installed == target.version.getVersionName()) Text(stringResource(R.string.plagmods_installed), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Text(stringResource(R.string.plagmods_dependency_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (busy) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.plagmods_installing), style = MaterialTheme.typography.bodySmall)
                }
                error?.let { Text(stringResource(R.string.plagmods_error, it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(enabled = selected != null && !busy, onClick = {
                val target = selected ?: return@TextButton
                busy = true
                error = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { installNucleo(target) }
                        installed = target.version.getVersionName()
                    } catch (e: Exception) {
                        error = e.message ?: context.getString(R.string.generic_error)
                    } finally { busy = false }
                }
            }) {
                Text(if (selected != null && installed == selected.version.getVersionName()) stringResource(R.string.plagmods_reinstall) else stringResource(R.string.plagmods_install))
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.generic_close)) } }
    )
    }
}

private fun plagModsTarget(version: Version): PlagModsTarget? = runCatching {
    val jsonFile = File(version.getVersionPath(), version.getVersionName() + ".json")
    if (!jsonFile.isFile) return@runCatching null
    val json = JSONObject(jsonFile.readText())
    val info = listOf(json.optString("inheritsFrom"), json.optString("id"), version.getVersionName()).joinToString(" ").lowercase()
    val libs = json.optJSONArray("libraries")?.toString()?.lowercase().orEmpty()
    val fabric = libs.contains("fabric-loader")
    val forge = libs.contains("net.minecraftforge:forge") || libs.contains("forge")
    when {
        fabric && Regex("""(?<![0-9])26\.2(?![0-9])""").containsMatchIn(info) -> PlagModsTarget(version, "26.2", "Fabric", "plag-nucleo-fabric-26.2-0.1.0.jar")
        fabric && Regex("""(?<![0-9])1\.21\.11(?![0-9])""").containsMatchIn(info) -> PlagModsTarget(version, "1.21.11", "Fabric", "plag-nucleo-fabric-1.21.11-0.1.0.jar")
        forge && Regex("""(?<![0-9])1\.8\.9(?![0-9])""").containsMatchIn(info) -> PlagModsTarget(version, "1.8.9", "Forge", "plag-nucleo-forge-1.8.9-0.1.0.jar")
        else -> null
    }
}.getOrNull()

private fun installNucleo(target: PlagModsTarget) {
    val mods = VersionFolders.MOD.getDir(target.version.getGameDir())
    if (!mods.exists() && !mods.mkdirs()) throw IOException("Não foi possível criar a pasta mods.")
    val finalFile = File(mods, target.jar)
    val tempFile = File(mods, target.jar + ".part")
    tempFile.delete()
    val connection = URL(NUCLEO_RELEASE + target.jar).openConnection() as HttpURLConnection
    connection.connectTimeout = 20000
    connection.readTimeout = 60000
    connection.instanceFollowRedirects = true
    connection.setRequestProperty("User-Agent", "PlagLauncher")
    try {
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("Download indisponível (HTTP " + code + ").")
        connection.inputStream.use { input -> FileOutputStream(tempFile).use { output -> input.copyTo(output, 32768); output.fd.sync() } }
    } finally { connection.disconnect() }
    try {
        if (!tempFile.isFile || tempFile.length() < 10000L) throw IOException("O arquivo baixado está incompleto.")
        ZipFile(tempFile).use { jar ->
            val metaName = if (target.loader == "Fabric") "fabric.mod.json" else "mcmod.info"
            val entry = jar.getEntry(metaName) ?: throw IOException("O arquivo baixado não é um mod válido.")
            val meta = jar.getInputStream(entry).bufferedReader().use { it.readText() }
            if (!meta.contains(target.minecraft)) throw IOException("O mod não corresponde ao Minecraft " + target.minecraft + ".")
        }
        if (finalFile.exists() && !finalFile.delete()) throw IOException("Não foi possível substituir o Núcleo Plag anterior.")
        if (!tempFile.renameTo(finalFile)) throw IOException("Não foi possível instalar o arquivo na pasta mods.")
        mods.listFiles()?.filter { it.isFile && it.name.startsWith("plag-nucleo-") && it.name.endsWith(".jar") && it.name != finalFile.name }?.forEach { it.delete() }
    } catch (e: Exception) { tempFile.delete(); throw e }
}
