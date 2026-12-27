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
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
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
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.game.account.AccountsManager
import com.movtery.zalithlauncher.game.account.isAuthServerAccount
import com.movtery.zalithlauncher.game.account.isMicrosoftAccount
import com.movtery.zalithlauncher.game.account.isTokiAuthAccount
import com.movtery.zalithlauncher.tokito.PlagPlayTime
import com.movtery.zalithlauncher.tokito.TokitoSystemInfo
import com.movtery.zalithlauncher.ui.screens.game.elements.LoadingSkinWalker
import com.movtery.zalithlauncher.ui.screens.game.elements.rememberLoadingSkin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val CARD_PREFS = "plag_card"

private val Backgrounds = listOf(
    listOf(Color(0xFF17264A), Color(0xFF02040A)),
    listOf(Color(0xFF3A0CA3), Color(0xFF120020)),
    listOf(Color(0xFF0B5A43), Color(0xFF02100B)),
    listOf(Color(0xFF7A2400), Color(0xFF120400)),
    listOf(Color(0xFF4A4A4A), Color(0xFF0A0A0A))
)

private val Shade = Shadow(Color.Black, Offset(0f, 2f), 8f)

/** Offline, Microsoft or authentication server: what kind of account it is */
private fun typeOf(account: Account): String = when {
    account.isMicrosoftAccount() -> "Microsoft"
    account.isTokiAuthAccount() -> "TokiAuth"
    account.isAuthServerAccount() -> "Servidor de autenticação"
    else -> "Offline"
}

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

/** The badge of a tier as a small picture for the lists */
@Composable
private fun TierBadge(tier: Int, heightDp: Int, modifier: Modifier = Modifier) {
    val wide = if (tier >= 3) 2.6f else 1.2f
    Canvas(modifier = modifier.size(width = (heightDp * wide).dp, height = heightDp.dp)) {
        drawTierBadge(tier, Offset(size.width / 2f, size.height / 2f), size.height * 0.40f, -1L)
    }
}

@Composable
private fun TopRanking(modifier: Modifier, onDismiss: () -> Unit) {
    var byDays by remember { mutableStateOf(false) }
    val current by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val accounts by AccountsManager.accountsFlow.collectAsStateWithLifecycle()
    //every account of this phone with what it played: offline, Microsoft or authentication server
    val rows = remember(accounts, byDays) {
        accounts.map { Triple(it, PlagPlayTime.secondsOf(it.uniqueUUID), PlagPlayTime.daysOf(it.uniqueUUID)) }
            .sortedByDescending { if (byDays) it.third.toLong() else it.second }
    }
    val mySeconds = remember(current) { current?.let { PlagPlayTime.secondsOf(it.uniqueUUID) } ?: 0L }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "Top Jogadores", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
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
        if (rows.isEmpty()) {
            Text(text = "Nenhuma conta neste launcher ainda.", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        }
        rows.forEachIndexed { index, (account, seconds, days) ->
            val mine = account.uniqueUUID == current?.uniqueUUID
            val tier = plagTierOf(seconds)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (mine) Color(0x33FFD54A) else Color.White.copy(alpha = 0.10f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(text = "#${index + 1}", color = Color(0xFFFFD54A), fontSize = 13.sp, fontWeight = FontWeight.Black)
                TierBadge(tier, 30)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.username,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = typeOf(account) + if (mine) " • você" else "",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (byDays) "$days dias" else plagHoursText(seconds),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Text(
            text = "Nesta beta aparecem as contas deste celular (offline, Microsoft ou servidor de autenticação). O ranking com outras pessoas precisa de um servidor online, que ainda não existe.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 12.sp
        )
        Text(
            text = "O tempo jogado conta a partir desta versão.",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp
        )

        Text(text = "Patamares de prestígio", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
        val myTier = plagTierOf(mySeconds)
        PlagTiers.forEachIndexed { index, tier ->
            val reached = index <= myTier
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = if (index == myTier) 0.16f else 0.07f))
                    .border(
                        width = if (index == myTier) 2.dp else 0.dp,
                        color = if (index == myTier) tier.first else Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TierBadge(index, 40, Modifier.alpha(if (reached) 1f else 0.35f))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = tier.name, color = tier.first, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    Text(text = tier.need, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                }
                Text(
                    text = if (reached) "✓" else "${(tier.hours - mySeconds / 3600).coerceAtLeast(1)} h",
                    color = if (reached) Color(0xFF7DFF9A) else Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** The one card of the player: skin, cape, background of choice, the badge and the frame of the prestige */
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
    val seconds = remember(account) { account?.let { PlagPlayTime.secondsOf(it.uniqueUUID) } ?: 0L }
    val days = remember(account) { account?.let { PlagPlayTime.daysOf(it.uniqueUUID) } ?: 0 }
    val level = plagTierOf(seconds)
    val tier = PlagTiers[level]
    val next = PlagTiers.getOrNull(level + 1)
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
                    drawTierFrame(level, clock.longValue)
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
            //from Netherite on: clouds, rays and embers behind the player
            if (level >= PLAG_RICH_TIER) {
                Canvas(Modifier.fillMaxSize()) { drawTierAtmosphere(level, clock.longValue) }
            }
            //dark bands behind the texts, so they can be read over any photo
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)))
            )
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(130.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
            )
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
                    Text(text = "Capa", color = Color.White, fontSize = 10.sp, style = TextStyle(shadow = Shade))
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
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(Modifier.size(width = 150.dp, height = 74.dp)) {
                    drawTierBadge(level, Offset(size.width / 2f, size.height / 2f), size.height * 0.40f, clock.longValue)
                }
                Text(
                    text = account?.username ?: "Sem conta",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    style = TextStyle(shadow = Shade)
                )
                Text(
                    text = "Prestígio ${tier.name}" + (account?.let { " • ${typeOf(it)}" } ?: ""),
                    color = tier.first,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(shadow = Shade)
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
                Text(
                    text = plagHoursText(seconds) + " jogadas",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    style = TextStyle(shadow = Shade)
                )
                Text(
                    text = "$days dias jogados",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    style = TextStyle(shadow = Shade)
                )
                Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    val part = if (next == null) 1f
                    else ((seconds - tier.hours * 3600f) / ((next.hours - tier.hours) * 3600f)).coerceIn(0f, 1f)
                    val corner = CornerRadius(size.height / 2f)
                    drawRoundRect(Color.White.copy(alpha = 0.25f), cornerRadius = corner)
                    drawRoundRect(tier.first, size = Size(size.width * part, size.height), cornerRadius = corner)
                }
                Text(
                    text = if (next == null) "Prestígio máximo" else "Faltam ${(next.hours - seconds / 3600).coerceAtLeast(1)} h para ${next.name}",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    style = TextStyle(shadow = Shade)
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
