/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.tokito.TokitoSystemInfo
import com.movtery.zalithlauncher.ui.components.rememberDrawClock
import com.movtery.zalithlauncher.ui.screens.game.elements.LoadingSkinWalker
import com.movtery.zalithlauncher.ui.screens.game.elements.rememberLoadingSkin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sin

/**
 * Plag Launcher (Rust Edition home): the character of the current account in the middle. A finger that slides over it
 * turns it around (turn it to its back to see the cape of the account, if it has one), and lights come up from the
 * ground behind it. It is drawn with the Canvas (no OpenGL), and the clock is only read while drawing, so the rest of the
 * screen does not recompose at every frame.
 */
@Composable
internal fun PlagRustCharacter(modifier: Modifier = Modifier) {
    val account by AccountsManager.currentAccountFlow.collectAsState()
    val player = remember(account) { account?.let { runCatching { TokitoSystemInfo.player(it) }.getOrNull() } }
    val skin = rememberLoadingSkin(player?.skinPath, player?.slimHint)
    val capeFile = remember(account) { account?.getCapeFile()?.takeIf { it.isFile && it.length() > 0 } }
    val cape by produceState<ImageBitmap?>(initialValue = null, capeFile, capeFile?.lastModified()) {
        value = capeFile?.let { f ->
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    val clock = rememberDrawClock()
    //the angle the player gave with the finger (radians; 0 = looking at the viewer, 3.14 = the back)
    var angle by remember { mutableStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    val second = MaterialTheme.colorScheme.tertiary
    val third = MaterialTheme.colorScheme.secondary

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false }
                    ) { change, drag ->
                        change.consume()
                        angle += drag.x / 80f
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) { drawLightsFromBelow(clock.longValue, primary, second, third) }
            LoadingSkinWalker(
                skin = skin,
                clock = clock,
                modifier = Modifier.fillMaxSize().padding(vertical = 10.dp),
                turn = { angle + if (dragging) 0f else sin(clock.longValue / 1600f) * 0.1f },
                stride = 0f,
                wave = false,
                cape = cape
            )
        }
        Text(
            text = player?.name ?: account?.username ?: "",
            modifier = Modifier.fillMaxWidth(),
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (capeFile != null) "Arraste para girar e ver a capa" else "Arraste para girar (sem capa nesta conta)",
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

/** Lights that come up from the ground: a glow on the floor, columns of light that breathe and sparks that rise */
private fun DrawScope.drawLightsFromBelow(ms: Long, c1: Color, c2: Color, c3: Color) {
    if (size.width <= 0f || size.height <= 0f) return
    val t = ms / 1000f
    val colors = listOf(c1, c2, c3)
    val groundY = size.height * 0.93f
    val cx = size.width / 2f

    //the glow on the floor (a flat ellipse)
    val glowR = size.width * 0.6f
    withTransform({ scale(scaleX = 1f, scaleY = 0.26f, pivot = Offset(cx, groundY)) }) {
        drawCircle(
            brush = Brush.radialGradient(listOf(c1.copy(alpha = 0.6f), c2.copy(alpha = 0.2f), Color.Transparent), center = Offset(cx, groundY), radius = glowR),
            radius = glowR,
            center = Offset(cx, groundY)
        )
    }

    //columns of light: they go up from the floor and fade before the top
    val beams = 9
    for (i in 0 until beams) {
        val f = i / (beams - 1f)
        val bx = cx + (f - 0.5f) * size.width * 0.92f + sin(t * 0.9f + i * 1.7f) * size.width * 0.025f
        val pulse = 0.55f + 0.45f * sin(t * 1.7f + i * 0.9f)
        val height = groundY * (0.5f + 0.4f * pulse)
        val c = colors[i % 3]
        val wide = size.width * (0.07f + 0.03f * (i % 3))
        val brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, c.copy(alpha = 0.08f + 0.14f * pulse), c.copy(alpha = 0.3f + 0.3f * pulse)),
            startY = groundY - height,
            endY = groundY
        )
        drawRect(brush = brush, topLeft = Offset(bx - wide / 2f, groundY - height), size = Size(wide, height))
        val bright = Brush.verticalGradient(
            colors = listOf(Color.Transparent, c.copy(alpha = 0.25f * pulse), c.copy(alpha = 0.8f * pulse)),
            startY = groundY - height * 0.8f,
            endY = groundY
        )
        drawRect(brush = bright, topLeft = Offset(bx - wide / 6f, groundY - height * 0.8f), size = Size(wide / 3f, height * 0.8f))
    }

    //sparks that come up from the floor
    val sparks = 28
    for (i in 0 until sparks) {
        val life = ((t * 0.22f) + i / sparks.toFloat() + (i % 5) * 0.07f) % 1f
        val x = cx + sin(i * 12.9898f) * size.width * 0.46f + sin(t * 1.4f + i) * 6.dp.toPx()
        val y = groundY - life * groundY * 0.95f
        val fade = (1f - life) * minOf(1f, life * 6f)
        val c = colors[i % 3]
        drawCircle(c.copy(alpha = 0.25f * fade), radius = (3.2f + 2f * (1f - life)).dp.toPx(), center = Offset(x, y))
        drawCircle(c.copy(alpha = 0.95f * fade), radius = (1.2f + 1.2f * (1f - life)).dp.toPx(), center = Offset(x, y))
    }
}
