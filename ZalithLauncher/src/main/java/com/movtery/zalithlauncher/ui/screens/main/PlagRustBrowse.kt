/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.screens.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.path.DOWNLOAD_OKHTTP_CLIENT
import com.movtery.zalithlauncher.path.createRequestBuilder
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.theme.launcherButtonShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Plag Launcher (Rust Edition, administrator only): the content of the "Baixar" tab. The player picks the game version
 * (26.3 or 26.4, the newest) and the content is looked up on Modrinth for that version: textures, mods (for Horizon),
 * shaders. Modrinth has no worlds, so "Mundos" opens the two big sites of worlds.
 */
internal val RUST_VERSIONS = listOf("26.3", "26.4")

internal enum class RustSection(val label: String, val modrinthType: String?) {
    GAME("Jogo", null),
    TEXTURES("Texturas", "resourcepack"),
    MODS("Horizon Mods", "mod"),
    SHADERS("Shaders", "shader"),
    WORLDS("Mundos", null)
}

private const val WORLDS_CURSEFORGE = "https://www.curseforge.com/minecraft/worlds"
private const val WORLDS_PLANETMC = "https://www.planetminecraft.com/projects/?share=world_map"

/** The two game versions to choose from; the choice is kept in the settings */
@Composable
internal fun RustVersionPicker(modifier: Modifier = Modifier) {
    val chosen = AllSettings.plagRustVersion.state
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Versão:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        RUST_VERSIONS.forEach { v ->
            RustChip(
                label = if (v == RUST_VERSIONS.last()) "$v (26.4.1, mais atualizada)" else v,
                selected = chosen == v
            ) { AllSettings.plagRustVersion.save(v) }
        }
    }
}

@Composable
internal fun RustChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = launcherButtonShape(MaterialTheme.shapes.small)
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 11.sp, maxLines = 1, color = tint, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

/** The row of sections (Jogo, Texturas, Horizon Mods, Shaders, Mundos) */
@Composable
internal fun RustSectionRow(current: RustSection, onPick: (RustSection) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RustSection.entries.forEach { RustChip(it.label, current == it) { onPick(it) } }
    }
}

private class ModrinthHit(val title: String, val description: String, val author: String, val downloads: Long, val url: String)

/** [hits] is empty with [failed] = false when nothing matched; [failed] = true when the internet or Modrinth did not answer */
private class ModrinthResult(val hits: List<ModrinthHit>, val failed: Boolean)

private fun fetchModrinth(type: String, gameVersion: String, query: String): ModrinthResult = try {
    val facets = "[[\"project_type:$type\"],[\"versions:$gameVersion\"]]"
    val index = if (query.isBlank()) "downloads" else "relevance"
    var url = "https://api.modrinth.com/v2/search?limit=20&index=$index&facets=" + URLEncoder.encode(facets, "UTF-8")
    if (query.isNotBlank()) url += "&query=" + URLEncoder.encode(query.trim(), "UTF-8")
    val body = DOWNLOAD_OKHTTP_CLIENT.newCall(createRequestBuilder(url).build()).execute().use { r ->
        if (r.isSuccessful) r.body?.string() else null
    }
    if (body == null) {
        ModrinthResult(emptyList(), true)
    } else {
        val arr = JSONObject(body).getJSONArray("hits")
        val hits = (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            ModrinthHit(
                title = o.optString("title"),
                description = o.optString("description"),
                author = o.optString("author"),
                downloads = o.optLong("downloads"),
                url = "https://modrinth.com/" + o.optString("project_type", type) + "/" + o.optString("slug")
            )
        }
        ModrinthResult(hits, false)
    }
} catch (_: Exception) {
    ModrinthResult(emptyList(), true)
}

/** Search box + the list that Modrinth gives for the section and the game version */
@Composable
internal fun RustModrinthList(section: RustSection, gameVersion: String, openLink: (String) -> Unit) {
    val type = section.modrinthType ?: return
    var typed by remember(section) { mutableStateOf("") }
    var submitted by remember(section) { mutableStateOf("") }
    val result by produceState<ModrinthResult?>(initialValue = null, type, gameVersion, submitted) {
        value = null
        value = withContext(Dispatchers.IO) { fetchModrinth(type, gameVersion, submitted) }
    }
    val shape = RoundedCornerShape(10.dp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            if (typed.isEmpty()) {
                Text("Buscar em ${section.label}...", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BasicTextField(
                value = typed,
                onValueChange = { typed = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submitted = typed }),
                modifier = Modifier.fillMaxWidth()
            )
        }
        RustActionButton("Buscar") { submitted = typed }
    }
    val r = result
    when {
        r == null -> Text("Carregando do Modrinth...", fontSize = 12.sp)
        r.failed -> Text("Não consegui falar com o Modrinth agora. Confira a internet e tente de novo.", fontSize = 12.sp)
        r.hits.isEmpty() -> Text(
            "O Modrinth ainda não tem ${section.label.lowercase()} marcados para a versão $gameVersion" +
                (if (submitted.isNotBlank()) " com essa busca" else "") + ". Tente a outra versão.",
            fontSize = 12.sp
        )
        else -> r.hits.forEach { h ->
            RustPanelBox(Modifier.fillMaxWidth().clickable { openLink(h.url) }) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(h.title, fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${h.author} • ${compactCount(h.downloads)} downloads",
                        fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                    Text(h.description, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    Text(
        "Dados do Modrinth (modrinth.com) para a versão $gameVersion. Tocar abre a página do projeto no navegador.",
        fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

private fun compactCount(n: Long): String = when {
    n >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", n / 1_000_000.0)
    n >= 1_000 -> String.format(java.util.Locale.US, "%.1fk", n / 1_000.0)
    else -> n.toString()
}

/** Mundos: Modrinth has no worlds, so the two sites that do */
@Composable
internal fun RustWorlds(openLink: (String) -> Unit) {
    RustPanelBox(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Mundos", fontWeight = FontWeight.Black, fontSize = 14.sp)
            Text(
                "O Modrinth não tem mundos, por isso a lista aqui são links para os sites de mundos. Baixe o ZIP e coloque na pasta saves do jogo.",
                fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RustActionButton("CurseForge") { openLink(WORLDS_CURSEFORGE) }
                RustActionButton("Planet Minecraft") { openLink(WORLDS_PLANETMC) }
            }
        }
    }
}
