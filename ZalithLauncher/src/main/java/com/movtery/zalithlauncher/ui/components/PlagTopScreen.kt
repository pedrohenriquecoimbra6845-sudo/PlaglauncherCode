/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 */

package com.movtery.zalithlauncher.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.tokito.PlagPlayTime
import com.movtery.zalithlauncher.tokito.TokitoSystemInfo
import com.movtery.zalithlauncher.ui.screens.game.elements.LoadingSkinWalker
import com.movtery.zalithlauncher.ui.screens.game.elements.rememberLoadingSkin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val CARD_PREFS = "plag_card"

/** A prestige is reached by days played */
private class Prestige(val name: String, val days: Int, val first: Color, val second: Color)

private val Prestiges = listOf(
    Prestige("Iniciante", 0, Color(0xFF9A9A9A), Color(0xFF3A3A3A)),
    Prestige("Bronze", 3, Color(0xFFD08A52), Color(0xFF5A2F14)),
    Prestige("Prata", 10, Color(0xFFE6EEF5), Color(0xFF66737F)),
    Prestige("Ouro", 30, Color(0xFFFFD54A), Color(0xFF8A5A00)),
    Prestige("Diamante", 60, Color(0xFF6FE9FF), Color(0xFF0B5E8A)),
    Prestige("Mestre", 100, Color(0xFFC77DFF), Color(0xFF3F0A6B)),
    Prestige("Lendário", 200, Color(0xFFFF5252), Color(0xFF6B0000)),
    Prestige("Mítico", 365, Color(0xFFFFFFFF), Color(0xFFFF2BD6))
)

/** The colors that the player can pick for the back of the card */
private val Backgrounds = listOf(
    listOf(Color(0xFF17264A), Color(0xFF02040A)),
    listOf(Color(0xFF3A0CA3), Color(0xFF120020)),
    listOf(Color(0xFF0B5A43), Color(0xFF02100B)),
    listOf(Color(0xFF7A2400), Color(0xFF120400)),
    listOf(Color(0xFF4A4A4A), Color(0xFF0A0A0A))
)

/** Top players (beta) on one side and the card of the player on the other */
@Composable
fun PlagTopDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.94f),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xF4101014)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TopRanking(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onDismiss = onDismiss
                )
                PlayerCard(
                    modifier = Modifier
                        .weight(0.85f)
                        .fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (selected) Color.Black else Color.White,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun TopRanking(modifier: Modifier, onDismiss: () -> Unit) {
    var byDays by remember { mutableStateOf(false) }
    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val seconds = remember { PlagPlayTime.totalSeconds() }
    val days = remember { PlagPlayTime.days() }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "Top Jogadores Online", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
            Text(
                text = "BETA",
                color = Color.Black,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFFFD54A))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Spacer(Modifier.weight(1f))
            Chip("Fechar", selected = false, onClick = onDismiss)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Top horas", selected = !byDays) { byDays = false }
            Chip("Top dias", selected = byDays) { byDays = true }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = "Você", color = Color(0xFFFFD54A), fontSize = 13.sp, fontWeight = FontWeight.Black)
            Text(
                modifier = Modifier.weight(1f),
                text = account?.username ?: "Sem conta",
                color = Color.White,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (byDays) "$days dias" else "${seconds / 3600}h ${seconds / 60 % 60}min",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = "Nesta beta aparece só o seu resultado. O ranking com outras pessoas precisa de um servidor online, que ainda não existe.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 12.sp
        )
        Text(
            text = "O tempo jogado conta a partir desta versão.",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp
        )
    }
}

/** The one card of the player: skin, cape, background of choice and the frame of the prestige */
@Composable
private fun PlayerCard(modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(CARD_PREFS, Context.MODE_PRIVATE) }
    var color by remember { mutableIntStateOf(prefs.getInt("color", 0)) }
    var photo by remember { mutableStateOf(prefs.getString("photo", null)) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) {
                    runCatching {
                        val file = File(context.filesDir, "plag_card_${System.currentTimeMillis()}")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            file.outputStream().use { output -> input.copyTo(output) }
                        }
                        file.takeIf { it.length() > 0L }?.absolutePath
                    }.getOrNull()
                }
                if (path != null) {
                    photo?.let { File(it).delete() }
                    photo = path
                    prefs.edit().putString("photo", path).apply()
                }
            }
        }
    }

    val account by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val player = remember(account) { account?.let { runCatching { TokitoSystemInfo.player(it) }.getOrNull() } }
    val skin = rememberLoadingSkin(player?.skinPath, player?.slimHint)
    val cape by produceState<ImageBitmap?>(initialValue = null, account) {
        value = account?.let { current ->
            withContext(Dispatchers.IO) {
                runCatching {
                    current.getCapeFile().takeIf { it.isFile }
                        ?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() }
                }.getOrNull()
            }
        }
    }
    val days = remember { PlagPlayTime.days() }
    val hours = remember { PlagPlayTime.totalSeconds() / 3600 }
    val level = Prestiges.indexOfLast { days >= it.days }.coerceAtLeast(0)
    val prestige = Prestiges[level]
    val next = Prestiges.getOrNull(level + 1)
    val clock = rememberDrawClock()
    var turn by remember { mutableFloatStateOf(0f) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(Backgrounds[color % Backgrounds.size]))
                .drawWithContent {
                    drawContent()
                    drawPrestigeFrame(level, prestige.first, prestige.second, clock.longValue)
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, amount ->
                        change.consume()
                        turn += amount * 0.012f
                    }
                }
        ) {
            photo?.let { path ->
                AsyncImage(
                    model = File(path),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
            }
            cape?.let { picture ->
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(Modifier.size(width = 35.dp, height = 56.dp)) {
                        val scale = (picture.width / 64).coerceAtLeast(1)
                        drawImage(
                            image = picture,
                            srcOffset = IntOffset(scale, scale),
                            srcSize = IntSize(10 * scale, 16 * scale),
                            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                            filterQuality = FilterQuality.None
                        )
                    }
                    Text(text = "Capa", color = Color.White, fontSize = 10.sp)
                }
            }
            LoadingSkinWalker(
                skin = skin,
                clock = clock,
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.55f)
                    .fillMaxHeight(0.62f),
                turn = { turn },
                stride = 0.1f
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = account?.username ?: "Sem conta",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Text(
                    text = "Prestígio ${prestige.name}",
                    color = prestige.first,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = "$days dias jogados  •  $hours h", color = Color.White, fontSize = 12.sp)
                Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    val part = if (next == null) 1f
                    else ((days - prestige.days).toFloat() / (next.days - prestige.days)).coerceIn(0f, 1f)
                    val corner = CornerRadius(size.height / 2f)
                    drawRoundRect(Color.White.copy(alpha = 0.2f), cornerRadius = corner)
                    drawRoundRect(prestige.first, size = Size(size.width * part, size.height), cornerRadius = corner)
                }
                Text(
                    text = if (next == null) "Prestígio máximo" else "Faltam ${next.days - days} dias para ${next.name}",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 11.sp
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Trocar cor", selected = false) {
                photo?.let { File(it).delete() }
                photo = null
                color = (color + 1) % Backgrounds.size
                prefs.edit().remove("photo").putInt("color", color).apply()
            }
            Chip("Escolher foto", selected = false) { picker.launch(arrayOf("image/*")) }
        }
    }
}

/** The frame grows with the prestige: from Ouro a light sweeps over it, from Diamante it sparkles */
private fun DrawScope.drawPrestigeFrame(level: Int, first: Color, second: Color, ms: Long) {
    val stroke = (3f + level * 0.8f).dp.toPx()
    val frame = if (level >= 6) {
        val rainbow = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta)
        val shift = (ms / 180L % rainbow.size).toInt()
        List(rainbow.size + 1) { rainbow[(it + shift) % rainbow.size] }
    } else {
        listOf(first, second, first, second, first)
    }
    drawRoundRect(
        brush = Brush.linearGradient(frame),
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(18.dp.toPx()),
        style = Stroke(stroke)
    )
    if (level >= 3) {
        val x = (ms % 3200L) / 3200f * size.width * 2f - size.width * 0.5f
        drawRect(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
                start = Offset(x - 60.dp.toPx(), 0f),
                end = Offset(x + 60.dp.toPx(), 60.dp.toPx())
            )
        )
    }
    if (level >= 4) {
        for (i in 0 until level * 3) {
            val twinkle = kotlin.math.sin(ms / 260f + i * 1.9f).coerceAtLeast(0f)
            val px = size.width * ((i * 37 % 100) / 100f)
            val py = if (i % 2 == 0) stroke * 2f + (i % 5) * 6.dp.toPx() else size.height - stroke * 2f - (i % 4) * 7.dp.toPx()
            val r = 4.dp.toPx() * twinkle
            drawLine(first.copy(alpha = twinkle), Offset(px - r, py), Offset(px + r, py), 1.5.dp.toPx())
            drawLine(first.copy(alpha = twinkle), Offset(px, py - r), Offset(px, py + r), 1.5.dp.toPx())
        }
    }
}
