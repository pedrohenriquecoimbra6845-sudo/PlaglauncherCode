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
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Minecraft Rust Edition", fontWeight = FontWeight.Black, fontSize = 14.sp)
            RustPlayButton()
            Text(
                "O motor Rust (Horizon Android, licença MIT) vem dentro do próprio Plag: o Jogar abre o jogo aqui, sem abrir outro app. " +
                    "Dentro dele você entra com Microsoft, Ely.by ou offline, e ele baixa os arquivos do Minecraft (texturas e sons) direto da Mojang na primeira vez.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Esta versão do motor roda o Minecraft 26.3. A 26.4.1 do Pojarush vem de um motor mais novo (Starling), cuja licença não deixa entrar num launcher com planos pagos.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            RustActionButton("Código do motor (MIT)") { openLink(RUST_ENGINE_SOURCE) }
        }
    }
    Text(
        "Versão escolhida: $gameVersion (filtra Texturas, Shaders e Mundos). Horizon Mods (.hmods) são do motor Horizon: o motor embutido ainda não carrega .hmods.",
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

/** Versão: the game version to choose and what the engine inside Plag understands */
@Composable
private fun RustVersionsTab(openLink: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RustVersionPicker()
        val context = androidx.compose.ui.platform.LocalContext.current
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Pastas do jogo (como no Pojarush)", fontWeight = FontWeight.Black, fontSize = 14.sp)
                rustFolderLines(context).forEach { Text(it, fontSize = 12.sp) }
                Text(
                    "Em cada pasta ficam saves, resourcepacks, shaderpacks, mods (.hmod, com config/), screenshots, logs e os arquivos horizon-*.txt.",
                    fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        RustPanelBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Motor Rust dentro do Plag", fontWeight = FontWeight.Black, fontSize = 14.sp)
                Text("Horizon Android v0.7.8, commit " + RUST_ENGINE_COMMIT.take(8) + ". Roda o Minecraft 26.3.", fontSize = 12.sp)
                RustActionButton("Código-fonte (MIT)") { openLink(RUST_ENGINE_SOURCE) }
            }
        }
    }
}
