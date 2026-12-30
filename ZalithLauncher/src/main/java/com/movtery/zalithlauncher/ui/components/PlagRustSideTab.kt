/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Gold = Color(0xFFFFD54A)

/**
 * A tab on the right side of the home screen with a phrase on it. Only dragging it opens the panel "Rust em Ano Novo":
 * what is true about Rust in this version of the launcher. The panel is read from the real state, nothing is invented.
 */
@Composable
fun PlagRustSideTab(modifier: Modifier = Modifier) {
    if (!com.movtery.zalithlauncher.setting.AllSettings.plagRustSideTab.state) return
    //the Rust Edition is only for the administrator
    if (!com.movtery.zalithlauncher.tokito.PlagRelease.adminNow()) return
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val panelWidth = minOf(maxWidth * 0.8f, 360.dp)
        val panelPx = with(density) { panelWidth.toPx() }
        //how many pixels of the panel came out of the side: 0 is closed
        var out by remember { mutableFloatStateOf(0f) }
        var settling by remember { mutableStateOf<Job?>(null) }
        val open by remember { derivedStateOf { out > 2f } }

        fun settle(target: Float) {
            settling?.cancel()
            //released far enough: the tab opens the Rust Edition screen (a second home screen) and goes back to the side
            if (target > 0f) {
                com.movtery.zalithlauncher.ui.screens.main.PlagEdition.rust = true
                out = 0f
                return
            }
            settling = scope.launch {
                animate(initialValue = out, targetValue = target, animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f)) { value, _ ->
                    out = value
                }
            }
        }

        if (open) {
            //a dark veil behind the panel; touching it closes the panel
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = (out / panelPx).coerceIn(0f, 1f) * 0.5f }
                    .background(Color.Black)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { settle(0f) }
            )
        }
        val dragState = rememberDraggableState { delta -> out = (out - delta).coerceIn(0f, panelPx) }
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(0.9f)
                .graphicsLayer { translationX = panelPx - out }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = { settling?.cancel() },
                    onDragStopped = { velocity ->
                        settle(
                            when {
                                velocity < -900f -> panelPx
                                velocity > 900f -> 0f
                                out > panelPx * 0.4f -> panelPx
                                else -> 0f
                            }
                        )
                    }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RustHandle()
            RustPanel(open = open, width = panelWidth)
        }
    }
}

@Composable
private fun RustHandle() {
    val shape = RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp)
    Box(
        modifier = Modifier
            .width(30.dp)
            .height(200.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF24348C), Color(0xFF0B1038))))
            .border(2.dp, Gold, shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Arraste: Rust em Ano Novo",
            color = Color(0xFFFFE9A8),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .requiredWidth(190.dp)
                .rotate(90f)
        )
        //an arrow that points to the side where the panel comes from
        Canvas(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 9.dp)
                .size(10.dp)
        ) {
            val arrow = Path().apply {
                moveTo(0f, size.height / 2f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(arrow, Gold)
        }
    }
}

@Composable
private fun RustPanel(open: Boolean, width: Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B1038), Color(0xFF1B1F5C), Color(0xFF0B1038))))
            .border(2.dp, Gold)
    ) {
        if (!open) return@Box
        //the fireworks of the New Year behind the texts
        PlagFireworks(modifier = Modifier.fillMaxSize(), active = true, alpha = 0.6f)
        //is the Rust library of the Plag really inside the app? Ask the system, do not guess
        val linked by produceState<Boolean?>(initialValue = null) {
            value = withContext(Dispatchers.IO) { runCatching { System.loadLibrary("plag_core") }.isSuccess }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CartoonText(text = "Rust em Ano Novo", fontSize = 22.sp, color = Gold, outlineWidth = 9f)
            Text(
                text = "Minecraft Rust no Plag Launcher • meta da r0.2.7",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 11.sp
            )
            RustCard(
                title = "Minecraft Rust: baixar",
                body = "Clientes de Minecraft reescritos em Rust, sem Java, já existem. Para Android há o Torch Client: celular de 64 bits, Android 9 ou mais novo, entra em servidores 26.2, 26.1 e 1.21.11. Por enquanto o botão abre a página oficial dele no F-Droid. Baixar aqui dentro do Plag é a meta da r0.2.7.",
                badge = "r0.2.7",
                badgeOk = true
            )
            val uriHandler = LocalUriHandler.current
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFE09A1A))))
                    .border(3.dp, Color(0xFF140A28), RoundedCornerShape(12.dp))
                    .clickable { uriHandler.openUri("https://f-droid.org/en/packages/com.torchclient.game/") }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                CartoonText(text = "BAIXAR (F-DROID)", fontSize = 14.sp, outlineWidth = 6f)
            }
            RustCard(
                title = "Rust do Plag dentro do APK",
                body = if (linked == true) {
                    "A biblioteca plag_core foi encontrada e carregou."
                } else {
                    "A biblioteca plag_core não está no APK. O Rust do Plag (pasta rust/plag-core: pool de threads e contador de FPS rápido) está escrito no repositório, mas ainda não é compilado junto com o app."
                },
                badge = when (linked) {
                    null -> "..."
                    true -> "SIM"
                    false -> "AINDA NÃO"
                },
                badgeOk = linked == true
            )
            RustCard(
                title = "Rust que já roda no app",
                body = "PetLib: biblioteca em Rust, herdada do Zalith, usada no personagem 3D. É compilada com cargo-ndk e vai dentro do APK.",
                accent = Color(0xFF59D96B)
            )
            RustCard(
                title = "FPS e threads hoje",
                body = "A bolinha de FPS do jogo lê o contador nativo do jogo a cada 50 ms. Os trabalhadores de chunks ficam em 8. Nenhum ganho de FPS do Rust foi medido num celular até agora."
            )
            Text(
                text = "Solte a aba para abrir a tela Minecraft Rust Edition.",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun RustCard(
    title: String,
    body: String,
    accent: Color = Gold,
    badge: String? = null,
    badgeOk: Boolean = false
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.5.dp, accent.copy(alpha = 0.6f), shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f)
            )
            if (badge != null) {
                Text(
                    text = badge,
                    color = Color.Black,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (badgeOk) Color(0xFF59D96B) else Color(0xFFFF8A65))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Text(text = body, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
    }
}

/** The honest facts about Rust in this version, for the Rust Edition screen (read from the real state, nothing is invented) */
@Composable
fun RustFacts() {
    //is the Rust library of the Plag really inside the app? Ask the system, do not guess
    val linked by produceState<Boolean?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { runCatching { System.loadLibrary("plag_core") }.isSuccess }
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xE60B1038))
            .border(1.5.dp, Gold.copy(alpha = 0.6f), shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RustCard(
            title = "Rust do Plag dentro do APK",
            body = if (linked == true) {
                "A biblioteca plag_core foi encontrada e carregou."
            } else {
                "A biblioteca plag_core não está no APK. O Rust do Plag (pasta rust/plag-core) está escrito no repositório, mas ainda não é compilado junto com o app."
            },
            badge = when (linked) {
                null -> "..."
                true -> "SIM"
                false -> "AINDA NÃO"
            },
            badgeOk = linked == true
        )
        RustCard(
            title = "Rust que já roda no app",
            body = "PetLib: biblioteca em Rust, herdada do Zalith, usada no personagem 3D. É compilada com cargo-ndk e vai dentro do APK.",
            accent = Color(0xFF59D96B)
        )
        RustCard(
            title = "FPS e threads hoje",
            body = "A bolinha de FPS do jogo lê o contador nativo do jogo a cada 50 ms. Nenhum ganho de FPS do Rust foi medido num celular até agora."
        )
    }
}
