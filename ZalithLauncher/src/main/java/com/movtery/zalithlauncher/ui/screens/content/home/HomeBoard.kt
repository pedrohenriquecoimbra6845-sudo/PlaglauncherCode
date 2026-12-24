/*
 * Tokito Launcher
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com>, the Tokito Launcher creators and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */


package com.movtery.zalithlauncher.ui.screens.content.home

import android.app.ActivityManager
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.ContentScale
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.TokitoNotices
import com.movtery.zalithlauncher.tokito.TokitoPackInfo
import com.movtery.zalithlauncher.tokito.TokitoUpdates
import com.movtery.zalithlauncher.tokito.music.TokitoMusic
import com.movtery.zalithlauncher.ui.components.music.TrackCover
import com.movtery.zalithlauncher.ui.components.music.trackTitleText
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.theme.launcherButtonPanel
import com.movtery.zalithlauncher.ui.theme.launcherButtonShape
import com.movtery.zalithlauncher.ui.theme.plagOptionFill
import com.movtery.zalithlauncher.ui.theme.PlagCorners
import com.movtery.zalithlauncher.ui.theme.tokitoPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** The space between the pieces of the board */
private val BoardGap = 10.dp

/** The PLAY card never gets narrower than this */
private val MinHeroWidth = 168.dp

/** Height of the PLAY card, in widths (3D character, name and the PLAY button fit in it) */
private const val HeroHeightRatio = 1.45f

/** Width / height of the horizontal Mini Wallpaper */
private const val WideAspect = 1.6f

/** Below this width the board is stacked (a phone held in portrait) */
private val CompactBelow = 600.dp

/** Height of a big tile when the board is stacked */
private val CompactBigTileHeight = 96.dp

/** The tiles that the board shows as big ones (the strip does not repeat them) */
private val BigKeys = setOf("notices", "updates", "music", "stats")

/** Different geometric shapes for the big tiles (a leaf, two cut corners, the other cut corners, the leaf turned around) */
private val BigShapes: List<Shape> = listOf(
    RoundedCornerShape(topStart = 28.dp, topEnd = 8.dp, bottomEnd = 28.dp, bottomStart = 8.dp),
    CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp),
    CutCornerShape(topEnd = 20.dp, bottomStart = 20.dp),
    RoundedCornerShape(topStart = 8.dp, topEnd = 28.dp, bottomEnd = 8.dp, bottomStart = 28.dp)
)

/** And for the small ones */
private val SmallShapes: List<Shape> = listOf(
    RoundedCornerShape(PlagCorners.of(16.dp)),
    CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
    RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
    CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
)

/** One big tile of the board */
private class BigTile(
    val iconRes: Int,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
    val badge: Int = 0,
    val dot: Boolean = false,
    val content: @Composable () -> Unit = {}
)

/**
 * Plag OverFix: the new home screen. Everything is in one column that the player scrolls up and down.
 *
 * - First row: the vertical Mini Wallpaper (left), four big tiles (music, updated modpacks, news and the phone specs) and
 *   the PLAY card (right).
 * - Second row: the play time and the other tiles of the player (library, skins, chat, Discord, cards...), and the horizontal
 *   Mini Wallpaper, with the title and the warrior phrases, right below the PLAY card with the same width.
 * - On a narrow screen (a phone in portrait) the pieces are stacked in one column.
 *
 * The tiles are the same ones of the strip, in the order that the player chose, and open the same windows.
 *
 * @param hero draws the PLAY card with the given size
 * @param tilesModifier goes on the area of the small tiles (the guide points at it)
 */
@Composable
fun HomeBoard(
    isVisible: Boolean,
    onOpenLibrary: (HomeLibraryCategory) -> Unit,
    onOpenModpackPage: (TokitoPackInfo) -> Unit,
    onOpenWallpaperSettings: () -> Unit,
    onOpenAllCards: () -> Unit,
    onCustomize: () -> Unit,
    hero: @Composable (width: Dp, height: Dp) -> Unit,
    modifier: Modifier = Modifier,
    tilesModifier: Modifier = Modifier,
    onLaunchGame: (com.movtery.zalithlauncher.game.version.installed.Version) -> Unit = {},
    onOpenLayouts: () -> Unit = {}
) {
    HomeTilesHost(
        onOpenLibrary = onOpenLibrary,
        onOpenModpackPage = onOpenModpackPage,
        onOpenWallpaperSettings = onOpenWallpaperSettings,
        onOpenAllCards = onOpenAllCards,
        onCustomize = onCustomize
    ) { tiles, _, openDialog ->
        HomeBoardContent(
            tiles = tiles,
            openDialog = openDialog,
            isVisible = isVisible,
            onOpenWallpaperSettings = onOpenWallpaperSettings,
            hero = hero,
            modifier = modifier,
            tilesModifier = tilesModifier,
            onLaunchGame = onLaunchGame,
            onOpenLayouts = onOpenLayouts
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeBoardContent(
    tiles: List<StripTile>,
    openDialog: (StripDialog) -> Unit,
    isVisible: Boolean,
    onOpenWallpaperSettings: () -> Unit,
    hero: @Composable (Dp, Dp) -> Unit,
    modifier: Modifier,
    tilesModifier: Modifier,
    onLaunchGame: (com.movtery.zalithlauncher.game.version.installed.Version) -> Unit,
    onOpenLayouts: () -> Unit
) {
    val updates by TokitoUpdates.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val homeUpdateIcons = remember(updates) {
        val changed = updates.mine
            .asSequence()
            .filter { it.hasUpdate }
            .take(2)
            .mapNotNull { it.pack.iconUrl?.takeIf(String::isNotBlank) }
            .toList()
        val recent = if (changed.isEmpty()) {
            updates.recent
                .asSequence()
                .take(2)
                .mapNotNull { it.iconUrl?.takeIf(String::isNotBlank) }
                .toList()
        } else {
            emptyList()
        }
        (changed + recent).distinct()
    }
    LaunchedEffect(homeUpdateIcons) {
        val imageLoader = SingletonImageLoader.get(context)
        homeUpdateIcons.forEach { imageUrl ->
            imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(96)
                    .build()
            )
        }
    }
    val latestNotice by TokitoNotices.latest.collectAsStateWithLifecycle()
    val lastSeenNotice = AllSettings.tokitoLastNoticeId.state
    val playedMs = AllSettings.statsPlayedMs.state
    val noticeIsNew = latestNotice?.let { it.id > lastSeenNotice } == true
    val tallOn = homeBoardWallpaperOn(tall = true)
    val wideOn = homeBoardWallpaperOn(tall = false)

    val phoneName = remember {
        val maker = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        "$maker ${Build.MODEL.orEmpty()}".trim()
    }
    val hours = (playedMs / 3_600_000L).toInt()
    val minutes = ((playedMs / 60_000L) % 60L).toInt()

    val big = listOf(
        BigTile(
            iconRes = R.drawable.ic_tk_music_note,
            title = stringResource(R.string.home_board_music),
            subtitle = stringResource(R.string.home_board_music_sub),
            onClick = { openDialog(StripDialog.MUSIC) },
            content = { MusicTileContent() }
        ),
        BigTile(
            iconRes = R.drawable.ic_update,
            title = stringResource(R.string.home_modpacks_updated),
            subtitle = if (updates.updateCount > 0) {
                stringResource(R.string.home_board_updates_some, updates.updateCount)
            } else {
                stringResource(R.string.home_board_updates_none)
            },
            onClick = { openDialog(StripDialog.UPDATES) },
            badge = updates.updateCount,
            content = {
                val visiblePacks = updates.mine.filter { it.hasUpdate }.take(2)
                val rows = if (visiblePacks.isNotEmpty()) visiblePacks.map { it.pack to it.installedName } else updates.recent.take(2).map { it to it.title }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    rows.forEach { (pack, displayName) ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            AsyncImage(model = pack.iconUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(32.dp).clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = displayName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(text = if (pack.latestVersionName != null) "Atualização: ${pack.latestVersionName}" else "Atualizado: " + java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(java.util.Date(pack.updatedMs)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (rows.isEmpty()) Text(text = if (updates.checking) "Verificando atualizações..." else if (updates.failed) "Não foi possível verificar agora" else "Nenhum modpack atualizado encontrado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
        ),
        BigTile(
            iconRes = R.drawable.ic_tk_speed,
            title = stringResource(R.string.home_board_phone),
            subtitle = phoneName,
            onClick = {},
            content = { DeviceSpecsTileContent(phoneName) }
        ),
        BigTile(
            iconRes = R.drawable.ic_chat_info,
            title = stringResource(R.string.home_board_news),
            subtitle = latestNotice?.title ?: stringResource(R.string.home_board_news_sub),
            onClick = { openDialog(StripDialog.NOTICES) },
            dot = noticeIsNew,
            content = {
                val message = latestNotice?.message ?: stringResource(R.string.home_board_news_sub)
                Text(
                    modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                    text = message.replace("\n", " "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        )
    )
    val timeTile = BigTile(
        iconRes = R.drawable.ic_tk_speed,
        title = stringResource(R.string.home_board_time),
        subtitle = stringResource(R.string.home_board_time_value, hours, minutes),
        onClick = { openDialog(StripDialog.STATS) }
    )
    //the stream moved to the settings of the launcher; the tiles of the big ones are not repeated
    val restTiles = remember(tiles) { tiles.filter { it.key !in BigKeys && it.key != "stream" } }

    val boardScrollState = rememberScrollState()

    BoxWithConstraints(modifier = modifier) {
        // Plag Launcher: keep the PLAY card at the reference size (453 screen pixels).
        val chosen = with(LocalDensity.current) { 453.toDp() }
        val boardMaxWidth = maxWidth
        val compact = boardMaxWidth < CompactBelow
        val heroLimit = if (compact) maxWidth else maxWidth * 0.34f
        val heroWidth = chosen.coerceAtLeast(MinHeroWidth).coerceAtMost(heroLimit)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScrollWithBar(boardScrollState),
            verticalArrangement = Arrangement.spacedBy(BoardGap)
        ) {
            // PlagPunk Pre-Beta identity strip; uses the active theme palette.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp)
                    )
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "PLAGPUNK // PRE-BETA",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "NEON INTERFACE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (!compact) {
                val heroHeight = heroWidth * HeroHeightRatio

                //first row: vertical wallpaper | four big tiles | PLAY card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight),
                    horizontalArrangement = Arrangement.spacedBy(BoardGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Restore the vertical Mini Wallpaper to the left side of the PLAY board.
                    if (tallOn) {
                        val tallWidth = homeBoardWallpaperWidth(tall = true, height = heroHeight)
                        HomeBoardWallpaper(
                            tall = true,
                            frameWidth = tallWidth,
                            frameHeight = heroHeight,
                            visible = isVisible,
                            modifier = Modifier.clip(RoundedCornerShape(18.dp)),
                            onClick = onOpenWallpaperSettings
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(BoardGap)
                    ) {
                        BigRow(big[0], BigShapes[0], big[1], BigShapes[1], Modifier.weight(1f))
                        // Novidades stays on the right side of the lower button row.
                        BigRow(big[2], BigShapes[2], big[3], BigShapes[3], Modifier.weight(1f))
                    }
                    Box(
                        modifier = Modifier
                            .width(heroWidth)
                            .fillMaxHeight()
                    ) {
                        hero(heroWidth, heroHeight)
                    }
                }

                // The horizontal Mini Wallpaper is anchored directly below the PLAY card.
                // This avoids the old three-column squeeze, exposed gaps and overlap with Copyright.
                val splitIndex = (restTiles.size + 1) / 2
                val leftTiles = restTiles.take(splitIndex)
                val rightTiles = restTiles.drop(splitIndex)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(BoardGap),
                    verticalAlignment = Alignment.Top
                ) {
                    //Plag Launcher r0.2.4: the left side is the tiles and, below them, the "screen" with the squares of the versions
                    //(it fills the space that was empty beside the column of the Mini Wallpaper; no need to scroll down to find it)
                    //r0.2.5: and it grows to take the whole height that is still free beside the right column
                    var leftTilesPx by remember { mutableIntStateOf(0) }
                    var rightColumnPx by remember { mutableIntStateOf(0) }
                    val freeDp = with(LocalDensity.current) { (rightColumnPx - leftTilesPx).toDp() } - 8.dp
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FlowRow(
                            modifier = tilesModifier
                                .fillMaxWidth()
                                .onSizeChanged { leftTilesPx = it.height },
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TimeTile(timeTile, BigShapes[1])
                            leftTiles.forEachIndexed { index, tile ->
                                StripTileView(tile = tile, shapeIn = SmallShapes[index % SmallShapes.size])
                            }
                        }
                        HomeShowcase(
                            onLaunchGame = onLaunchGame,
                            onOpenLayouts = onOpenLayouts,
                            panelHeight = freeDp.coerceIn(HomeShowcaseMinHeight, 320.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .width(heroWidth)
                            .onSizeChanged { rightColumnPx = it.height },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (wideOn) {
                            val wideHeight = heroWidth / WideAspect
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(wideHeight)
                                    .clip(RoundedCornerShape(18.dp))
                            ) {
                                HomeBoardWallpaper(
                                    tall = false,
                                    frameWidth = heroWidth,
                                    frameHeight = wideHeight,
                                    visible = isVisible,
                                    modifier = Modifier.fillMaxSize(),
                                    onClick = onOpenWallpaperSettings
                                )
                            }
                        }
                        FlowRow(
                            modifier = tilesModifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rightTiles.forEachIndexed { index, tile ->
                                StripTileView(tile = tile, shapeIn = SmallShapes[(splitIndex + index) % SmallShapes.size])
                            }
                        }
                    }
                }
            } else {
                //narrow screen: everything stacked in one column
                val stackedWidth = if (tallOn) {
                    //the tall frame and the PLAY card side by side: 0.625 + 1 PLAY widths of 1.45 heights
                    minOf(heroWidth, (boardMaxWidth - BoardGap) / (1f + HeroHeightRatio * 0.625f))
                } else {
                    minOf(heroWidth, boardMaxWidth)
                }
                val stackedHeight = stackedWidth * HeroHeightRatio
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(stackedHeight),
                    horizontalArrangement = Arrangement.spacedBy(BoardGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (tallOn) {
                        HomeBoardWallpaper(
                            tall = true,
                            frameWidth = homeBoardWallpaperWidth(tall = true, height = stackedHeight),
                            frameHeight = stackedHeight,
                            visible = isVisible,
                            modifier = Modifier.clip(RoundedCornerShape(18.dp)),
                            onClick = onOpenWallpaperSettings
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        hero(stackedWidth, stackedHeight)
                    }
                }
                BigRow(big[0], BigShapes[0], big[1], BigShapes[1], Modifier.height(CompactBigTileHeight))
                BigRow(big[2], BigShapes[2], big[3], BigShapes[3], Modifier.height(CompactBigTileHeight))
                FlowRow(
                    modifier = tilesModifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeTile(timeTile, BigShapes[1])
                    restTiles.forEachIndexed { index, tile ->
                        StripTileView(tile = tile, shapeIn = SmallShapes[index % SmallShapes.size])
                    }
                }
                // The vertical wallpaper is kept outside the button FlowRow on compact layouts too.
                if (tallOn) {
                    HomeBoardWallpaper(
                        tall = true,
                        frameWidth = homeBoardWallpaperWidth(tall = true, height = CompactBigTileHeight),
                        frameHeight = CompactBigTileHeight,
                        visible = isVisible,
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .graphicsLayer {
                                translationY = boardScrollState.value * 0.08f
                                scaleX = 1.015f
                                scaleY = 1.015f
                            },
                        onClick = onOpenWallpaperSettings
                    )
                }
                if (wideOn) {
                    val wideWidth = minOf(boardMaxWidth, 360.dp)
                    Box(
                        modifier = Modifier
                            .width(wideWidth)
                            .height(wideWidth / WideAspect)
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        HomeBoardWallpaper(
                            tall = false,
                            frameWidth = wideWidth,
                            frameHeight = wideWidth / WideAspect,
                            visible = isVisible,
                            onClick = onOpenWallpaperSettings
                        )
                    }
                }
            }

            //Plag Launcher r0.2.4: on a narrow screen the "screen" of the home (picture, title, squares of the versions, honor
            //line, buttons) goes at the end; on a wide screen it is in the empty space of the second row (above)
            if (compact) {
                HomeShowcase(onLaunchGame = onLaunchGame, onOpenLayouts = onOpenLayouts)
            }

            // Visible project credits at the bottom of the home screen.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                        RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Créditos e Copyright ©",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "O Plag Launcher utiliza código e partes adaptadas de projetos de referência: Cryogenic Launcher (RussoViller), Zalith Launcher e Mojo Launcher.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Desenvolvimento realizado com auxílio de Inteligência Artificial (IA).",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Os direitos autorais dos projetos e componentes originais permanecem com seus respectivos autores.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MusicTileContent() {
    val context = LocalContext.current
    val track = TokitoMusic.current
    var position by remember(track?.id) { mutableLongStateOf(0L) }
    LaunchedEffect(track?.id, TokitoMusic.playing) {
        while (isActive) {
            position = TokitoMusic.positionMs()
            delay(350L)
        }
    }
    val duration = TokitoMusic.durationMs
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (track != null) TrackCover(track, Modifier.size(34.dp), corner = 7.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track?.let { trackTitleText(it) } ?: "Nenhuma música tocando",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track?.artist?.ifBlank { "Músicas do dispositivo" } ?: "Escolha uma música",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        LinearProgressIndicator(
            progress = if (duration > 0L) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { TokitoMusic.previous(context) }, modifier = Modifier.size(30.dp)) {
                Icon(painterResource(R.drawable.ic_tk_skip_previous), contentDescription = "Anterior", modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = { TokitoMusic.toggle(context) }, modifier = Modifier.size(30.dp)) {
                Icon(painterResource(if (TokitoMusic.playing || TokitoMusic.preparing) R.drawable.ic_tk_pause else R.drawable.ic_tk_play), contentDescription = "Reproduzir ou pausar", modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = { TokitoMusic.next(context) }, modifier = Modifier.size(30.dp)) {
                Icon(painterResource(R.drawable.ic_tk_skip_next), contentDescription = "Próxima", modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun DeviceSpecsTileContent(phoneName: String) {
    val context = LocalContext.current
    val batteryIntent = remember { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }
    val battery = batteryIntent?.let {
        val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) (level * 100 / scale) else -1
    } ?: -1
    val memory = remember {
        val manager = context.getSystemService(android.content.Context.ACTIVITY_SERVICE) as ActivityManager
        ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
    }
    val totalRamGb = (memory.totalMem / (1024.0 * 1024.0 * 1024.0))
    val storage = remember {
        runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.totalBytes to stat.availableBytes
        }.getOrNull()
    }
    val hz = remember {
        runCatching {
            if (Build.VERSION.SDK_INT >= 30) context.display?.refreshRate else @Suppress("DEPRECATION") (context.getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay.refreshRate
        }.getOrNull()?.toInt() ?: 0
    }
    val shizuku = remember {
        runCatching { Class.forName("rikka.shizuku.Shizuku").getMethod("pingBinder").invoke(null) as Boolean }.getOrDefault(false)
    }
    val storageText = storage?.let { "${(it.first - it.second) / 1_073_741_824L} / ${it.first / 1_073_741_824L} GB" } ?: "—"
    val cpu = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL.takeIf { it.isNotBlank() } ?: Build.HARDWARE else Build.HARDWARE
    val gpu = remember {
        runCatching {
            val systemProperties = Class.forName("android.os.SystemProperties")
            systemProperties.getMethod("get", String::class.java, String::class.java)
                .invoke(null, "ro.hardware.egl", "").toString()
                .ifBlank { "Não informado pelo fabricante" }
        }.getOrDefault("Não informado pelo fabricante")
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Tela: ${hz} Hz  •  Bateria: ${if (battery >= 0) "$battery%" else "—"}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Text("RAM: %.1f GB  •  Memória: %s".format(totalRamGb, storageText), style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Text("CPU  •  $cpu", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("GPU  •  $gpu", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Shizuku: ${if (shizuku) "Ligado" else "Desligado"}", style = MaterialTheme.typography.labelSmall, color = if (shizuku) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Two big tiles side by side that share the width */
@Composable
private fun BigRow(
    first: BigTile,
    firstShape: Shape,
    second: BigTile,
    secondShape: Shape,
    modifier: Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BoardGap)
    ) {
        BoardBigTile(first, firstShape, Modifier.weight(1f).fillMaxHeight())
        BoardBigTile(second, secondShape, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun BoardBigTile(tile: BigTile, shape: Shape, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = launcherButtonShape(shape)
    val lit = tile.badge > 0 || tile.dot
    Box(
        modifier = modifier
            .launcherButtonPanel(shape = shape, tint = scheme.surfaceContainerLow)
            .clip(shape)
            .clickable(onClick = tile.onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .plagOptionFill(customizable = true)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                modifier = Modifier.size(26.dp),
                painter = painterResource(tile.iconRes),
                contentDescription = null,
                tint = if (lit) scheme.primary else scheme.onSurface
            )
            Column {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = if (lit) scheme.primary else scheme.onSurface
                )
                Text(
                    text = tile.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = scheme.onSurfaceVariant
                )
                tile.content()
            }
        }
        BoardBadge(badge = tile.badge, dot = tile.dot, modifier = Modifier.align(Alignment.TopEnd))
    }
}

/** The play time: a medium tile (two small ones wide) at the start of the small tiles */
@Composable
private fun TimeTile(tile: BigTile, shape: Shape) {
    val scheme = MaterialTheme.colorScheme
    val shape = launcherButtonShape(shape)
    Box(
        modifier = Modifier
            .size(width = 184.dp, height = 66.dp)
            .launcherButtonPanel(shape = shape, tint = scheme.surfaceContainerLow)
            .clip(shape)
            .clickable(onClick = tile.onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .plagOptionFill(customizable = true)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                modifier = Modifier.size(24.dp),
                painter = painterResource(tile.iconRes),
                contentDescription = null,
                tint = scheme.onSurface
            )
            Column {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = scheme.onSurfaceVariant
                )
                Text(
                    text = tile.subtitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = scheme.onSurface
                )
            }
        }
    }
}

/** A number or a dot in the corner of a tile */
@Composable
private fun BoardBadge(badge: Int, dot: Boolean, modifier: Modifier) {
    if (badge > 0) {
        Box(
            modifier = modifier
                .padding(8.dp)
                .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                modifier = Modifier.padding(horizontal = 4.dp),
                text = if (badge > 99) "99+" else badge.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
    } else if (dot) {
        Box(
            modifier = modifier
                .padding(10.dp)
                .size(10.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
