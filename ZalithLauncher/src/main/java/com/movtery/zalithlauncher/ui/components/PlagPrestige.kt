/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** A prestige tier, reached by the hours played. [need] is how it is told to the player. */
class PlagTier(val name: String, val hours: Long, val need: String, val first: Color, val second: Color)

val PlagTiers = listOf(
    PlagTier("Iniciante", 0, "Começo", Color(0xFFB8B8B8), Color(0xFF3A3A3A)),
    PlagTier("Cobre", 12, "12 horas", Color(0xFFFFA25E), Color(0xFF6B3412)),
    PlagTier("Ferro", 24, "1 dia", Color(0xFFE3E8EE), Color(0xFF6C757D)),
    PlagTier("Ouro", 72, "3 dias", Color(0xFFFFE066), Color(0xFF9A6300)),
    PlagTier("Diamante", 120, "5 dias", Color(0xFF7DF0FF), Color(0xFF0B5E8A)),
    PlagTier("Netherite", 360, "15 dias", Color(0xFFFF7A3D), Color(0xFF2B151B)),
    PlagTier("Ultra", 720, "1 mês", Color(0xFFD08CFF), Color(0xFF3A0A7A)),
    PlagTier("Avaritia", 2160, "3 meses", Color(0xFFFFFFFF), Color(0xFF3B2DB5)),
    PlagTier("Viciado", 8760, "1 ano", Color(0xFFFF4B4B), Color(0xFF450000))
)

/** From this tier on (Netherite) the card gets clouds, rays and embers */
const val PLAG_RICH_TIER = 5

fun plagTierOf(seconds: Long): Int = PlagTiers.indexOfLast { seconds >= it.hours * 3600L }.coerceAtLeast(0)

fun plagHoursText(seconds: Long): String = "${seconds / 3600} h ${seconds / 60 % 60} min"

private const val TAU = 6.2831855f

private fun polygon(c: Offset, r: Float, sides: Int, rotation: Float = -(PI.toFloat() / 2f)): Path = Path().apply {
    for (i in 0 until sides) {
        val a = rotation + i * TAU / sides
        val x = c.x + cos(a) * r
        val y = c.y + sin(a) * r
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun star4(c: Offset, r: Float): Path = Path().apply {
    val w = r * 0.16f
    moveTo(c.x, c.y - r)
    lineTo(c.x + w, c.y - w)
    lineTo(c.x + r, c.y)
    lineTo(c.x + w, c.y + w)
    lineTo(c.x, c.y + r)
    lineTo(c.x - w, c.y + w)
    lineTo(c.x - r, c.y)
    lineTo(c.x - w, c.y - w)
    close()
}

/**
 * The badge of a tier: a gem in a hexagon. The higher the tier, the more it has: a glow, wings (more pairs of them),
 * spikes like a crown, a light that sweeps over it and little stars around it. The picture in the middle is different
 * for each tier. [ms] < 0 draws it still (small badges of the lists).
 */
fun DrawScope.drawTierBadge(tier: Int, c: Offset, r: Float, ms: Long) {
    val t = PlagTiers[tier.coerceIn(0, PlagTiers.lastIndex)]
    val level = tier.coerceIn(0, PlagTiers.lastIndex)
    val live = ms >= 0L
    val seconds = ms / 1000f

    //glow
    if (level >= 2) {
        val pulse = if (live) 0.8f + 0.2f * sin(seconds * 2.4f) else 0.9f
        val glow = r * 2.1f
        drawCircle(
            brush = Brush.radialGradient(listOf(t.first.copy(alpha = 0.40f * pulse), Color.Transparent), center = c, radius = glow),
            radius = glow,
            center = c
        )
    }
    //wings: one pair from Ouro, a second pair from Netherite, a third from Avaritia
    val wings = if (level >= 3) 1 + (level - 3) / 2 else 0
    for (side in intArrayOf(-1, 1)) {
        val s = side.toFloat()
        for (k in 0 until wings) {
            val baseY = c.y - r * 0.05f + k * r * 0.30f
            val tip = Offset(c.x + s * r * (1.75f + 0.30f * k), c.y - r * (1.05f - 0.30f * k))
            val flap = if (live) sin(seconds * 3f + k) * r * 0.05f else 0f
            val feather = Path().apply {
                moveTo(c.x + s * r * 0.80f, baseY)
                quadraticTo(c.x + s * r * 1.35f, baseY - r * 0.95f + flap, tip.x, tip.y + flap)
                quadraticTo(c.x + s * r * 1.30f, baseY + r * 0.05f, c.x + s * r * 0.88f, baseY + r * 0.50f)
                close()
            }
            drawPath(
                feather,
                brush = Brush.linearGradient(
                    listOf(t.first, t.second),
                    start = Offset(c.x, c.y - r),
                    end = Offset(c.x + s * r * 2f, c.y + r * 0.5f)
                )
            )
            drawPath(feather, Color.White.copy(alpha = 0.55f), style = Stroke(r * 0.04f))
        }
    }
    //spikes like a crown (Netherite and above)
    if (level >= PLAG_RICH_TIER) {
        for ((dx, height) in listOf(-0.46f to 0.55f, 0f to 0.82f, 0.46f to 0.55f)) {
            val spike = Path().apply {
                moveTo(c.x + dx * r - r * 0.2f, c.y - r * 0.8f)
                lineTo(c.x + dx * r, c.y - r * (0.8f + height))
                lineTo(c.x + dx * r + r * 0.2f, c.y - r * 0.8f)
                close()
            }
            drawPath(spike, Brush.verticalGradient(listOf(Color.White, t.first), startY = c.y - r * (0.8f + height), endY = c.y - r * 0.8f))
        }
    }
    //body
    val hex = polygon(c, r, 6)
    drawPath(
        hex,
        brush = Brush.linearGradient(listOf(t.first, t.second), start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r))
    )
    val inner = polygon(c, r * 0.68f, 6)
    drawPath(
        inner,
        brush = Brush.linearGradient(listOf(t.second, t.first), start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r))
    )
    drawPath(inner, Color.White.copy(alpha = 0.55f), style = Stroke(r * 0.04f))
    drawPath(
        Path().apply {
            moveTo(c.x - r * 0.55f, c.y - r * 0.15f)
            lineTo(c.x - r * 0.10f, c.y - r * 0.72f)
            lineTo(c.x + r * 0.12f, c.y - r * 0.10f)
            close()
        },
        Color.White.copy(alpha = 0.28f)
    )
    //a light that sweeps over the badge
    if (live && level >= 2) {
        clipPath(hex) {
            val x = c.x - r * 1.5f + ((ms % 2600L) / 2600f) * r * 3f
            drawRect(
                brush = Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                    start = Offset(x - r * 0.4f, c.y - r * 0.4f),
                    end = Offset(x + r * 0.4f, c.y + r * 0.4f)
                ),
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2f, r * 2f)
            )
        }
    }
    drawPath(hex, Color.White.copy(alpha = 0.9f), style = Stroke(r * 0.07f))

    //the picture of the tier
    val m = r * 0.34f
    val white = Color.White.copy(alpha = 0.95f)
    when (level) {
        0 -> drawCircle(white, m * 0.45f, c)
        1 -> drawPath(polygon(c, m * 1.1f, 4), white)
        2 -> {
            drawRoundRect(white, Offset(c.x - m * 0.8f, c.y - m * 0.9f), Size(m * 0.55f, m * 1.8f), androidx.compose.ui.geometry.CornerRadius(m * 0.15f))
            drawRoundRect(white, Offset(c.x + m * 0.25f, c.y - m * 0.9f), Size(m * 0.55f, m * 1.8f), androidx.compose.ui.geometry.CornerRadius(m * 0.15f))
        }
        3 -> drawPath(star4(c, m * 1.5f), white)
        4 -> {
            drawPath(polygon(c, m * 1.25f, 4), white, style = Stroke(m * 0.2f))
            drawLine(white, Offset(c.x - m * 1.25f, c.y), Offset(c.x + m * 1.25f, c.y), strokeWidth = m * 0.15f)
        }
        5 -> drawPath(
            Path().apply {
                moveTo(c.x, c.y - m * 1.35f)
                cubicTo(c.x + m * 1.3f, c.y - m * 0.2f, c.x + m * 0.95f, c.y + m * 1.05f, c.x, c.y + m * 1.15f)
                cubicTo(c.x - m * 0.95f, c.y + m * 1.05f, c.x - m * 1.3f, c.y - m * 0.2f, c.x, c.y - m * 1.35f)
                close()
            },
            white
        )
        6 -> drawPath(
            Path().apply {
                moveTo(c.x + m * 0.25f, c.y - m * 1.4f)
                lineTo(c.x - m * 0.75f, c.y + m * 0.1f)
                lineTo(c.x - m * 0.05f, c.y + m * 0.1f)
                lineTo(c.x - m * 0.25f, c.y + m * 1.4f)
                lineTo(c.x + m * 0.75f, c.y - m * 0.2f)
                lineTo(c.x + m * 0.05f, c.y - m * 0.2f)
                close()
            },
            white
        )
        7 -> {
            drawCircle(white, m * 0.62f, Offset(c.x - m * 0.62f, c.y), style = Stroke(m * 0.24f))
            drawCircle(white, m * 0.62f, Offset(c.x + m * 0.62f, c.y), style = Stroke(m * 0.24f))
        }
        else -> {
            drawCircle(white, m * 1.05f, Offset(c.x, c.y - m * 0.15f))
            drawRoundRect(white, Offset(c.x - m * 0.6f, c.y + m * 0.55f), Size(m * 1.2f, m * 0.7f), androidx.compose.ui.geometry.CornerRadius(m * 0.15f))
            drawCircle(t.second, m * 0.28f, Offset(c.x - m * 0.4f, c.y - m * 0.25f))
            drawCircle(t.second, m * 0.28f, Offset(c.x + m * 0.4f, c.y - m * 0.25f))
        }
    }
    //little stars that go around the badge (Ultra and above)
    if (live && level >= 6) {
        for (i in 0 until 3) {
            val a = seconds * 1.1f + i * TAU / 3f
            val p = Offset(c.x + cos(a) * r * 1.45f, c.y + sin(a) * r * 1.0f)
            drawPath(star4(p, r * 0.22f), Color.White.copy(alpha = 0.9f))
        }
    }
}

/**
 * The frame of the card: it grows with the tier. From Ouro a light sweeps over it, from Diamante stars twinkle on it,
 * Avaritia has a rainbow border and Viciado a border of fire.
 */
fun DrawScope.drawTierFrame(tier: Int, ms: Long) {
    val t = PlagTiers[tier.coerceIn(0, PlagTiers.lastIndex)]
    val stroke = (3f + tier * 0.7f).dp.toPx()
    val colors = when {
        tier == 7 -> {
            val rainbow = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta)
            val shift = (ms / 160L % rainbow.size).toInt()
            List(rainbow.size + 1) { rainbow[(it + shift) % rainbow.size] }
        }
        tier >= 8 -> {
            val hot = if ((ms / 140L) % 2L == 0L) Color(0xFFFFB02E) else Color(0xFFFF4B4B)
            listOf(t.first, hot, t.second, hot, t.first)
        }
        else -> listOf(t.first, t.second, t.first, t.second, t.first)
    }
    drawRoundRect(
        brush = Brush.linearGradient(colors),
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
        style = Stroke(stroke)
    )
    if (tier >= 3) {
        val x = (ms % 3200L) / 3200f * size.width * 2f - size.width * 0.5f
        drawRect(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
                start = Offset(x - 60.dp.toPx(), 0f),
                end = Offset(x + 60.dp.toPx(), 0f)
            )
        )
    }
    if (tier >= 4) {
        for (i in 0 until tier * 3) {
            val twinkle = sin(ms / 260f + i * 1.9f).coerceAtLeast(0f)
            if (twinkle <= 0f) continue
            val px = size.width * ((i * 37) % 100) / 100f
            val py = if (i % 2 == 0) stroke * 2f + (i % 5) * 6.dp.toPx() else size.height - stroke * 2f - (i % 4) * 7.dp.toPx()
            drawPath(star4(Offset(px, py), 5.dp.toPx() * twinkle), t.first.copy(alpha = twinkle))
        }
    }
}

/**
 * Behind the player on the card, from Netherite on (like the big ranks of a game): clouds that drift in two layers, a glow
 * that breathes, rays that turn, embers that rise, and, for Viciado, tongues of fire along the bottom.
 */
fun DrawScope.drawTierAtmosphere(tier: Int, ms: Long) {
    val t = PlagTiers[tier.coerceIn(0, PlagTiers.lastIndex)]
    val w = size.width
    val h = size.height
    val seconds = ms / 1000f

    //the glow behind the player
    val pulse = 0.75f + 0.25f * sin(seconds * 1.8f)
    val center = Offset(w / 2f, h * 0.42f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(t.first.copy(alpha = 0.45f * pulse), t.second.copy(alpha = 0.25f * pulse), Color.Transparent),
            center = center,
            radius = w * 0.75f
        ),
        radius = w * 0.75f,
        center = center
    )
    if (tier < PLAG_RICH_TIER) return
    //rays that turn (Ultra and above)
    if (tier >= 6) {
        val origin = Offset(w / 2f, h * 0.16f)
        for (i in 0 until 9) {
            val a = seconds * 0.25f + i * TAU / 9f
            val far = h * 1.1f
            val ray = Path().apply {
                moveTo(origin.x, origin.y)
                lineTo(origin.x + cos(a - 0.07f) * far, origin.y + sin(a - 0.07f) * far)
                lineTo(origin.x + cos(a + 0.07f) * far, origin.y + sin(a + 0.07f) * far)
                close()
            }
            drawPath(ray, t.first.copy(alpha = 0.10f))
        }
    }
    //clouds: puffs made of circles, a far layer (slow, small) and a near layer (faster, bigger)
    for (layer in 0 until 2) {
        val count = 4 + (tier - PLAG_RICH_TIER) + layer * 2
        for (i in 0 until count) {
            val duration = (if (layer == 0) 34000f else 20000f) + i * 1100f
            val phase = (ms / duration + i * 0.21f + layer * 0.37f) % 1f
            val x = w * (1.3f * phase - 0.15f)
            val y = h * ((if (layer == 0) 0.74f else 0.86f) + 0.03f * sin(seconds * 0.7f + i))
            val radius = w * (if (layer == 0) 0.085f else 0.12f) * (0.85f + 0.1f * (i % 3))
            val alpha = if (layer == 0) 0.16f else 0.26f
            for (j in 0 until 4) {
                val cx = x + (j - 1.5f) * radius * 0.8f
                val cy = y - if (j % 2 == 0) 0f else radius * 0.4f
                drawCircle(Color.White.copy(alpha = alpha), radius * (0.85f + 0.1f * (j % 2)), Offset(cx, cy))
            }
            drawCircle(t.first.copy(alpha = alpha * 0.8f), radius * 0.7f, Offset(x, y + radius * 0.35f))
        }
    }
    //embers that rise
    for (i in 0 until 16 + tier * 3) {
        val phase = (ms / (6000f + (i % 5) * 1100f) + i * 0.137f) % 1f
        val x = w * ((i * 37) % 100) / 100f + sin(seconds * 1.3f + i) * 8.dp.toPx()
        val y = h * (1.05f - 1.1f * phase)
        val radius = (1.2f + (i % 3) * 0.9f).dp.toPx()
        drawCircle(t.first.copy(alpha = (1f - phase) * 0.9f), radius, Offset(x, y))
    }
    //Viciado: fire along the bottom
    if (tier >= 8) {
        for (i in 0 until 13) {
            val x = w * i / 12f
            val flame = h * (0.07f + 0.05f * abs(sin(seconds * 6f + i * 1.7f)))
            val tongue = Path().apply {
                moveTo(x - w * 0.05f, h)
                quadraticTo(x - w * 0.01f, h - flame * 0.5f, x, h - flame)
                quadraticTo(x + w * 0.01f, h - flame * 0.5f, x + w * 0.05f, h)
                close()
            }
            drawPath(tongue, Color(0xFFFF8A2E).copy(alpha = 0.55f))
        }
    }
}


private val CherryPink = Color(0xFFFFB7D0)
private val CherryDeep = Color(0xFFFF6FA3)

/** The card of the administrator: cherry blossom. Branches in the corners, petals that fall and a soft pink glow. */
fun DrawScope.drawCherryAtmosphere(ms: Long) {
    val w = size.width
    val h = size.height
    val seconds = ms / 1000f
    val center = Offset(w / 2f, h * 0.45f)
    val pulse = 0.8f + 0.2f * sin(seconds * 1.5f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(CherryDeep.copy(alpha = 0.40f * pulse), CherryPink.copy(alpha = 0.16f), Color.Transparent),
            center = center,
            radius = w * 0.8f
        ),
        radius = w * 0.8f,
        center = center
    )
    //the branches of the two top corners, with blossoms
    for (side in intArrayOf(-1, 1)) {
        val s = side.toFloat()
        val x0 = if (side < 0) 0f else w
        val branch = Path().apply {
            moveTo(x0, h * 0.10f)
            quadraticTo(x0 - s * w * 0.18f, h * 0.06f, x0 - s * w * 0.32f, h * 0.16f)
            quadraticTo(x0 - s * w * 0.40f, h * 0.20f, x0 - s * w * 0.46f, h * 0.17f)
        }
        drawPath(branch, Color(0xFF4A2A1E), style = Stroke(4.dp.toPx()))
        for (i in 0 until 9) {
            val f = 0.1f + i * 0.1f
            val bx = x0 - s * w * 0.46f * f
            val by = h * (0.10f + 0.07f * sin(f * 3f)) + (i % 2) * 10.dp.toPx() - 5.dp.toPx()
            val sway = sin(seconds * 1.1f + i) * 1.5.dp.toPx()
            drawBlossom(Offset(bx + sway, by), (6 + (i % 3) * 2).dp.toPx(), 0f)
        }
    }
    //petals that fall and turn
    for (i in 0 until 24) {
        val phase = (ms / (7000f + (i % 6) * 900f) + i * 0.173f) % 1f
        val x = w * ((i * 41) % 100) / 100f + sin(seconds * 1.2f + i) * 18.dp.toPx()
        val y = h * (-0.05f + 1.1f * phase)
        val pw = (3.5f + (i % 3)).dp.toPx()
        val color = when (i % 3) {
            0 -> CherryPink
            1 -> CherryDeep
            else -> Color.White
        }
        rotate(degrees = seconds * 70f + i * 40f, pivot = Offset(x, y)) {
            drawOval(color.copy(alpha = 0.85f), topLeft = Offset(x - pw, y - pw * 0.6f), size = Size(pw * 2f, pw * 1.2f))
        }
    }
}

/** One cherry blossom: five petals around a yellow heart */
fun DrawScope.drawBlossom(c: Offset, r: Float, degrees: Float) {
    rotate(degrees = degrees, pivot = c) {
        for (k in 0 until 5) {
            val a = k * TAU / 5f - PI.toFloat() / 2f
            val p = Offset(c.x + cos(a) * r * 0.55f, c.y + sin(a) * r * 0.55f)
            drawCircle(CherryPink, r * 0.5f, p)
            drawCircle(Color.White.copy(alpha = 0.55f), r * 0.2f, Offset(p.x - r * 0.08f, p.y - r * 0.1f))
        }
        drawCircle(Color(0xFFFFD54A), r * 0.22f, c)
    }
}

fun DrawScope.drawCherryBadge(c: Offset, r: Float, ms: Long) {
    val seconds = ms / 1000f
    drawCircle(
        brush = Brush.radialGradient(listOf(CherryDeep.copy(alpha = 0.5f), Color.Transparent), center = c, radius = r * 2f),
        radius = r * 2f,
        center = c
    )
    drawCircle(Color(0xFF3A0E22), r * 1.02f, c)
    drawCircle(Color.White.copy(alpha = 0.9f), r * 1.02f, c, style = Stroke(r * 0.07f))
    drawBlossom(c, r * 1.35f, seconds * 12f)
    for (i in 0 until 3) {
        val a = seconds * 0.9f + i * TAU / 3f
        drawPath(star4(Offset(c.x + cos(a) * r * 1.5f, c.y + sin(a) * r * 1.1f), r * 0.2f), Color.White.copy(alpha = 0.9f))
    }
}

fun DrawScope.drawCherryFrame(ms: Long) {
    val stroke = 5.dp.toPx()
    drawRoundRect(
        brush = Brush.linearGradient(listOf(CherryPink, Color.White, CherryDeep, Color.White, CherryPink)),
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(18.dp.toPx()),
        style = Stroke(stroke)
    )
    val x = (ms % 3600L) / 3600f * size.width * 2f - size.width * 0.5f
    drawRect(
        brush = Brush.linearGradient(
            listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
            start = Offset(x - 60.dp.toPx(), 0f),
            end = Offset(x + 60.dp.toPx(), 0f)
        )
    )
}

private val MediaRed = Color(0xFFFF2D55)
private val MediaCyan = Color(0xFF22D3EE)

/** The card of the creators (YouTubers, streamers): stage lights, an equalizer and little play buttons that float up */
fun DrawScope.drawMediaAtmosphere(ms: Long) {
    val w = size.width
    val h = size.height
    val seconds = ms / 1000f
    //lights of a stage: beams from the top that swing
    for (i in 0 until 3) {
        val x = w * (0.2f + 0.3f * i)
        val swing = sin(seconds * (0.8f + 0.2f * i) + i * 2f) * w * 0.25f
        val beam = Path().apply {
            moveTo(x - 4.dp.toPx(), 0f)
            lineTo(x + 4.dp.toPx(), 0f)
            lineTo(x + swing + w * 0.18f, h * 0.9f)
            lineTo(x + swing - w * 0.18f, h * 0.9f)
            close()
        }
        drawPath(beam, (if (i % 2 == 0) MediaRed else MediaCyan).copy(alpha = 0.10f))
    }
    //equalizer along the bottom
    val bars = 26
    val gap = w / bars
    for (i in 0 until bars) {
        val level = 0.05f + 0.13f * abs(sin(seconds * (2.5f + (i % 5) * 0.7f) + i * 0.9f))
        val bh = h * level
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(MediaRed.copy(alpha = 0.7f), MediaCyan.copy(alpha = 0.7f)), startY = h - bh, endY = h),
            topLeft = Offset(i * gap + gap * 0.18f, h - bh),
            size = Size(gap * 0.64f, bh),
            cornerRadius = CornerRadius(gap * 0.2f)
        )
    }
    //play buttons that float up
    for (i in 0 until 10) {
        val phase = (ms / (8000f + (i % 4) * 1200f) + i * 0.23f) % 1f
        val x = w * ((i * 53) % 100) / 100f
        val y = h * (1.05f - 1.1f * phase)
        val r = (6 + (i % 3) * 3).dp.toPx()
        val tri = Path().apply {
            moveTo(x - r * 0.5f, y - r)
            lineTo(x + r, y)
            lineTo(x - r * 0.5f, y + r)
            close()
        }
        drawPath(tri, Color.White.copy(alpha = (1f - phase) * 0.35f))
    }
}

/** The badge of the creators: a play button with a point that blinks like a live broadcast */
fun DrawScope.drawMediaBadge(c: Offset, r: Float, ms: Long) {
    val seconds = ms / 1000f
    drawCircle(
        brush = Brush.radialGradient(listOf(MediaRed.copy(alpha = 0.5f), Color.Transparent), center = c, radius = r * 2.3f),
        radius = r * 2.3f,
        center = c
    )
    val body = Size(r * 2.5f, r * 1.7f)
    val topLeft = Offset(c.x - body.width / 2f, c.y - body.height / 2f)
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFFF5C7C), Color(0xFFB0002A)), start = topLeft, end = Offset(topLeft.x + body.width, topLeft.y + body.height)),
        topLeft = topLeft,
        size = body,
        cornerRadius = CornerRadius(r * 0.5f)
    )
    drawRoundRect(Color.White.copy(alpha = 0.9f), topLeft, body, CornerRadius(r * 0.5f), style = Stroke(r * 0.07f))
    drawPath(
        Path().apply {
            moveTo(c.x - r * 0.4f, c.y - r * 0.55f)
            lineTo(c.x + r * 0.65f, c.y)
            lineTo(c.x - r * 0.4f, c.y + r * 0.55f)
            close()
        },
        Color.White
    )
    val blink = if ((seconds * 1.6f).toInt() % 2 == 0) 1f else 0.25f
    drawCircle(Color.Red.copy(alpha = blink), r * 0.17f, Offset(topLeft.x + body.width - r * 0.25f, topLeft.y + r * 0.25f))
    drawCircle(Color.White.copy(alpha = blink), r * 0.17f, Offset(topLeft.x + body.width - r * 0.25f, topLeft.y + r * 0.25f), style = Stroke(r * 0.04f))
}

fun DrawScope.drawMediaFrame(ms: Long) {
    val stroke = 5.dp.toPx()
    val shift = (ms / 220L % 4L).toInt()
    val colors = listOf(MediaRed, Color(0xFFB026FF), MediaCyan, Color(0xFFB026FF))
    drawRoundRect(
        brush = Brush.linearGradient(List(5) { colors[(it + shift) % colors.size] }),
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(18.dp.toPx()),
        style = Stroke(stroke)
    )
}
