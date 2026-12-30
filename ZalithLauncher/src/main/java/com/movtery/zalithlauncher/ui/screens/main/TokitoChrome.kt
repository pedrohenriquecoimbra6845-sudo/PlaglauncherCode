/*
 * Tokito Launcher - unofficial modified version of Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors (Zalith Launcher 2)
 * Modifications Copyright (C) 2026 Tokito Launcher contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens.main

import com.movtery.zalithlauncher.ui.theme.PlagCorners
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.tokito.Brand
import com.movtery.zalithlauncher.BuildKeys
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.TokitoPerf
import com.movtery.zalithlauncher.tokito.TokitoSummer
import com.movtery.zalithlauncher.ui.AndroidStringText
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.components.PlagDockClock
import com.movtery.zalithlauncher.ui.components.PlagDockFps
import com.movtery.zalithlauncher.ui.screens.BackStackNavKey
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.theme.tokitoPanel
import com.movtery.zalithlauncher.ui.theme.plagButtonSurface

/**
 * Places of the Plag side rail. The folder and the jar are actions (they open the file manager of the launcher and
 * run a .jar), not screens, so they are never the "selected" item.
 */
internal enum class TokitoDestination {
    HOME,
    DOWNLOAD,
    VERSIONS,
    FOLDER,
    SETTINGS,
    IMPORT_JAR,
    /** Top players (beta): opens a window, it is not a screen */
    TOP
}

/** Which rail item matches the screen that is open right now (null when none does) */
internal fun tokitoDestinationOf(key: TitledNavKey?): TokitoDestination? {
    if (key == null || key is NormalNavKey.LauncherMain) return TokitoDestination.HOME
    if (key is NormalNavKey.VersionsManager || key is NestedNavKey.VersionSettings) return TokitoDestination.VERSIONS
    //Versions, Mods, Textures, Modpacks and Shaders are tabs at the bottom of the Download screen
    if (key is NestedNavKey.Download) return TokitoDestination.DOWNLOAD
    if (key is NestedNavKey.Settings) return TokitoDestination.SETTINGS
    return null
}

/**
 * Plag side rail: only the buttons, always starting at the top of the screen: Início, Baixar, Versão, Pasta, Ajustes
 * and Importar Jar. The icon, the name and the version of the launcher moved to the dock at the bottom of the screen.
 */
@Composable
internal fun TokitoSideRail(
    selected: TokitoDestination?,
    modifier: Modifier = Modifier,
    onSelect: (TokitoDestination) -> Unit
) {
    var expanded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(true) }
    val style = AllSettings.launcherStyle.state
    val panelShape = RoundedCornerShape(style.panelCornerDp.dp)
    val panel = if (style.isFloating) {
        Modifier.tokitoPanel(shape = panelShape, tint = MaterialTheme.colorScheme.surfaceContainerLow)
    } else {
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)
    }
    //Keep the navigation rail centered independently of the edition label and available width.
    val brandOn = com.movtery.zalithlauncher.tokito.PlagRelease.openNow()
    Box(modifier = modifier) {
    //the name of the edition at the top left corner (after the back arrow); touching it changes the edition
    if (brandOn) {
        Row(modifier = Modifier.align(Alignment.TopStart)) {
            androidx.compose.foundation.layout.Spacer(Modifier.width(50.dp))
            PlagEditionBrand()
        }
    }
    Column(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        if (expanded) {
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .clip(panelShape)
                    .then(panel)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TokitoDestination.entries.forEach { destination ->
                    TokitoRailEntry(destination, selected, onSelect)
                }
                if (com.movtery.zalithlauncher.tokito.PlagRelease.adminNow()) {
                    val rustShape = com.movtery.zalithlauncher.ui.theme.launcherButtonShape(MaterialTheme.shapes.small)
                    Row(
                        modifier = Modifier.clip(rustShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f), rustShape)
                            .clickable { com.movtery.zalithlauncher.ui.screens.main.PlagEdition.rust = true }
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            modifier = Modifier.size(17.dp),
                            painter = painterResource(R.drawable.ic_sports_esports_filled),
                            contentDescription = "Rust Edition",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Rust Edition",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Text(
                text = "Ocultar",
                modifier = Modifier.clickable { expanded = false }.padding(horizontal = 10.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text(
                text = "Mostrar navegação",
                modifier = Modifier.clip(panelShape).then(panel).clickable { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    }
}

@Composable
private fun TokitoRailEntry(
    destination: TokitoDestination,
    selected: TokitoDestination?,
    onSelect: (TokitoDestination) -> Unit
) {
    val iconRes = when (destination) {
        TokitoDestination.HOME -> R.drawable.ic_home_filled
        TokitoDestination.DOWNLOAD -> R.drawable.ic_download_2_filled
        TokitoDestination.VERSIONS -> R.drawable.ic_sports_esports_filled
        TokitoDestination.FOLDER -> R.drawable.ic_folder_filled
        TokitoDestination.SETTINGS -> R.drawable.ic_settings_filled
        TokitoDestination.IMPORT_JAR -> R.drawable.ic_java
        TokitoDestination.TOP -> R.drawable.ic_star_filled
    }
    val labelRes = when (destination) {
        TokitoDestination.HOME -> R.string.tokito_rail_home
        TokitoDestination.DOWNLOAD -> R.string.tokito_rail_download
        TokitoDestination.VERSIONS -> R.string.tokito_rail_versions
        TokitoDestination.FOLDER -> R.string.tokito_rail_folder
        TokitoDestination.SETTINGS -> R.string.tokito_rail_settings
        TokitoDestination.IMPORT_JAR -> R.string.tokito_rail_import_jar
        TokitoDestination.TOP -> R.string.tokito_rail_top
    }
    val active = destination == selected
    val activeContainer by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "main_navigation_active_color"
    )
    val shape = com.movtery.zalithlauncher.ui.theme.launcherButtonShape(MaterialTheme.shapes.small)
    Row(
        modifier = Modifier.clip(shape)
            .background(activeContainer)
            .plagButtonSurface(shape = shape, selected = active)
            .clickable { onSelect(destination) }
            .padding(horizontal = 9.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            modifier = Modifier.size(17.dp),
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            maxLines = 1,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** One square of the bottom bar: its own background and border, in the look of the chosen layout */
@Composable
private fun Modifier.dockSquare(): Modifier {
    val style = AllSettings.launcherStyle.state
    val shape = RoundedCornerShape(style.panelCornerDp.dp)
    val panel = if (style.isFloating) {
        Modifier.tokitoPanel(shape = shape, tint = MaterialTheme.colorScheme.surfaceContainerLow)
    } else {
        Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)
    }
    return this.clip(shape).then(panel)
}

/**
 * Plag dock: the BOTTOM of the screen. It is not one bar: it is separate squares with the wallpaper between them.
 * On the left the icon, name and version of the launcher (then the title of the open screen); in the middle the
 * Summer and Rest icons with the FPS and the clock; on the right the multiplayer icon.
 */
@Composable
internal fun TokitoBottomDock(
    mainScreenKey: TitledNavKey?,
    inLauncherScreen: Boolean,
    taskRunning: Boolean,
    isTasksExpanded: Boolean,
    modifier: Modifier = Modifier,
    onHome: () -> Unit,
    toMultiplayerScreen: () -> Unit,
    changeExpandedState: () -> Unit,
) {
    val inMultiplayerScreen = mainScreenKey is NormalNavKey.Multiplayer
    //three fixed places: the launcher at the left, the buttons in the exact middle of the screen, the rest at the right.
    //Nothing that changes (the title, the tasks bar, the digits of the FPS) moves the middle.
    Box(modifier = modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
      Row(
        modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(0.34f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        //first square: the launcher
        Row(
            modifier = Modifier
                .dockSquare()
                .clickable(onClick = onHome)
                .padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(PlagCorners.of(12.dp))),
                painter = painterResource(R.drawable.tokito_logo),
                contentDescription = BuildKeys.LAUNCHER_NAME
            )
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = BuildKeys.LAUNCHER_NAME.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF7A1820), Color(0xFF174D38), Color(0xFF0B3029))
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = Brand.versionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        //title of the open screen (settings, downloads...)
        if (!inLauncherScreen) {
            val parentRes = mainScreenKey?.title
            val childRes = (mainScreenKey as? BackStackNavKey<*>)?.currentKey?.title

            Crossfade(
                modifier = Modifier.weight(1f, fill = false),
                targetState = parentRes to childRes
            ) { (parent, child) ->
                if (parent != null) {
                    val titleText = if (child != null) {
                        androidText(parent, androidText(" - "), child)
                    } else {
                        parent
                    }

                    AndroidStringText(
                        text = titleText,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        softWrap = false,
                        maxLines = 1
                    )
                }
            }
        }

      }

        //middle square: only the icons of Summer and Rest, then the FPS and the clock
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .dockSquare()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            //Summer mode (cooling): the sun, lit while the mode is on
            IconButton(onClick = { TokitoSummer.toggle() }) {
                Icon(
                    modifier = Modifier.size(22.dp),
                    painter = painterResource(R.drawable.ic_plag_sun),
                    contentDescription = stringResource(R.string.plag_summer_button),
                    tint = if (TokitoSummer.on()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
            //Rest mode ("Descanso"): the screen goes dark so the phone cools down
            IconButton(onClick = { TokitoPerf.resting = true }) {
                Icon(
                    modifier = Modifier.size(22.dp),
                    painter = painterResource(R.drawable.ic_plag_moon),
                    contentDescription = stringResource(R.string.rest_mode_button),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            //fixed widths: the digits that change do not move the buttons
            Box(modifier = Modifier.width(66.dp), contentAlignment = Alignment.Center) { PlagDockFps() }
            Spacer(modifier = Modifier.width(6.dp))
            Box(modifier = Modifier.width(46.dp), contentAlignment = Alignment.Center) { PlagDockClock() }
            Spacer(modifier = Modifier.width(8.dp))
        }

      Row(
        modifier = Modifier.align(Alignment.CenterEnd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        AnimatedVisibility(
            visible = !(isTasksExpanded || taskRunning),
            enter = slideInVertically(
                initialOffsetY = { 50 }
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { 50 }
            ) + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .clip(shape = MaterialTheme.shapes.large)
                    .clickable { changeExpandedState() }
                    .padding(all = 8.dp)
                    .width(100.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(modifier = Modifier.weight(1f))
                Icon(
                    modifier = Modifier.size(22.dp),
                    painter = painterResource(R.drawable.ic_assignment_filled),
                    contentDescription = stringResource(R.string.main_task_menu)
                )
            }
        }

        //edition buttons (administrator only: the Rust Edition is not released): go to the Java or the Rust home
        if (com.movtery.zalithlauncher.tokito.PlagRelease.adminNow()) {
            Row(
                modifier = Modifier.dockSquare().padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockEditionChip("Java", !PlagEdition.rust) { PlagEdition.returnToJava() }
                DockEditionChip("Rust", PlagEdition.rust) { PlagEdition.rust = true }
            }
        }

        //last square: multiplayer
        Box(modifier = Modifier.dockSquare()) {
            IconButton(
                onClick = {
                    if (!inMultiplayerScreen) toMultiplayerScreen()
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_group_filled),
                    contentDescription = stringResource(R.string.terracotta),
                    tint = if (inMultiplayerScreen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
      }
    }
}

/** One of the two edition buttons of the dock (Java / Rust): the edition that is open is filled */
@Composable
private fun DockEditionChip(label: String, active: Boolean, onClick: () -> Unit) {
    val chipShape = RoundedCornerShape(PlagCorners.of(8.dp))
    Box(
        modifier = Modifier
            .clip(chipShape)
            .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.Transparent)
            .border(1.dp, if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), chipShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/**
 * The back arrow, always at the top left corner of the screen (on every screen). On the home screen there is nothing to go
 * back to, so it stays there, dim and without action.
 */
@Composable
internal fun TokitoBackButton(
    inLauncherScreen: Boolean,
    onScreenBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    Box(
        modifier = modifier
            .fillMaxSize()
            .wrapContentSize(Alignment.TopStart)
            .padding(start = 8.dp, top = 8.dp)
    ) {
        IconButton(
            modifier = Modifier
                .size(40.dp)
                .alpha(if (inLauncherScreen) 0.35f else 1f)
                .plagButtonSurface(CircleShape),
            enabled = !inLauncherScreen,
            onClick = {
                //only allowed to go back when not on the home screen
                backDispatcher?.onBackPressed() ?: onScreenBack()
            }
        ) {
            Icon(
                modifier = Modifier.size(24.dp),
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.generic_back)
            )
        }
    }
}
