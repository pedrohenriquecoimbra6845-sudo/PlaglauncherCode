/*
 * Plag Launcher - Christmas decoration overlay
 * Copyright (C) 2026 Plag Launcher contributors
 */
package com.movtery.zalithlauncher.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.sin

/** Lightweight festive string lights pinned to the bottom edge of every launcher screen. */
@Composable
fun ChristmasLightsOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "ChristmasLights")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ChristmasLightsBlink"
    )
    val bulbs = listOf(
        Color(0xFFFF4242), Color(0xFFFFD34E), Color(0xFF4DE08A),
        Color(0xFF54B9FF), Color(0xFFFF78C8)
    )
    Canvas(modifier = modifier.fillMaxSize()) {
        val y = size.height - 18f
        val path = Path().apply {
            moveTo(0f, y - 4f)
            cubicTo(size.width * 0.25f, y + 13f, size.width * 0.75f, y + 13f, size.width, y - 4f)
        }
        drawPath(path, Color(0xCC263238), style = Stroke(width = 2.2f))
        val count = 19
        for (i in 0 until count) {
            val x = size.width * i / (count - 1f)
            val t = i / (count - 1f)
            val bulbY = y - 4f + 16f * sin(t * PI).toFloat()
            val blink = (0.45f + 0.55f * sin(phase.value + i * 0.92f)).coerceIn(0.12f, 1f)
            val color = bulbs[i % bulbs.size]
            drawCircle(color.copy(alpha = 0.18f * blink), radius = 10f, center = Offset(x, bulbY))
            drawCircle(color.copy(alpha = blink), radius = 3.4f, center = Offset(x, bulbY))
        }
    }
}
