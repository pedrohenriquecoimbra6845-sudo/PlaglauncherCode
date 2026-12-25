/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val FireColors = listOf(Color(0xFFC020FF), Color(0xFFFFA817), Color(0xFFFF2E2E), Color(0xFFE8E8FF))

/** Animated fireworks, drawn about 25 times a second and only while [active] */
@Composable
fun PlagFireworks(modifier: Modifier = Modifier, active: Boolean = true, alpha: Float = 1f) {
    val time = remember { mutableLongStateOf(0L) }
    LaunchedEffect(active) {
        var last = 0L
        while (active) {
            withFrameNanos { nanos ->
                if (nanos - last >= 40_000_000L) {
                    last = nanos
                    time.longValue = nanos / 1_000_000L
                }
            }
        }
    }
    //the time is only read while drawing, so nothing is composed again
    Canvas(modifier = modifier) { drawFireworks(time.longValue, alpha) }
}

private fun DrawScope.drawFireworks(ms: Long, alpha: Float) {
    if (size.minDimension <= 0f) return
    val period = 2400L
    for (slot in 0 until 4) {
        val shifted = ms + slot * 600L
        val progress = (shifted % period) / period.toFloat()
        val seed = ((shifted / period) % 1000L).toInt() * 31 + slot * 17
        val x = size.width * (0.10f + (seed * 37 % 80) / 100f)
        val y = size.height * (0.20f + (seed * 53 % 55) / 100f)
        val radius = minOf(size.width * 0.16f, size.height * 0.75f)
        val ease = 1f - (1f - progress) * (1f - progress)
        val color = FireColors[slot].copy(alpha = (1f - progress) * alpha)
        val drop = progress * progress * radius * 0.25f
        for (i in 0 until 24) {
            val angle = i * (2f * PI.toFloat() / 24f)
            val outer = radius * ease * if (i % 2 == 0) 1f else 0.68f
            val inner = outer * (0.55f + 0.4f * progress)
            drawLine(
                color = color,
                start = Offset(x + cos(angle) * inner, y + sin(angle) * inner + drop),
                end = Offset(x + cos(angle) * outer, y + sin(angle) * outer + drop),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

/** The New Year banner: countdown to the next version and to 2027, over fireworks */
@Composable
fun PlagNewYearBanner(modifier: Modifier = Modifier, active: Boolean = true) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) {
        while (active) {
            now = System.currentTimeMillis()
            delay(1000L)
        }
    }
    //midnight of January 1st 2027 on the clock of the phone
    val newYear = remember {
        Calendar.getInstance().apply {
            clear()
            set(2027, Calendar.JANUARY, 1)
        }.timeInMillis
    }
    //the date of r0.2.7: change it here if it is released on another day
    val nextVersion = newYear
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF17002E), Color.Black, Color(0xFF2B1500))))
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
    ) {
        PlagFireworks(Modifier.fillMaxSize(), active)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Countdown("Versão r0.2.7", nextVersion - now, "Chegando!")
            Countdown("Ano Novo 2027", newYear - now, "Feliz 2027!")
        }
    }
}

@Composable
private fun Countdown(title: String, left: Long, done: String) {
    val seconds = (left / 1000L).coerceAtLeast(0L)
    val text = if (left <= 0L) done else String.format(
        Locale.getDefault(), "%dd %02dh %02dm %02ds",
        seconds / 86_400L, seconds / 3600L % 24L, seconds / 60L % 60L, seconds % 60L
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = title, color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
        Text(text = text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
    }
}
