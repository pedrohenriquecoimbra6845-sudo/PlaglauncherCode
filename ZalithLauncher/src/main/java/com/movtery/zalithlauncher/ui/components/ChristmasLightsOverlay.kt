/*
 * Plag Launcher - Christmas foreground decoration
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.tokito.TokitoPerf
import kotlin.math.PI
import kotlin.math.sin

/**
 * Snow and blinking Christmas lights drawn in the foreground of the launcher.
 * The transparent Canvas is layered above buttons, cards and mini wallpapers and never
 * modifies the wallpaper/video underneath.
 */
@Composable
fun ChristmasLightsOverlay(
    modifier: Modifier = Modifier,
    snow: Boolean = true,
    lights: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "ChristmasForeground")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ChristmasForegroundPhase"
    )
    val flakes = remember {
        List(72) { index ->
            SnowFlake(
                x = ((index * 37 + 13) % 101) / 101f,
                y = ((index * 61 + 7) % 103) / 103f,
                radius = 1.0f + ((index * 17) % 9) / 4f,
                drift = ((index * 19) % 17 - 8) / 8f,
                phase = (index * 0.73f) % (2f * PI.toFloat())
            )
        }
    }
    val bulbs = listOf(
        Color(0xFFFF4242), Color(0xFFFFD34E), Color(0xFF4DE08A),
        Color(0xFF54B9FF), Color(0xFFFF78C8)
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val density = this.density
        val top = 18.dp.toPx()
        val wire = Path().apply {
            moveTo(0f, top)
            cubicTo(size.width * 0.25f, top + 15.dp.toPx(),
                size.width * 0.75f, top + 15.dp.toPx(), size.width, top)
        }
        if (lights) drawPath(wire, Color(0xCC263238), style = Stroke(width = 2.dp.toPx()))

        //A full-screen snowfall layer, so flakes pass visibly in front of every UI surface.
        if (snow) flakes.forEach { flake ->
            val x = (flake.x * size.width +
                sin(phase * 0.7f + flake.phase) * 13.dp.toPx() * flake.drift)
                .coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
            val travel = (phase / (2f * PI.toFloat())) * (size.height + 34.dp.toPx())
            val y = (flake.y * size.height + travel) % (size.height + 34.dp.toPx()) - 17.dp.toPx()
            val radius = flake.radius * density
            val alpha = 0.42f + 0.38f * (0.5f + 0.5f * sin(phase + flake.phase))
            drawCircle(Color.White.copy(alpha = alpha), radius, Offset(x, y))
            drawLine(
                Color.White.copy(alpha = alpha * 0.55f),
                Offset(x - radius * 1.8f, y), Offset(x + radius * 1.8f, y),
                strokeWidth = 0.7.dp.toPx()
            )
            drawLine(
                Color.White.copy(alpha = alpha * 0.55f),
                Offset(x, y - radius * 1.8f), Offset(x, y + radius * 1.8f),
                strokeWidth = 0.7.dp.toPx()
            )
        }

        //Bulbs hang across the top edge of the foreground UI, not inside the wallpaper.
        val count = if (lights) 21 else 0
        for (index in 0 until count) {
            val fraction = index / (count - 1f)
            val x = size.width * fraction
            val bulbY = top + 5.dp.toPx() + 8.dp.toPx() * sin(fraction * PI).toFloat()
            val blink = (0.16f + 0.84f *
                (0.5f + 0.5f * sin(phase * 1.8f + index * 0.91f))).coerceIn(0.12f, 1f)
            val color = bulbs[index % bulbs.size]
            drawCircle(color.copy(alpha = 0.22f * blink), 10.dp.toPx(), Offset(x, bulbY))
            drawCircle(color.copy(alpha = blink), 3.2.dp.toPx(), Offset(x, bulbY))
            drawLine(
                Color(0xFF263238),
                Offset(x, top - 1.dp.toPx()),
                Offset(x, bulbY - 3.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
    }
}

private data class SnowFlake(
    val x: Float,
    val y: Float,
    val radius: Float,
    val drift: Float,
    val phase: Float
)
