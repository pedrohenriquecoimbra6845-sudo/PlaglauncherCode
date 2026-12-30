/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.PlagNewYearLayout
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The glow that rises from the bottom of the launcher screens (New Year layout). It draws nothing and costs nothing while
 * the layout is off or not released yet.
 */
@Composable
fun PlagNewYearGlowLayer(modifier: Modifier = Modifier) {
    if (!PlagNewYearLayout.enabled()) return
    //moves the clock that the buttons also read; one frame loop for the whole screen
    LaunchedEffect(Unit) {
        while (true) {
            androidx.compose.runtime.withFrameNanos { PlagNewYearLayout.timeMs = it / 1_000_000L }
        }
    }
    val glow = PlagNewYearLayout.glow()
    val glow2 = PlagNewYearLayout.glow2()
    Canvas(modifier = modifier.fillMaxSize()) {
        val t = PlagNewYearLayout.timeMs / 1000f
        //a band of light at the bottom that breathes
        val breathe = 0.30f + 0.08f * sin(t * 1.4f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, glow.copy(alpha = breathe * 0.55f), glow2.copy(alpha = breathe)),
                startY = size.height * 0.45f,
                endY = size.height
            )
        )
        //fireworks in the sky of the screen: a few bursts at places that change every time
        val burstPeriod = 3.6f
        for (n in 0 until 3) {
            val local = t + n * 1.2f
            val round = (local / burstPeriod).toInt()
            val f = (local % burstPeriod) / burstPeriod
            if (f < 0.75f) {
                val p = f / 0.75f
                val seed = (round * 3 + n) * 0.7548777f
                val cx = (0.12f + ((seed * 5.1f) % 1f) * 0.76f) * size.width
                val cy = (0.10f + ((seed * 2.3f) % 1f) * 0.38f) * size.height
                val reach = size.minDimension * 0.22f * (0.2f + 0.8f * p)
                val palette = PlagNewYearLayout.palette(round * 7 + n * 5)
                val rays = 18
                for (k in 0 until rays) {
                    val angle = k * 2f * PI.toFloat() / rays
                    val fall = p * p * size.minDimension * 0.06f
                    val c = if (k % 2 == 0) palette.first else palette.second
                    val center = Offset(cx + cos(angle) * reach, cy + sin(angle) * reach + fall)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(c.copy(alpha = (1f - p) * 0.9f), Color.Transparent),
                            center = center,
                            radius = 9f
                        ),
                        radius = 9f,
                        center = center
                    )
                }
            }
        }
        //sparks of light that rise and fade
        val count = 26
        for (i in 0 until count) {
            val seed = i * 0.6180339f
            val x = ((seed * 7.3f) % 1f) * size.width
            val speed = 0.05f + ((seed * 3.1f) % 1f) * 0.07f
            val frac = (t * speed + (seed * 11f) % 1f) % 1f
            val y = size.height * (1f - frac)
            val sway = sin(t * 0.8f + i) * 14f
            val radius = (3f + ((seed * 5.7f) % 1f) * 7f) * (0.6f + 0.4f * (1f - frac))
            val alpha = sin(frac * PI.toFloat()).coerceIn(0f, 1f) * 0.85f
            val c = if (i % 3 == 0) glow2 else glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c.copy(alpha = alpha), Color.Transparent),
                    center = Offset(x + sway, y),
                    radius = radius * 3.2f
                ),
                radius = radius * 3.2f,
                center = Offset(x + sway, y)
            )
        }
    }
}

/**
 * Settings card of the New Year layout. The layout itself is chosen in the list of Layouts ("Ano Novo"); this card shows the
 * countdown and, while that layout is chosen, the color of the glow. Nobody sees it before the release (except the administrator).
 */
@Composable
fun PlagNewYearLayoutCard(modifier: Modifier = Modifier) {
    //released (countdown ended) or the administrator
    if (!com.movtery.zalithlauncher.tokito.PlagRelease.openNow()) return
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val unlocked = PlagNewYearLayout.unlocked(now)
    val left = (PlagNewYearLayout.unlockAt - now).coerceAtLeast(0L) / 1000L
    val summary = if (unlocked) {
        "Escolha o Layout \"Ano Novo\" na lista de Layouts: brilho que sobe pela tela, bordas brilhantes nos botões (alguns com luz que sobe, em outras cores), fogos no céu e em pouquíssimos botões."
    } else {
        "Bloqueado até 01/01/2027 às 00:00 (hora do celular). Faltam %dd %02dh %02dmin %02ds.".format(
            left / 86400, (left % 86400) / 3600, (left % 3600) / 60, left % 60
        )
    }
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Layout de Ano Novo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (unlocked && AllSettings.launcherStyle.state == com.movtery.zalithlauncher.ui.theme.LauncherStyle.NEWYEAR) {
            Text("Cor do brilho", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                intArrayOf(45, 0, 330, 280, 210, 170, 120).forEach { hue ->
                    val picked = AllSettings.plagNyHue.state == hue
                    Column(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.hsv(hue.toFloat(), 0.85f, 1f))
                            .border(if (picked) 3.dp else 1.dp, if (picked) Color.White else Color.Black.copy(alpha = 0.4f), CircleShape)
                            .clickable { AllSettings.plagNyHue.save(hue) }
                    ) {}
                }
            }
            Slider(
                value = AllSettings.plagNyHue.state.toFloat(),
                onValueChange = { AllSettings.plagNyHue.save(it.toInt().coerceIn(0, 360)) },
                valueRange = 0f..360f,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
