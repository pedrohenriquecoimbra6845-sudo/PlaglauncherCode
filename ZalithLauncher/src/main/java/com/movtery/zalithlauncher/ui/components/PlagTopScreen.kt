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
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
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
import com.movtery.zalithlauncher.game.account.AccountType
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.PlagPlayTime
import com.movtery.zalithlauncher.tokito.PlagTopOnline
import com.movtery.zalithlauncher.sponsor.SponsorPlanEffect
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

private val Shade = Shadow(Color.Black, Offset(0f, 2f), 8f)

/** Offline, Microsoft or authentication server: what kind of account it is */
private fun typeOf(account: Account): String = when {
    account.isMicrosoftAccount() -> "Microsoft"
    account.isTokiAuthAccount() -> "TokiAuth"
    account.isAuthServerAccount() -> "Servidor de autenticação"
    else -> "Offline"
}

/** The accounts that come from the server (not from this phone) have this start in the ID */
private const val REMOTE_PREFIX = "remote:"

/** Top players (beta) on one side and the cards of the player on the other */
@Composable
fun PlagTopDialog(onDismiss: () -> Unit) {
    val current by AccountsManager.currentAccountFlow.collectAsStateWithLifecycle()
    val context = LocalContext.current
    //the first version kept one color and one photo for everybody: they go to the account in use (once)
    remember(current?.uniqueUUID) { PlagCardPrefs.migrate(PlagCardPrefs.open(context), current?.uniqueUUID) }
    //the voice of the phone (it says the name of the rank in English) only runs while this window is open
    DisposableEffect(Unit) {
        PlagUiSounds.preloadVoice(context)
        onDispose { PlagUiSounds.releaseVoice() }
    }
    //the first time: asks if the player wants to be in the Top online (nothing is sent before the answer)
    var askTop by remember { mutableStateOf(!AllSettings.plagTopOnlineAsked.getValue()) }
    if (askTop) {
        SimpleAlertDialog(
            title = "Participar do Top online?",
            text = "Se você aceitar, o launcher manda ao servidor do Plag só o apelido, o tipo da conta (offline, Microsoft...) e as horas e dias jogados. " +
                "Nunca manda token, e-mail nem senha. Assim você aparece no Top de todo mundo, mesmo em versões diferentes, e vê os outros jogadores. " +
                "Também deixa um apelido offline com senha bloqueado em outros aparelhos. Dá para desligar quando quiser, aqui no Top ou em Ajustes.",
            confirmText = "Participar",
            dismissText = "Agora não",
            onConfirm = {
                AllSettings.plagTopOnline.save(true)
                AllSettings.plagTopOnlineAsked.save(true)
                askTop = false
            },
            onDismiss = {
                AllSettings.plagTopOnlineAsked.save(true)
                askTop = false
            }
        )
    }
    //the player that was touched in the list: its stats appear on the left and its cards on the right
    var selected by remember { mutableStateOf<Account?>(null) }
    PlagOverlayOpenSound()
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
/** The head of a player (face and hat layer, cut out of its skin), with a dark border like the rest of the cartoon */
@Composable
private fun PlayerHead(account: Account?, edge: Dp, modifier: Modifier = Modifier) {
    val player = remember(account) { account?.let { runCatching { TokitoSystemInfo.player(it) }.getOrNull() } }
    val skin = rememberLoadingSkin(player?.skinPath, player?.slimHint)
    Canvas(modifier.size(edge)) {
        val scale = skin.scale
        val face = IntSize(8 * scale, 8 * scale)
        val target = IntSize(size.width.toInt(), size.height.toInt())
        drawImage(skin.image, IntOffset(8 * scale, 8 * scale), face, dstSize = target, filterQuality = FilterQuality.None)
        drawImage(skin.image, IntOffset(40 * scale, 8 * scale), face, dstSize = target, filterQuality = FilterQuality.None)
        val line = 2.dp.toPx()
        drawRect(
            color = Color(0xFF140A28),
            topLeft = Offset(line / 2f, line / 2f),
            size = Size(size.width - line, size.height - line),
            style = androidx.compose.ui.graphics.drawscope.Stroke(line)
        )
    }
}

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
    //the Top online: the players that the server knows (only when the player accepted)
    val online = AllSettings.plagTopOnline.state
    val remote by PlagTopOnline.players.collectAsStateWithLifecycle()
    val onlineState by PlagTopOnline.state.collectAsStateWithLifecycle()
    LaunchedEffect(online) {
        if (online) PlagTopOnline.reportIfDue()
        PlagTopOnline.refresh()
    }
    //every account of this phone with what it played (offline, Microsoft or authentication server), and the players of the server
    val rows = remember(accounts, byDays, remote, online) {
        val local = accounts.map { Triple(it, PlagPlayTime.secondsOf(it.uniqueUUID), PlagPlayTime.daysOf(it.uniqueUUID)) }
        val known = accounts.map { it.username.lowercase() }.toSet()
        val extra = if (online) {
            remote.filter { it.name.lowercase() !in known }.map { entry ->
                val tag = when (entry.type) {
                    "offline" -> AccountType.LOCAL.tag
                    "microsoft" -> AccountType.MICROSOFT.tag
                    "tokiauth" -> AccountType.TOKIAUTH.tag
                    else -> null
                }
                Triple(Account(uniqueUUID = REMOTE_PREFIX + entry.name.lowercase(), username = entry.name, accountType = tag), entry.seconds, entry.days)
            }
        } else {
            emptyList()
        }
        (local + extra).sortedByDescending { if (byDays) it.third.toLong() else it.second }
    }
    val mySeconds = remember(current) { current?.let { PlagPlayTime.secondsOf(it.uniqueUUID) } ?: 0L }
    val context = LocalContext.current
    val prefs = remember(context) { PlagCardPrefs.open(context) }
    //goes up when the effect of the card in the Top is changed, so the rows are read again
    var effectRev by remember { mutableIntStateOf(0) }
    //the effects of the sponsors only run while there is a row that uses them, and they share one clock
    val anyTop = rows.any { PlagRoles.hasTopCard(it.first.username) }
    val drawClock = if (anyTop) rememberDrawClock() else null
    val sponsorClock = drawClock?.let { c -> remember(c) { SponsorEffectClock(derivedStateOf { c.longValue * 1_000_000L }) } }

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
            Chip(if (online) "Top online: ligado" else "Top online: desligado", selected = online) {
                AllSettings.plagTopOnlineAsked.save(true)
                AllSettings.plagTopOnline.save(!online)
            }
        }
        if (online) {
            Text(
                text = when (onlineState) {
                    PlagTopOnline.State.LOADING -> "Top online: buscando os jogadores..."
                    PlagTopOnline.State.OK -> "Top online: ${remote.size} jogador(es) no servidor."
                    PlagTopOnline.State.NO_SERVER -> "Top online: ainda não tem servidor configurado (o dono do Plag precisa publicar o servidor)."
                    PlagTopOnline.State.ERROR -> "Top online: não deu para falar com o servidor (sem internet?)."
                    PlagTopOnline.State.OFF -> ""
                },
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
        }
        //only the administrator and the developer have a card in the Top, and they choose which effect of the sponsors it has
        val me = current
        if (me != null && PlagRoles.hasTopCard(me.username)) {
            val chosen = remember(me.uniqueUUID, effectRev) { PlagCardPrefs.topEffect(prefs, me.uniqueUUID).coerceAtLeast(0) % TopEffects.size }
            Text(text = "Seu cartão no Top (Admin e Desenvolvedor)", color = Color(0xFFFFD54A), fontSize = 12.sp, fontWeight = FontWeight.Black)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TopEffectNames.forEachIndexed { index, label ->
                    Chip(label, selected = chosen == index) {
                        PlagCardPrefs.setTopEffect(prefs, me.uniqueUUID, index)
                        effectRev++
                    }
                }
            }
        }
        if (rows.isEmpty()) {
            Text(text = "Nenhuma conta neste launcher ainda.", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
        }
        rows.forEachIndexed { index, (account, seconds, days) ->
            val mine = account.uniqueUUID == current?.uniqueUUID
            val effect = if (sponsorClock != null && PlagRoles.hasTopCard(account.username)) {
                remember(account.uniqueUUID, effectRev) {
                    TopEffects[PlagCardPrefs.topEffect(prefs, account.uniqueUUID).coerceAtLeast(0) % TopEffects.size]
                }
            } else {
                null
            }
            if (effect != null && sponsorClock != null) {
                //the card of the sponsors: the effect behind the row
                SponsorEffectBox(
                    effect = effect,
                    clock = sponsorClock,
                    seed = account.username.hashCode(),
                    outsideColor = Color.Black,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { if (!account.uniqueUUID.startsWith(REMOTE_PREFIX)) onSelect(account) }
                ) {
                    RankRowContent(index, account, seconds, days, mine, byDays, sponsor = true)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (mine) Color(0x33FFD54A) else Color.White.copy(alpha = 0.10f))
                        .clickable { if (!account.uniqueUUID.startsWith(REMOTE_PREFIX)) onSelect(account) }
                ) {
                    RankRowContent(index, account, seconds, days, mine, byDays, sponsor = false)
                }
            }
        }
        Text(
            text = "Toque no nome de uma conta deste celular para ver o celular, o tempo de jogo e os cartões. Com o Top online ligado aparecem também os jogadores do servidor do Plag (de qualquer versão do Minecraft); esses só mostram o tempo.",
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
        //the card in use and the one that was touched move; the others stay still (the smoke of nine cards at once would be heavy)
        var pickedTier by remember { mutableIntStateOf(-1) }
        val tierClock = rememberDrawClock()
        PlagTiers.indices.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { index ->
                    PlagTierCard(
                        level = index,
                        reached = index <= myTier,
                        current = index == myTier,
                        hoursLeft = (PlagTiers[index].hours - mySeconds / 3600).coerceAtLeast(1),
                        animated = index == myTier || index == pickedTier,
                        clock = tierClock,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            pickedTier = index
                            PlagUiSounds.rank(context, index)
                        }
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}


/** A text of the row: it takes the color of the effect (readable over it) when the row is a card of the sponsors */
@Composable
private fun RankText(
    text: String,
    sponsor: Boolean,
    color: Color,
    fontSize: TextUnit,
    weight: FontWeight,
    modifier: Modifier = Modifier,
    alpha: Float = 1f
) {
    if (sponsor) {
        SponsorText(text, modifier, TextStyle(fontSize = fontSize, fontWeight = weight), alpha)
    } else {
        Text(
            text = text,
            modifier = modifier,
            color = color.copy(alpha = alpha),
            fontSize = fontSize,
            fontWeight = weight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RankRowContent(index: Int, account: Account, seconds: Long, days: Int, mine: Boolean, byDays: Boolean, sponsor: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RankText("#${index + 1}", sponsor, Color(0xFFFFD54A), 13.sp, FontWeight.Black)
        TierBadge(plagTierOf(seconds), 30)
        PlayerHead(account, 30.dp)
        Column(modifier = Modifier.weight(1f)) {
            RankText(account.username, sponsor, Color.White, 14.sp, FontWeight.Bold)
            RankText(typeOf(account) + if (mine) " • você" else "", sponsor, Color.White, 11.sp, FontWeight.Normal, alpha = 0.7f)
            RankText("Jogou " + lastPlayedText(PlagPlayTime.lastPlayed(account.uniqueUUID)), sponsor, Color.White, 10.sp, FontWeight.Normal, alpha = 0.6f)
        }
        Column(horizontalAlignment = Alignment.End) {
            RankText(if (byDays) "$days dias" else plagHoursText(seconds), sponsor, Color.White, 13.sp, FontWeight.Bold)
            RankText(if (byDays) plagHoursText(seconds) else "$days dias", sponsor, Color.White, 11.sp, FontWeight.Normal, alpha = 0.7f)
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
            PlayerHead(account, 38.dp)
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
        StatLine("Cartão em uso", remember(account) { equippedCard(context, account).title })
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

private enum class CardStyle(val key: String, val label: String, val title: String) {
    Battle("battle", "Cartão", "Cartão de Batalha"),
    Media("media", "Mídia", "Cartão de Mídia"),
    Cherry("cherry", "Cherry Blossom", "Cherry Blossom");

    companion object {
        fun of(key: String?): CardStyle = entries.firstOrNull { it.key == key } ?: Battle
    }
}

/** The effects of the sponsors (Patrocínio) that the row of a developer or administrator can have in the Top, and their names */
private val TopEffects = listOf(
    SponsorPlanEffect.LAPIS,
    SponsorPlanEffect.RED_CAT_HAT,
    SponsorPlanEffect.GOLDEN_TOKEN,
    SponsorPlanEffect.EMERALD
)
private val TopEffectNames = listOf("Lápis-lazúli", "Chapéu vermelho", "Ficha dourada", "Esmeralda")
/** The cards a player can have: everybody has the Battle card; the others come with the role */
private fun cardsOf(name: String?): List<CardStyle> = buildList {
    add(CardStyle.Battle)
    if (PlagRoles.isMedia(name)) add(CardStyle.Media)
    if (PlagRoles.isAdmin(name)) add(CardStyle.Cherry)
}

/** The card in use of an account: the one it chose (and still has the right to), or the Battle card */
private fun equippedCard(context: Context, account: Account): CardStyle {
    val key = PlagCardPrefs.style(PlagCardPrefs.open(context), account.uniqueUUID)
    return cardsOf(account.username).firstOrNull { it.key == key } ?: CardStyle.Battle
}

/**
 * The cards of a player in tabs. The card in use (★) opens first and is what the others see; for the player in use,
 * a choice (card, scenery, photo, effect) is saved at once and stays after leaving.
 */
@Composable
private fun PlayerPane(account: Account?, mine: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember(context) { PlagCardPrefs.open(context) }
    val id = account?.uniqueUUID
    //goes up when something is saved, so what is shown is read again
    var saved by remember { mutableIntStateOf(0) }
    val cards = remember(account?.username) { cardsOf(account?.username) }
    val equipped = remember(id, saved, cards) {
        val key = PlagCardPrefs.style(prefs, id)
        cards.firstOrNull { it.key == key } ?: CardStyle.Battle
    }
    val sceneIndex = remember(id, saved) { PlagCardPrefs.scene(prefs, id) }
    val photo = remember(id, saved) { PlagCardPrefs.photo(prefs, id) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val owner = id
        if (uri != null && owner != null) {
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
                    PlagCardPrefs.setPhoto(prefs, owner, path)
                    saved++
                }
            }
        }
    }

    val seconds = remember(account) { account?.let { PlagPlayTime.secondsOf(it.uniqueUUID) } ?: 0L }
    val days = remember(account) { account?.let { PlagPlayTime.daysOf(it.uniqueUUID) } ?: 0 }
    var tab by remember(id) { mutableStateOf(equipped.key) }
    val clock = rememberDrawClock()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cards.forEach { card ->
                Chip((if (card == equipped) "★ " else "") + card.label, selected = tab == card.key) {
                    tab = card.key
                    PlagUiSounds.pageIn(context)
                }
            }
            Chip("Patamar", selected = tab == "rank") {
                tab = "rank"
                PlagUiSounds.pageIn(context)
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (tab == "rank") {
                RankedView(seconds, sceneIndex, photo, clock)
            } else {
                PlayerCardView(account, CardStyle.of(tab), seconds, days, sceneIndex, photo, clock)
            }
        }
        if (mine && id != null) {
            val shown = cards.firstOrNull { it.key == tab }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (shown != null) {
                    if (shown == equipped) {
                        Chip("✓ Cartão em uso", selected = true) {}
                    } else {
                        Chip("Usar este cartão", selected = false) {
                            PlagCardPrefs.setStyle(prefs, id, shown.key)
                            saved++
                        }
                    }
                }
                if (shown == null || shown == CardStyle.Battle) {
                    Chip("Cenário: ${CartoonScenes[sceneIndex % CartoonScenes.size].name}", selected = false) {
                        PlagCardPrefs.setScene(prefs, id, (sceneIndex + 1) % CartoonScenes.size)
                        saved++
                    }
                }
                Chip("Escolher foto", selected = false) { picker.launch(arrayOf("image/*")) }
                if (photo != null) {
                    Chip("Tirar foto", selected = false) {
                        PlagCardPrefs.setPhoto(prefs, id, null)
                        saved++
                    }
                }
            }
        }
    }
}

/** A photo of choice behind the card, with a veil over it (the scenery is drawn when there is no photo) */
@Composable
private fun CardBackdrop(photo: String?) {
    photo ?: return
    AsyncImage(
        model = File(photo),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
}

@Composable
private fun PlayerCardView(
    account: Account?,
    style: CardStyle,
    seconds: Long,
    days: Int,
    sceneIndex: Int,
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
    val scene = when (style) {
        CardStyle.Battle -> CartoonScenes[sceneIndex % CartoonScenes.size]
        CardStyle.Media -> MediaScene
        CardStyle.Cherry -> CherryScene
    }
    val accent = when (style) {
        CardStyle.Battle -> tier.first
        CardStyle.Media -> Color(0xFFFF7A93)
        CardStyle.Cherry -> Color(0xFFFFB7D0)
    }
    val plate = when (style) {
        CardStyle.Battle -> listOf(tier.first, tier.second)
        CardStyle.Media -> listOf(Color(0xFFFF7A93), Color(0xFFB0307A))
        CardStyle.Cherry -> listOf(Color(0xFFFFB7D0), Color(0xFFD9577F))
    }
    val name = account?.username

    //everything that is over the scenery: the texts, the badge, the player and the cape
    val overlay: @Composable BoxScope.() -> Unit = {
        //soft dark bands behind the texts, so they can be read over any photo
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(130.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Transparent)))
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(120.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.50f))))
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
                CartoonText(text = "Capa", fontSize = 10.sp, outlineWidth = 4f)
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Canvas(Modifier.size(width = 140.dp, height = 62.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val r = size.height * 0.40f
                when (style) {
                    CardStyle.Battle -> drawTierBadge(level, center, r, clock.longValue)
                    CardStyle.Media -> drawMediaBadge(center, r, clock.longValue)
                    CardStyle.Cherry -> drawCherryBadge(center, r, clock.longValue)
                }
            }
            CartoonPlate(plate) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerHead(account, 22.dp)
                    CartoonText(text = name ?: "Sem conta", fontSize = 17.sp)
                }
            }
            CartoonText(
                text = when (style) {
                    CardStyle.Battle -> "Prestígio ${tier.name}" + (account?.let { " • ${typeOf(it)}" } ?: "")
                    CardStyle.Media -> "Criador de conteúdo • Prestígio ${tier.name}"
                    CardStyle.Cherry -> "Administrador • Cherry Blossom"
                },
                fontSize = 11.sp,
                color = accent,
                outlineWidth = 5f
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            CartoonText(text = plagHoursText(seconds) + " jogadas", fontSize = 15.sp)
            CartoonText(text = "$days dias jogados", fontSize = 12.sp, outlineWidth = 5f)
            Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                val part = if (next == null) 1f
                else ((seconds - tier.hours * 3600f) / ((next.hours - tier.hours) * 3600f)).coerceIn(0f, 1f)
                val inset = 2.dp.toPx()
                val inner = Size(size.width - inset * 2f, size.height - inset * 2f)
                val innerCorner = CornerRadius(inner.height / 2f)
                drawRoundRect(color = Color(0xFF120A26), cornerRadius = CornerRadius(size.height / 2f))
                drawRoundRect(color = Color.White.copy(alpha = 0.25f), topLeft = Offset(inset, inset), size = inner, cornerRadius = innerCorner)
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(tier.second, accent)),
                    topLeft = Offset(inset, inset),
                    size = Size(inner.width * part, inner.height),
                    cornerRadius = innerCorner
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.35f),
                    topLeft = Offset(inset + 2.dp.toPx(), inset + 1.dp.toPx()),
                    size = Size((inner.width * part - 4.dp.toPx()).coerceAtLeast(0f), inner.height * 0.35f),
                    cornerRadius = innerCorner
                )
            }
            CartoonText(
                text = if (next == null) "Prestígio máximo" else "Faltam ${(next.hours - seconds / 3600).coerceAtLeast(1)} h para ${next.name}",
                fontSize = 11.sp,
                outlineWidth = 5f
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .drawWithContent {
                drawContent()
                drawCartoonFrame(clock.longValue, accent)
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
        CardBackdrop(photo)
        //the scenery of the card: sky, sun or moon, clouds, hills; and the glow, rays and embers of the tier or of the role
        Canvas(Modifier.fillMaxSize()) {
            drawCartoonScene(scene, clock.longValue, sky = photo == null)
            if (photo == null) drawCartoonPlatform(scene.outline)
            when (style) {
                CardStyle.Battle -> drawTierAtmosphere(level, clock.longValue)
                CardStyle.Media -> drawMediaAtmosphere(clock.longValue)
                CardStyle.Cherry -> drawCherryAtmosphere(clock.longValue)
            }
        }
        overlay()
    }
}

/** The tier like the ranked screen of a game: the background, the badge in the middle and the bar of the tier at the bottom */
@Composable
private fun RankedView(
    seconds: Long,
    sceneIndex: Int,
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
                drawCartoonFrame(clock.longValue, tier.first)
                drawTierFrame(level, clock.longValue)
            }
    ) {
        CardBackdrop(photo)
        Canvas(Modifier.fillMaxSize()) {
            drawCartoonScene(CartoonScenes[sceneIndex % CartoonScenes.size], clock.longValue, sky = photo == null)
            drawTierAtmosphere(level, clock.longValue)
        }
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
            CartoonText(text = tier.name.uppercase(), fontSize = 26.sp, color = tier.first, outlineWidth = 10f)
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
