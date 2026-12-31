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
import com.movtery.zalithlauncher.ui.components.PlagFireworks
import com.movtery.zalithlauncher.game.account.AccountsManager
import androidx.compose.runtime.collectAsState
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

private const val ENGINE_PAGE = "https://github.com/starling-client/starling/releases"
private const val ENGINE_API = "https://api.github.com/repos/starling-client/starling/releases?per_page=6"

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
    ACCOUNT("Contas", R.drawable.ic_person_filled),
    SETTINGS("Ajustes", R.drawable.ic_settings_filled),
    VERSIONS("Versão", R.drawable.ic_sports_esports_filled)
}

/** The whole Rust Edition screen: the rail on top (logo at the left corner) and the tab that is open */
@Composable
fun PlagRustEditionScreen(
    modifier: Modifier = Modifier,
    openLink: (String) -> Unit,
    openAccounts: (com.movtery.zalithlauncher.ui.screens.content.FirstLoginMenu) -> Unit = {}
) {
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
                RustTab.HOME -> RustHome(openLink, onDownload = { tab = RustTab.DOWNLOAD }, onAccounts = { tab = RustTab.ACCOUNT })
                RustTab.DOWNLOAD -> RustDownload(openLink)
                RustTab.ACCOUNT -> RustAccounts(openAccounts)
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

/** Início: same as the Java home (fireworks, countdown, cards), with the character in the middle and the Rust logo at the side */
@Composable
private fun RustHome(openLink: (String) -> Unit, onDownload: () -> Unit, onAccounts: () -> Unit) {
    val account by AccountsManager.currentAccountFlow.collectAsState()
    Box(modifier = Modifier.fillMaxSize()) {
        PlagFireworks(modifier = Modifier.fillMaxSize(), active = true, alpha = 0.55f)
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
                            "Minecraft escrito em Rust, sem Java. Versão do jogo: " + AllSettings.plagRustVersion.state +
                                ". Celular de 64 bits, Android 9 ou mais novo.",
                            fontSize = 12.sp
                        )
                    }
                }
                RustPanelBox(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Conta", fontWeight = FontWeight.Black, fontSize = 15.sp)
                        Text(account?.username ?: "Nenhuma conta ainda", fontSize = 12.sp)
                        RustActionButton("Contas: Microsoft, Offline, Ely.by", onAccounts)
                    }
                }
                RustActionButton("Rust em Ano Novo: baixar", onDownload)
                RustFacts()
            }
            //the character in the middle, with lights coming from below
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
}

/** Baixar: like the Java "Baixar": the sections on the left, the list in the middle and the Rust Edition picture at the side */
@Composable
private fun RustDownload(openLink: (String) -> Unit) {
    var section by remember { mutableStateOf(RustSection.GAME) }
    val gameVersion = AllSettings.plagRustVersion.state
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.width(118.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RustSection.entries.forEach { RustChip(it.label, section == it) { section = it } }
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CartoonText(text = "Rust em Ano Novo", fontSize = 24.sp, color = androidx.compose.ui.graphics.Color(0xFFFFD54A), outlineWidth = 9f)
            RustVersionPicker()
            when (section) {
                RustSection.GAME -> RustGameDownloads(gameVersion, openLink)
                RustSection.MODS -> RustHmods()
                RustSection.WORLDS -> RustWorlds(openLink)
                else -> RustModrinthList(section, gameVersion, openLink)
            }
        }
        Column(
            modifier = Modifier.width(190.dp).fillMaxHeight(),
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

@Composable
private fun RustGameDownloads(gameVersion: String, openLink: (String) -> Unit) {
    val versions by rememberRustVersions()
    //the newest release that has the APK for 64-bit phones
    val latest = versions?.firstOrNull { it.downloadUrl != null }
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Minecraft Rust Edition", fontWeight = FontWeight.Black, fontSize = 14.sp)
            Text(
                "Versão do jogo: $gameVersion • app: " + (latest?.title ?: versions?.let { "não consegui ler agora" } ?: "carregando..."),
                fontSize = 12.sp
            )
            RustPlayButton(onNeedDownload = null)
            RustApkDownload("Baixar Minecraft Rust Edition", latest?.downloadUrl, "minecraft-rust-edition-" + (latest?.title ?: "arm64"))
            RustActionButton("Todas as versões") { openLink(ENGINE_PAGE) }
            Text(
                "O APK baixa aqui dentro, direto do GitHub do projeto (Starling, o motor Rust do Horizon), e abre o instalador do Android. Na primeira vez o Android pede para permitir instalar apps do Plag. O Android confere a assinatura do APK.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Text(
        "A versão $gameVersion filtra Texturas, Shaders e Mundos. Horizon Mods são arquivos .hmods.",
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
        RustGameConfig()
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tema, fontes e sons seguem os Ajustes da Java Edition.", fontSize = 12.sp)
                RustActionButton("Voltar para a Java Edition") { PlagEdition.rust = false }
            }
        }
    }
}

private data class RustVersion(val title: String, val subtitle: String, val link: String?, val downloadUrl: String?)

/** The releases of the Rust engine app on GitHub. Null while loading; an empty list if it fails */
@Composable
private fun rememberRustVersions() = produceState<List<RustVersion>?>(initialValue = null) {
    value = withContext(Dispatchers.IO) {
        runCatching {
            val body = DOWNLOAD_OKHTTP_CLIENT.newCall(createRequestBuilder(ENGINE_API).build()).execute().use { r ->
                if (r.isSuccessful) r.body?.string() else null
            } ?: error("no data")
            val arr = JSONArray(body)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                val assets = o.optJSONArray("assets")
                var apk: String? = null
                if (assets != null) for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    //one APK per architecture: the one for 64-bit phones ends in arm64-v8a.apk
                    if (a.optString("name").endsWith("arm64-v8a.apk", ignoreCase = true)) { apk = a.optString("browser_download_url"); break }
                }
                val name = o.optString("name").ifBlank { o.optString("tag_name") }
                val pre = if (o.optBoolean("prerelease")) " • pré-lançamento" else ""
                RustVersion(name, o.optString("published_at").take(10) + pre, o.optString("html_url"), apk)
            }
        }.getOrDefault(emptyList())
    }
}

/** Versão: the game version to choose and the app versions that exist, read from the internet now */
@Composable
private fun RustVersionsTab(openLink: (String) -> Unit) {
    val versions by rememberRustVersions()
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RustVersionPicker()
        RustVersionGroup("Minecraft Rust Edition", versions, openLink)
        Text(
            "Lista lida agora do GitHub. Sem internet ela fica vazia.",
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
