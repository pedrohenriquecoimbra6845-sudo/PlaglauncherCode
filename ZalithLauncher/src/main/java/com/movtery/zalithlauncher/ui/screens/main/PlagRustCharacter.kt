/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.screens.main

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Plag Launcher (Rust Edition home): the character of the current account in the middle, with auras around it: soft glows
 * that breathe, two rings that turn the opposite way, sparks that orbit and sparks that rise. It is drawn with the Canvas
 * (no OpenGL), and the clock is only read while drawing, so the rest of the screen does not recompose.
 */
@Composable
internal fun PlagRustCharacter(modifier: Modifier = Modifier) {
    val account by AccountsManager.currentAccountFlow.collectAsState()
    val player = remember(account) { account?.let { runCatching { TokitoSystemInfo.player(it) }.getOrNull() } }
    val skin = rememberLoadingSkin(player?.skinPath, player?.slimHint)
    val clock = rememberDrawClock()
    val primary = MaterialTheme.colorScheme.primary
    val second = MaterialTheme.colorScheme.tertiary
    val gold = Color(0xFFFFD54A)

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) { drawAuras(clock.longValue, primary, second, gold) }
            LoadingSkinWalker(
                skin = skin,
                clock = clock,
                modifier = Modifier.fillMaxSize().padding(vertical = 10.dp),
                turn = { sin(clock.longValue / 1400f) * 0.3f },
                stride = 0f,
                wave = false
            )
        }
        Text(
            text = player?.name ?: account?.username ?: "",
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun DrawScope.drawAuras(ms: Long, c1: Color, c2: Color, c3: Color) {
    val center = Offset(size.width / 2f, size.height * 0.52f)
    val r = minOf(size.width, size.height) * 0.5f
    if (r <= 0f) return
    val t = ms / 1000f
    val colors = listOf(c1, c2, c3)

    //three glows that breathe, each one with its color
    colors.forEachIndexed { i, c ->
        val breath = 0.86f + 0.14f * sin(t * 1.5f + i * 2.1f)
        val radius = r * (0.62f + 0.22f * i) * breath
        drawCircle(
            brush = Brush.radialGradient(listOf(c.copy(alpha = 0.34f), Color.Transparent), center = center, radius = radius),
            radius = radius,
            center = center
        )
    }

    //two rings that turn the opposite way
    val dashed = PathEffect.dashPathEffect(floatArrayOf(14f, 20f))
    rotate(degrees = t * 22f, pivot = center) {
        drawCircle(c1.copy(alpha = 0.6f), radius = r * 0.86f, center = center, style = Stroke(2.dp.toPx(), pathEffect = dashed))
    }
    rotate(degrees = -t * 34f, pivot = center) {
        drawCircle(c2.copy(alpha = 0.55f), radius = r * 0.7f, center = center, style = Stroke(1.5f.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 12f))))
    }

    //sparks that orbit the character
    val orbiting = 16
    for (i in 0 until orbiting) {
        val angle = t * 0.8f + i * (2f * PI.toFloat() / orbiting)
        val orbit = r * (0.66f + 0.2f * sin(t * 1.2f + i))
        val p = Offset(center.x + cos(angle) * orbit, center.y + sin(angle) * orbit * 0.9f)
        val c = colors[i % 3]
        drawCircle(c.copy(alpha = 0.3f), radius = 5.dp.toPx(), center = p)
        drawCircle(c.copy(alpha = 0.95f), radius = 2.2f.dp.toPx(), center = p)
    }

    //sparks that rise from the feet
    val rising = 12
    for (i in 0 until rising) {
        val life = ((t * 0.28f) + i / rising.toFloat()) % 1f
        val x = center.x + sin(i * 12.9898f) * r * 0.55f + sin(t * 1.6f + i) * 6.dp.toPx()
        val y = center.y + r * 0.8f - life * r * 1.7f
        val fade = (1f - life) * minOf(1f, life * 5f)
        drawCircle(colors[(i + 1) % 3].copy(alpha = 0.85f * fade), radius = (1.4f + 1.8f * (1f - life)).dp.toPx(), center = Offset(x, y))
    }
}
