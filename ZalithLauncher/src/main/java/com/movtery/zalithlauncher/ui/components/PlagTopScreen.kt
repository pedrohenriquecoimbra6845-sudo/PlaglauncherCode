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
import androidx.compose.foundation.horizontalScroll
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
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

/** Top players (beta) on one side and the cards of the player on the other */
@Composable
fun PlagTopDialog(onDismiss: () -> Unit) {
    val current by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    //the player that was touched in the list: its stats appear on the left and its cards on the right
    var selected by remember { mutableStateOf<Account?>(null) }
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
                val chosen = selected
                if (chosen == null) {
                    TopRanking(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onSelect = { selected = it },
                        onDismiss = onDismiss
                    )
                } else {
                    PlayerDetail(
                        account = chosen,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        onBack = { selected = null }
                    )
                }
                PlayerPane(
                    account = selected ?: current,
                    mine = (selected ?: current)?.uniqueUUID == current?.uniqueUUID,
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
private fun TopRanking(modifier: Modifier, onSelect: (Account) -> Unit, onDismiss: () -> Unit) {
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
                    .clickable { onSelect(account) }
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
                    Text(
                        text = "Jogou " + lastPlayedText(PlagPlayTime.lastPlayed(account.uniqueUUID)),
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (byDays) "$days dias" else plagHoursText(seconds),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (byDays) plagHoursText(seconds) else "$days dias",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                }
            }
        }
        Text(
            text = "Toque no nome de uma conta para ver o celular, o tempo de jogo e os cartões. Nesta beta aparecem as contas deste celular (offline, Microsoft ou servidor de autenticação). O ranking com outras pessoas precisa de um servidor online, que ainda não existe.",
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


private fun lastPlayedText(ms: Long): String {
    if (ms <= 0L) return "ainda não jogou"
    fun dayOf(t: Long) = (t + TimeZone.getDefault().getOffset(t)) / 86_400_000L
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
    return when (dayOf(System.currentTimeMillis()) - dayOf(ms)) {
        0L -> "hoje às $time"
        1L -> "ontem às $time"
        else -> SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(ms)) + " às $time"
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)
        Text(
            modifier = Modifier.weight(1f),
            text = value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

/** What appears when a name is touched in the list: the play time and the numbers of the phone (nothing personal) */
@Composable
private fun PlayerDetail(account: Account, modifier: Modifier, onBack: () -> Unit) {
    val context = LocalContext.current
    val seconds = remember(account) { PlagPlayTime.secondsOf(account.uniqueUUID) }
    val days = remember(account) { PlagPlayTime.daysOf(account.uniqueUUID) }
    val last = remember(account) { PlagPlayTime.lastPlayed(account.uniqueUUID) }
    val level = plagTierOf(seconds)
    val next = PlagTiers.getOrNull(level + 1)
    val phone by produceState<TokitoSystemInfo.Phone?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { runCatching { TokitoSystemInfo.phone(context) }.getOrNull() }
    }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip("‹ Voltar", selected = false, onClick = onBack)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.username,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(text = typeOf(account), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
            }
        }
        Text(text = "Tempo de jogo", color = Color(0xFFFFD54A), fontSize = 13.sp, fontWeight = FontWeight.Black)
        StatLine("Horas jogadas", plagHoursText(seconds))
        StatLine("Dias jogados", "$days")
        StatLine("Média por dia", if (days > 0) plagHoursText(seconds / days) else "—")
        StatLine("Último jogo", lastPlayedText(last))
        StatLine("Prestígio", PlagTiers[level].name)
        StatLine(
            "Próximo",
            if (next == null) "Máximo" else "${next.name} em ${(next.hours - seconds / 3600).coerceAtLeast(1)} h"
        )
        Text(text = "Celular", color = Color(0xFFFFD54A), fontSize = 13.sp, fontWeight = FontWeight.Black)
        val info = phone
        if (info == null) {
            Text(text = "Lendo o celular…", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
        } else {
            StatLine("Aparelho", info.model)
            StatLine("Android", info.android)
            StatLine("Processador", info.cpu)
            StatLine("GPU", info.gpu)
            StatLine("Memória (RAM)", TokitoSystemInfo.bytes(info.ramTotal))
            StatLine("Tela", "${info.width}×${info.height} • até ${info.maxHz} Hz")
        }
        Text(
            text = "Só números do aparelho. Não aparecem conta, e-mail, IP, número de série nem arquivos.",
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 11.sp
        )
    }
}

private enum class CardStyle { Battle, Media, Cherry }

/** The cards of a player in tabs: Battle card, Media (creators), Cherry Blossom (administrator) and the tier (like a ranked screen) */
@Composable
private fun PlayerPane(account: Account?, mine: Boolean, modifier: Modifier) {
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

    val seconds = remember(account) { account?.let { PlagPlayTime.secondsOf(it.uniqueUUID) } ?: 0L }
    val days = remember(account) { account?.let { PlagPlayTime.daysOf(it.uniqueUUID) } ?: 0 }
    val isAdmin = PlagRoles.isAdmin(account?.username)
    val isMedia = PlagRoles.isMedia(account?.username)
    val tabs = buildList {
        add("Cartão" to "battle")
        if (isMedia) add("Mídia" to "media")
        if (isAdmin) add("Cherry Blossom" to "cherry")
        add("Patamar" to "rank")
    }
    var tab by remember(account?.uniqueUUID) { mutableStateOf("battle") }
    val clock = rememberDrawClock()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tabs.forEach { (label, key) -> Chip(label, selected = tab == key) { tab = key } }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                "media" -> PlayerCardView(account, CardStyle.Media, seconds, days, color, photo, clock)
                "cherry" -> PlayerCardView(account, CardStyle.Cherry, seconds, days, color, photo, clock)
                "rank" -> RankedView(seconds, color, photo, clock)
                else -> PlayerCardView(account, CardStyle.Battle, seconds, days, color, photo, clock)
            }
        }
        if (mine) {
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
}

/** The back of a card: the color of choice and the photo (if any) with a veil over it */
@Composable
private fun CardBackdrop(colors: List<Color>, photo: String?) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors)))
    photo?.let { path ->
        AsyncImage(
            model = File(path),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
    }
}

@Composable
private fun PlayerCardView(
    account: Account?,
    style: CardStyle,
    seconds: Long,
    days: Int,
    color: Int,
    photo: String?,
    clock: androidx.compose.runtime.MutableLongState
) {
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
    val level = plagTierOf(seconds)
    val tier = PlagTiers[level]
    val next = PlagTiers.getOrNull(level + 1)
    var turn by remember { mutableFloatStateOf(0f) }
    val colors = when (style) {
        CardStyle.Battle -> Backgrounds[color % Backgrounds.size]
        CardStyle.Media -> listOf(Color(0xFF2A0A3A), Color(0xFF0A0214))
        CardStyle.Cherry -> listOf(Color(0xFF5A1230), Color(0xFF1A0510))
    }
    val accent = when (style) {
        CardStyle.Battle -> tier.first
        CardStyle.Media -> Color(0xFFFF7A93)
        CardStyle.Cherry -> Color(0xFFFFB7D0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .drawWithContent {
                drawContent()
                when (style) {
                    CardStyle.Battle -> drawTierFrame(level, clock.longValue)
                    CardStyle.Media -> drawMediaFrame(clock.longValue)
                    CardStyle.Cherry -> drawCherryFrame(clock.longValue)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, amount ->
                    change.consume()
                    turn += amount * 0.012f
                }
            }
    ) {
        CardBackdrop(colors, photo)
        //the scenery of the card: clouds, rays and embers (Netherite and above), stage lights, or cherry blossoms
        when (style) {
            CardStyle.Battle -> if (level >= PLAG_RICH_TIER) Canvas(Modifier.fillMaxSize()) { drawTierAtmosphere(level, clock.longValue) }
            CardStyle.Media -> Canvas(Modifier.fillMaxSize()) { drawMediaAtmosphere(clock.longValue) }
            CardStyle.Cherry -> Canvas(Modifier.fillMaxSize()) { drawCherryAtmosphere(clock.longValue) }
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
                val center = Offset(size.width / 2f, size.height / 2f)
                val r = size.height * 0.40f
                when (style) {
                    CardStyle.Battle -> drawTierBadge(level, center, r, clock.longValue)
                    CardStyle.Media -> drawMediaBadge(center, r, clock.longValue)
                    CardStyle.Cherry -> drawCherryBadge(center, r, clock.longValue)
                }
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
                text = when (style) {
                    CardStyle.Battle -> "Prestígio ${tier.name}" + (account?.let { " • ${typeOf(it)}" } ?: "")
                    CardStyle.Media -> "Criador de conteúdo • Prestígio ${tier.name}"
                    CardStyle.Cherry -> "Administrador • Cherry Blossom"
                },
                color = accent,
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
                drawRoundRect(accent, size = Size(size.width * part, size.height), cornerRadius = corner)
            }
            Text(
                text = if (next == null) "Prestígio máximo" else "Faltam ${(next.hours - seconds / 3600).coerceAtLeast(1)} h para ${next.name}",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 12.sp,
                style = TextStyle(shadow = Shade)
            )
        }
    }
}

/** The tier like the ranked screen of a game: the background, the badge in the middle and the bar of the tier at the bottom */
@Composable
private fun RankedView(
    seconds: Long,
    color: Int,
    photo: String?,
    clock: androidx.compose.runtime.MutableLongState
) {
    val level = plagTierOf(seconds)
    val tier = PlagTiers[level]
    val next = PlagTiers.getOrNull(level + 1)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .drawWithContent {
                drawContent()
                drawTierFrame(level, clock.longValue)
            }
    ) {
        CardBackdrop(Backgrounds[color % Backgrounds.size], photo)
        Canvas(Modifier.fillMaxSize()) { drawTierAtmosphere(level, clock.longValue) }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(190.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            //the big badge in the middle
            Canvas(Modifier.weight(1f).fillMaxWidth()) {
                val r = minOf(size.width * 0.15f, size.height * 0.30f)
                drawTierBadge(level, Offset(size.width / 2f, size.height / 2f), r, clock.longValue)
            }
            Text(
                text = tier.name.uppercase(),
                color = tier.first,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                style = TextStyle(shadow = Shade)
            )
            Text(
                text = plagHoursText(seconds) + " jogadas",
                color = Color.White,
                fontSize = 13.sp,
                style = TextStyle(shadow = Shade)
            )
            //all the tiers in a row: the ones reached are lit and the one of the player has a ring
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                PlagTiers.forEachIndexed { index, item ->
                    Canvas(
                        Modifier
                            .weight(1f)
                            .height(34.dp)
                            .alpha(if (index <= level) 1f else 0.3f)
                    ) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = minOf(size.width, size.height) * 0.30f
                        drawTierBadge(index, c, r, -1L)
                        if (index == level) {
                            drawCircle(item.first, r * 1.45f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                        }
                    }
                }
            }
            //the bar of the tier: the badge of now, the bar that fills and the badge of the next one
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TierBadge(level, 34)
                Canvas(Modifier.weight(1f).height(18.dp)) {
                    val part = if (next == null) 1f
                    else ((seconds - tier.hours * 3600f) / ((next.hours - tier.hours) * 3600f)).coerceIn(0f, 1f)
                    val corner = CornerRadius(size.height / 2f)
                    drawRoundRect(Color.Black.copy(alpha = 0.6f), cornerRadius = corner)
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(tier.second, tier.first, next?.first ?: tier.first)),
                        size = Size(size.width * part, size.height),
                        cornerRadius = corner
                    )
                    //a light that runs along the bar
                    val x = (clock.longValue % 2200L) / 2200f * size.width * part
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.White.copy(alpha = 0.5f), Color.Transparent),
                            startX = x - 30.dp.toPx(),
                            endX = x + 30.dp.toPx()
                        ),
                        size = Size(size.width * part, size.height),
                        cornerRadius = corner
                    )
                    drawRoundRect(Color.White.copy(alpha = 0.8f), cornerRadius = corner, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                }
                if (next != null) TierBadge(level + 1, 34) else TierBadge(level, 34)
            }
            Text(
                text = if (next == null) "Patamar máximo" else "${seconds / 3600} / ${next.hours} h • faltam ${(next.hours - seconds / 3600).coerceAtLeast(1)} h para ${next.name}",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(shadow = Shade)
            )
        }
    }
}
