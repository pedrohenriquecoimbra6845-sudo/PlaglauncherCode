/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.path.DOWNLOAD_OKHTTP_CLIENT
import com.movtery.zalithlauncher.path.createRequestBuilder
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.components.CartoonText
import com.movtery.zalithlauncher.ui.components.PlagNewYearBanner
import com.movtery.zalithlauncher.ui.components.RustFacts
import com.movtery.zalithlauncher.ui.theme.launcherButtonShape
import com.movtery.zalithlauncher.ui.theme.plagButtonSurface
import com.movtery.zalithlauncher.ui.theme.tokitoPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Plag Launcher: the two editions of the home screen. "Java Edition" is the launcher as it always was; "Rust Edition" is
 * a second home screen (its own tabs: Início, Baixar, Ajustes, Versão) for Minecraft Rust Edition and Horizon.
 */
object PlagEdition {
    /** true while the Rust Edition screen is open (starts there only if the player chose it in Ajustes) */
    var rust by mutableStateOf(runCatching { AllSettings.plagRustStartHere.getValue() }.getOrDefault(false))

    /** The Rust Edition screen is on screen (only for the administrator: it is not released by the date) */
    @androidx.compose.runtime.Composable
    fun showing(): Boolean = rust && com.movtery.zalithlauncher.tokito.PlagRelease.adminNow()

    /** Centralized, state-only transition back to the original Java home. */
    fun returnToJava() {
        rust = false
    }
}

private const val TORCH_PAGE = "https://f-droid.org/en/packages/com.torchclient.game/"
private const val TORCH_API = "https://f-droid.org/api/v1/packages/com.torchclient.game"
private const val TORCH_APK_BASE = "https://f-droid.org/repo/com.torchclient.game_"
private const val HORIZON_PAGE = "https://github.com/Vasysik/horizon-android/releases"
private const val HORIZON_API = "https://api.github.com/repos/Vasysik/horizon-android/releases?per_page=6"

/**
 * The edition logo at the top left. Both edition logos are transparent PNG assets. Touching the logo changes edition.
 */
@Composable
fun PlagEditionBrand(modifier: Modifier = Modifier) {
    //a news of the r0.2.7: only after the countdown (or for the administrator)
    if (!com.movtery.zalithlauncher.tokito.PlagRelease.openNow()) return
    val context = LocalContext.current
    //only the administrator can change the edition (the Rust Edition is not released to the others)
    val admin = com.movtery.zalithlauncher.tokito.PlagRelease.adminNow()
    // Decode the Java logo as a Bitmap directly. Compose painterResource() was crashing
    // on some Android 16 builds while converting this resource to BitmapDrawable.
    // Keep the logo optional so a bad resource can never take down the whole launcher.
    val javaLogo: Bitmap? = remember(context) {
        runCatching {
            context.resources.openRawResource(R.drawable.plag_java_edition_logo).use { input ->
                BitmapFactory.decodeStream(input)
            }
        }.getOrNull()
    }

    Box(
        modifier = modifier
            .height(if (PlagEdition.rust) 38.dp else 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = admin) {
                PlagEdition.rust = !PlagEdition.rust
            },
        contentAlignment = Alignment.CenterStart
    ) {
        if (PlagEdition.rust) {
            Image(
                painter = painterResource(R.drawable.plag_logo_rust_edition),
                contentDescription = "Minecraft Rust Edition",
                modifier = Modifier.fillMaxHeight(),
                contentScale = ContentScale.FillHeight
            )
        } else if (javaLogo != null) {
            Image(
                bitmap = javaLogo.asImageBitmap(),
                contentDescription = "Minecraft Java Edition",
                modifier = Modifier.fillMaxHeight().width(192.dp),
                contentScale = ContentScale.Fit
            )
        } else {
            Column(
                modifier = Modifier.width(192.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "MINECRAFT",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "JAVA EDITION",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private enum class RustTab(val label: String, val icon: Int) {
    HOME("Início", R.drawable.ic_home_filled),
    DOWNLOAD("Baixar", R.drawable.ic_download_2_filled),
    SETTINGS("Ajustes", R.drawable.ic_settings_filled),
    VERSIONS("Versão", R.drawable.ic_sports_esports_filled)
}

/** The whole Rust Edition screen: the rail on top (logo at the left corner) and the tab that is open */
@Composable
fun PlagRustEditionScreen(modifier: Modifier = Modifier, openLink: (String) -> Unit) {
    var tab by remember { mutableStateOf(RustTab.HOME) }
    //the system back button leaves the Rust Edition (back to Java Edition)
    BackHandler(enabled = PlagEdition.showing()) {
        if (tab != RustTab.HOME) tab = RustTab.HOME else PlagEdition.returnToJava()
    }
    val panelShape = RoundedCornerShape(AllSettings.launcherStyle.state.panelCornerDp.dp)
    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Spacer(Modifier.width(50.dp))
            PlagEditionBrand()
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .clip(panelShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f), panelShape)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RustTab.entries.forEach { RustRailEntry(it.label, it.icon, tab == it) { tab = it } }
                RustRailEntry("Java Edition", R.drawable.ic_java, false) { PlagEdition.returnToJava() }
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                RustTab.HOME -> RustHome(openLink, onDownload = { tab = RustTab.DOWNLOAD })
                RustTab.DOWNLOAD -> RustDownload(openLink)
                RustTab.SETTINGS -> RustSettings()
                RustTab.VERSIONS -> RustVersionsTab(openLink)
            }
        }
    }
}

@Composable
private fun RustRailEntry(label: String, icon: Int, active: Boolean, onClick: () -> Unit) {
    val shape = launcherButtonShape(MaterialTheme.shapes.small)
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
            .border(1.dp, if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(modifier = Modifier.size(17.dp), painter = painterResource(icon), contentDescription = null, tint = tint)
        Text(label, fontSize = 10.sp, maxLines = 1, color = tint, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun RustPanelBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(AllSettings.launcherStyle.state.panelCornerDp.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f), shape)
            .padding(12.dp)
    ) { content() }
}

@Composable
internal fun RustActionButton(label: String, onClick: () -> Unit) {
    val shape = launcherButtonShape(MaterialTheme.shapes.small)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            .plagButtonSurface(shape = shape, selected = true)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
    }
}

/** Início: the countdown, the two projects and, at the side, the picture of Minecraft Rust Edition */
@Composable
private fun RustHome(openLink: (String) -> Unit, onDownload: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlagNewYearBanner(active = true)
            RustPanelBox(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Minecraft Rust Edition", fontWeight = FontWeight.Black, fontSize = 15.sp)
                    RustPlayButton(onNeedDownload = onDownload)
                    Text(
                        "Cliente de Minecraft escrito em Rust, sem Java. No Android o Torch Client é o que existe: celular de 64 bits, Android 9 ou mais novo. O botão leva ao Baixar, que baixa o APK do F-Droid aqui dentro e abre o instalador.",
                        fontSize = 12.sp
                    )
                    RustActionButton("Baixar aqui", onDownload)
                }
            }
            RustPanelBox(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Horizon", fontWeight = FontWeight.Black, fontSize = 15.sp)
                    Text("Horizon Android, launcher de Minecraft de Vasysik. Os APKs ficam nas versões do GitHub dele.", fontSize = 12.sp)
                    RustActionButton("Baixar aqui", onDownload)
                }
            }
            RustActionButton("Rust em Ano Novo: tudo para baixar", onDownload)
            RustFacts()
        }
        //the character in the middle, with auras around it
        PlagRustCharacter(Modifier.width(210.dp).fillMaxHeight())
        Column(
            modifier = Modifier.width(250.dp).fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.plag_logo_rust_edition),
                contentDescription = "Minecraft Rust Edition",
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.FillWidth
            )
        }
    }
}

/** Baixar: "Rust em Ano Novo": the game version (26.3 / 26.4), the game downloads and the content from Modrinth */
@Composable
private fun RustDownload(openLink: (String) -> Unit) {
    var section by remember { mutableStateOf(RustSection.GAME) }
    val gameVersion = AllSettings.plagRustVersion.state
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CartoonText(text = "Rust em Ano Novo", fontSize = 24.sp, color = androidx.compose.ui.graphics.Color(0xFFFFD54A), outlineWidth = 9f)
        Text("Minecraft Rust Edition e o Horizon", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RustVersionPicker()
        RustSectionRow(section) { section = it }
        when (section) {
            RustSection.GAME -> RustGameDownloads(gameVersion, openLink)
            RustSection.WORLDS -> RustWorlds(openLink)
            else -> RustModrinthList(section, gameVersion, openLink)
        }
    }
}

@Composable
private fun RustGameDownloads(gameVersion: String, openLink: (String) -> Unit) {
    val versions by rememberRustVersions()
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Minecraft Rust Edition (Torch Client)", fontWeight = FontWeight.Black, fontSize = 14.sp)
            Text("Versão no F-Droid: " + (versions?.torch?.firstOrNull()?.title ?: versions?.let { "não consegui ler agora" } ?: "carregando..."), fontSize = 12.sp)
            RustPlayButton(onNeedDownload = null)
            Text("Android 9+, 64 bits. O APK vem direto do F-Droid, assinado por ele; o Android confere a assinatura ao instalar.", fontSize = 12.sp)
            val torch = versions?.torch?.firstOrNull()
            RustApkDownload("Baixar e instalar", torch?.downloadUrl, "torch-client-" + (torch?.title ?: "f-droid"))
            RustActionButton("Página no F-Droid") { openLink(TORCH_PAGE) }
        }
    }
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Horizon", fontWeight = FontWeight.Black, fontSize = 14.sp)
            val latest = versions?.horizon?.firstOrNull()
            Text("Última versão: " + (latest?.title ?: versions?.let { "não consegui ler agora" } ?: "carregando..."), fontSize = 12.sp)
            RustApkDownload("Baixar e instalar", latest?.downloadUrl, "horizon-" + (latest?.title ?: "github"))
            RustActionButton("Todas as versões") { openLink(HORIZON_PAGE) }
        }
    }
    Text(
        "A versão $gameVersion filtra Texturas, Horizon Mods, Shaders e Mundos. O jogo em si (Torch Client e Horizon) tem as versões que o F-Droid e o GitHub publicam. O APK baixa dentro do Plag e abre o instalador do Android (na primeira vez ele pede para permitir instalar apps).",
        fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SwitchRow(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(summary, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Ajustes of the Rust Edition (the two that are real: where the launcher starts and the tab on the side of the Java home) */
@Composable
private fun RustSettings() {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchRow(
                    "Abrir direto na Rust Edition",
                    "Quando ligado, o launcher abre nesta tela em vez da Java Edition.",
                    AllSettings.plagRustStartHere.state
                ) { AllSettings.plagRustStartHere.save(it) }
                SwitchRow(
                    "Aba \"Arraste: Rust em Ano Novo\"",
                    "A aba na lateral direita do Início da Java Edition que abre esta tela.",
                    AllSettings.plagRustSideTab.state
                ) { AllSettings.plagRustSideTab.save(it) }
            }
        }
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tema, fontes e sons seguem os Ajustes da Java Edition.", fontSize = 12.sp)
                RustActionButton("Voltar para a Java Edition") { PlagEdition.rust = false }
            }
        }
    }
}

private data class RustVersion(val title: String, val subtitle: String, val link: String?, val downloadUrl: String?)
private data class RustVersions(val torch: List<RustVersion>, val horizon: List<RustVersion>)

/** Reads the versions from F-Droid (Torch Client) and from GitHub (Horizon). Null while loading; empty lists if it fails */
@Composable
private fun rememberRustVersions() = produceState<RustVersions?>(initialValue = null) {
    value = withContext(Dispatchers.IO) {
        fun get(url: String): String? = runCatching {
            DOWNLOAD_OKHTTP_CLIENT.newCall(createRequestBuilder(url).build()).execute().use { r ->
                if (r.isSuccessful) r.body?.string() else null
            }
        }.getOrNull()
        val torch = runCatching {
            val root = JSONObject(get(TORCH_API) ?: error("no data"))
            val arr = root.getJSONArray("packages")
            val suggested = root.optLong("suggestedVersionCode", -1L)
            (0 until minOf(arr.length(), 6)).map {
                val o = arr.getJSONObject(it)
                val code = o.optLong("versionCode")
                //the APK of every version of F-Droid is at /repo/<package>_<versionCode>.apk
                RustVersion("${o.optString("versionName")} ($code)", "F-Droid", TORCH_PAGE, TORCH_APK_BASE + code + ".apk") to code
            }.sortedByDescending { (_, code) -> code == suggested }.map { (v, _) -> v }
        }.getOrDefault(emptyList())
        val horizon = runCatching {
            val arr = JSONArray(get(HORIZON_API) ?: error("no data"))
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                val assets = o.optJSONArray("assets")
                var apk: String? = null
                if (assets != null) for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk", ignoreCase = true)) { apk = a.optString("browser_download_url"); break }
                }
                val name = o.optString("name").ifBlank { o.optString("tag_name") }
                val pre = if (o.optBoolean("prerelease")) " • pré-lançamento" else ""
                RustVersion(name, o.optString("published_at").take(10) + pre, o.optString("html_url"), apk)
            }
        }.getOrDefault(emptyList())
        RustVersions(torch, horizon)
    }
}

/** Versão: what exists for Minecraft Rust Edition (Torch Client) and Horizon, read from the internet now */
@Composable
private fun RustVersionsTab(openLink: (String) -> Unit) {
    val versions by rememberRustVersions()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RustVersionGroup("Minecraft Rust Edition (Torch Client)", versions?.torch, openLink)
        RustVersionGroup("Horizon", versions?.horizon, openLink)
        Text(
            "Lista lida agora do F-Droid e do GitHub. Sem internet ela fica vazia.",
            fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RustVersionGroup(title: String, list: List<RustVersion>?, openLink: (String) -> Unit) {
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, fontWeight = FontWeight.Black, fontSize = 14.sp)
            when {
                list == null -> Text("Carregando...", fontSize = 12.sp)
                list.isEmpty() -> Text("Não consegui ler as versões agora.", fontSize = 12.sp)
                else -> list.forEach { v ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = v.link != null) { v.link?.let(openLink) },
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(v.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(v.subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
