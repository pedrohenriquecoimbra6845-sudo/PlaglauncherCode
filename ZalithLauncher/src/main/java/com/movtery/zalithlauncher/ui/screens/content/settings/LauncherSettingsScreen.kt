/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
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

package com.movtery.zalithlauncher.ui.screens.content.settings

import android.net.Uri
import com.movtery.zalithlauncher.ui.theme.PlagCorners
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.movtery.zalithlauncher.ui.components.pixel.PixelAwareDialog as Dialog
import androidx.compose.ui.window.DialogProperties
import com.materialkolor.PaletteStyle
import com.movtery.colorpicker.ColorPickerController
import com.movtery.colorpicker.components.HueBarPicker
import com.movtery.colorpicker.rememberColorPickerController
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.contract.MediaPickerContract
import com.movtery.zalithlauncher.coroutine.Task
import com.movtery.zalithlauncher.coroutine.TaskSystem
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.setting.enums.AnimationStyle
import com.movtery.zalithlauncher.setting.enums.AppLanguage
import com.movtery.zalithlauncher.setting.enums.BackgroundBlur
import com.movtery.zalithlauncher.setting.enums.DarkMode
import com.movtery.zalithlauncher.setting.enums.MirrorSourceType
import com.movtery.zalithlauncher.setting.enums.applyLanguage
import com.movtery.zalithlauncher.setting.unit.floatRange
import com.movtery.zalithlauncher.ui.androidText
import com.movtery.zalithlauncher.ui.base.BaseScreen
import com.movtery.zalithlauncher.ui.components.AnimatedColumn
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.CleanMenuCard
import com.movtery.zalithlauncher.ui.components.FpsStableCard
import com.movtery.zalithlauncher.ui.components.IconTextButton
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.components.PlagColorsContent
import com.movtery.zalithlauncher.ui.components.RadioCard
import com.movtery.zalithlauncher.ui.components.SimpleAlertDialog
import com.movtery.zalithlauncher.ui.components.SimpleEditDialog
import com.movtery.zalithlauncher.ui.components.TitleAndSummary
import com.movtery.zalithlauncher.ui.components.TokitoStreamDialog
import com.movtery.zalithlauncher.tokito.TokitoLinks
import com.movtery.zalithlauncher.ui.components.animated
import com.movtery.zalithlauncher.ui.components.fadeEdge
import com.movtery.zalithlauncher.ui.components.rememberDialogMaxHeight
import com.movtery.zalithlauncher.ui.components.toColorOrNull
import com.movtery.zalithlauncher.ui.components.toHex
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.screens.NestedNavKey
import com.movtery.zalithlauncher.ui.screens.NormalNavKey
import com.movtery.zalithlauncher.ui.screens.TitledNavKey
import com.movtery.zalithlauncher.ui.screens.content.elements.DisabledAlpha
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.CardPosition
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.EnumSettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.IntSliderSettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.ListSettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SettingsCardColumn
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.SwitchSettingsCard
import com.movtery.zalithlauncher.ui.screens.content.settings.layouts.TextInputSettingsCard
import com.movtery.zalithlauncher.game.account.microsoft.MicrosoftClientId
import com.movtery.zalithlauncher.ui.systemLocaleStringResource
import com.movtery.zalithlauncher.ui.theme.ColorThemeType
import com.movtery.zalithlauncher.ui.theme.cardColor
import com.movtery.zalithlauncher.ui.theme.onCardColor
import com.movtery.zalithlauncher.utils.file.shareFile
import com.movtery.zalithlauncher.utils.isChinaMainland
import com.movtery.zalithlauncher.utils.logging.Logger
import com.movtery.zalithlauncher.utils.string.getMessageOrToString
import com.movtery.zalithlauncher.viewmodel.BackgroundViewModel
import com.movtery.zalithlauncher.viewmodel.ErrorViewModel
import com.movtery.zalithlauncher.viewmodel.LocalBackgroundViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import com.movtery.zalithlauncher.ui.theme.plagDialogBorder

private const val TAG = "LauncherSettingsScreen"

private sealed interface CustomColorOperation {
    data object None : CustomColorOperation
    /** 展示自定义主题颜色 Dialog */
    data object Dialog: CustomColorOperation
}

@Composable
fun LauncherSettingsScreen(
    key: NestedNavKey.Settings,
    settingsScreenKey: TitledNavKey?,
    mainScreenKey: TitledNavKey?,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit,
) {
    val context = LocalContext.current

    BaseScreen(
        Triple(key, mainScreenKey, false),
        Triple(NormalNavKey.Settings.Launcher, settingsScreenKey, false)
    ) { isVisible ->
        AnimatedColumn(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScrollWithBar(state = rememberScrollState())
                .padding(all = 12.dp),
            isVisible = isVisible
        ) {
            var selectedSection by remember { mutableStateOf("Layouts") }
            var overlayOpen by remember { mutableStateOf(false) }
            //Plag Launcher r0.2.4: the "Layout" button of the home screen asks for the Layouts tab to open
            androidx.compose.runtime.LaunchedEffect(Unit) {
                if (com.movtery.zalithlauncher.ui.screens.content.home.PlagNavRequest.openLayouts) {
                    com.movtery.zalithlauncher.ui.screens.content.home.PlagNavRequest.openLayouts = false
                    selectedSection = "Layouts"
                    overlayOpen = true
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val optionCards = listOf(
                    Triple("Layouts", R.drawable.ic_setting_launcher, "Aparência, cartões, fontes e papel de parede."),
                    Triple("Botões", R.drawable.ic_setting_launcher, "Personalização dos botões do Launcher."),
                    Triple("Gráficos", R.drawable.ic_video_settings, "Animações e efeitos visuais."),
                    Triple("Vídeo", R.drawable.ic_video_settings, "Papéis de parede em vídeo e vídeo de abertura."),
                    Triple("Outros", R.drawable.ic_info_outlined, "Idioma, conta Microsoft, downloads e registros.")
                )
                optionCards.forEach { (section, iconRes, description) ->
                    val colors = MaterialTheme.colorScheme
                    val contrastColor = onCardColor()
                    val cardShape = androidx.compose.foundation.shape.RoundedCornerShape(PlagCorners.of(20.dp))
                    BackgroundCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(82.dp),
                        shape = cardShape,
                        onClick = {
                            selectedSection = section
                            overlayOpen = true
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            colors.primary.copy(alpha = 0.20f),
                                            colors.secondary.copy(alpha = 0.12f),
                                            colors.surfaceContainerHigh.copy(alpha = 0.94f)
                                        )
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        colors.primary.copy(alpha = 0.22f),
                                        MaterialTheme.shapes.medium
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(iconRes),
                                    contentDescription = null,
                                    tint = contrastColor,
                                    modifier = Modifier.size(27.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = section,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    color = contrastColor,
                                    maxLines = 1
                                )
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contrastColor.copy(alpha = 0.92f),
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }

            if (overlayOpen) com.movtery.zalithlauncher.ui.components.pixel.PixelTheme { androidx.compose.material3.AlertDialog(
                modifier = Modifier.widthIn(min = 320.dp, max = 1040.dp),
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                onDismissRequest = { overlayOpen = false },
                shape = MaterialTheme.shapes.extraLarge,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 8.dp,
                title = { com.movtery.zalithlauncher.ui.components.pixel.PlagDialogWindow(full = false); Text(selectedSection, style = MaterialTheme.typography.titleLarge) },
                text = {
                    Box(Modifier.fillMaxWidth().heightIn(min = 420.dp, max = 760.dp)) {
                        AnimatedColumn(
                            modifier = Modifier.fillMaxWidth().verticalScrollWithBar(state = rememberScrollState()),
                            isVisible = true
                        ) {
                            when (selectedSection) {
                                "Layouts" -> {
            Text("Estilos", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 6.dp))
            //Tokito Launcher: estilos, mini wallpapers, Modo PVP e controles no estilo do launcher
            AnimatedItem { ctx ->
                TokitoStyleSettings(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx),
                    backgroundViewModel = LocalBackgroundViewModel.current
                )
            }

            //Plag Launcher: a fonte do launcher (Sistema, Launcher, Sans, Minecraft, Lilita One ou uma importada)
            AnimatedItem { ctx ->
                SettingsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx),
                    position = CardPosition.Single
                ) {
                    FontSettingsContent(modifier = Modifier.padding(all = 16.dp))
                }
            }

            //Plag Launcher r0.1.8: o Stream saiu da tela inicial e agora fica aqui
            AnimatedItem { ctx ->
                StreamSettingsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                )
            }


            AnimatedItem { ctx ->
                ListSettingsCard(
                    modifier = Modifier.fillMaxWidth().animated(ctx),
                    position = CardPosition.Single,
                    unit = AllSettings.launcherLanguage,
                    items = AppLanguage.entries,
                    title = systemLocaleStringResource(R.string.settings_launcher_language),
                    getItemText = {
                        if (it == AppLanguage.FOLLOW_SYSTEM) systemLocaleStringResource(it.textRes)
                        else stringResource(it.textRes)
                    },
                    onValueChange = { applyLanguage(it) }
                )
            }

            Text("Cores e Tema", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 6.dp))
            //Plag Launcher: Cores Plag (arco-íris, gradiente e grafite), o extra de R$ 1 que vale em todos os temas
            AnimatedItem { ctx ->
                SettingsCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx),
                    position = CardPosition.Single
                ) {
                    PlagColorsContent(modifier = Modifier.padding(all = 16.dp))
                }
            }


            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    //Plag Launcher: selectable base color themes, including PlagPunk.
                    ListSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Top,
                        unit = AllSettings.launcherColorTheme,
                        items = ColorThemeType.entries,
                        title = stringResource(R.string.settings_launcher_color_theme_title),
                        summary = stringResource(R.string.settings_launcher_color_theme_summary),
                        getItemText = { it.name }
                    )

                    ListSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.launcherDarkMode,
                        items = DarkMode.entries,
                        title = stringResource(R.string.settings_launcher_dark_mode_title),
                        getItemText = { stringResource(it.textRes) }
                    )

                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Bottom,
                        unit = AllSettings.launcherFullScreen,
                        title = stringResource(R.string.settings_launcher_full_screen_title),
                        summary = stringResource(R.string.settings_launcher_full_screen_summary)
                    )
                }
            }

                                }
                                "Botões" -> {
                                    Text("Personalização dos Botões", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 6.dp))
                                    val style = AllSettings.launcherStyle.state
                                    val allowed = style in setOf(
                                        com.movtery.zalithlauncher.ui.theme.LauncherStyle.LIQUID_GLASS,
                                        com.movtery.zalithlauncher.ui.theme.LauncherStyle.NEON,
                                        com.movtery.zalithlauncher.ui.theme.LauncherStyle.TRANSPARENT,
                                        com.movtery.zalithlauncher.ui.theme.LauncherStyle.MINECRAFT
                                    )
                                    SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
                                        IntSliderSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Top,
                                            unit = AllSettings.launcherButtonOpacity,
                                            title = "Opacidade do fundo",
                                            summary = "Ajuste a transparência do fundo dos botões.",
                                            valueRange = AllSettings.launcherButtonOpacity.floatRange,
                                            suffix = "%",
                                            enabled = allowed && AllSettings.launcherButtonBackground.state != com.movtery.zalithlauncher.setting.LauncherButtonBackground.TRANSPARENT
                                        )
                                        IntSliderSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Middle,
                                            unit = AllSettings.launcherButtonCornerRoundness,
                                            title = "Cantos pontudos ou curvos",
                                            summary = "0% deixa os cantos retos; 100% deixa os cantos arredondados.",
                                            valueRange = AllSettings.launcherButtonCornerRoundness.floatRange,
                                            suffix = "%",
                                            enabled = allowed
                                        )
                                        ListSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Middle,
                                            unit = AllSettings.launcherButtonBackground,
                                            items = com.movtery.zalithlauncher.setting.LauncherButtonBackground.values().toList(),
                                            title = "Fundo dos botões",
                                            summary = "Transparente, uma cor personalizada ou o fundo padrão do tema.",
                                            getItemText = { when (it) { com.movtery.zalithlauncher.setting.LauncherButtonBackground.TRANSPARENT -> "Transparente"; com.movtery.zalithlauncher.setting.LauncherButtonBackground.SOLID -> "Uma cor"; else -> "Igual ao tema" } },
                                            enabled = allowed
                                        )
                                        if (AllSettings.launcherButtonBackground.state == com.movtery.zalithlauncher.setting.LauncherButtonBackground.SOLID) {
                                            var hex by remember { mutableStateOf("#" + Integer.toHexString(AllSettings.launcherButtonBackgroundColor.state).takeLast(6).uppercase()) }
                                            androidx.compose.material3.OutlinedTextField(
                                                value = hex,
                                                onValueChange = { value ->
                                                    hex = value
                                                    value.removePrefix("#").toLongOrNull(16)?.takeIf { value.length == 7 }?.let { parsed ->
                                                        AllSettings.launcherButtonBackgroundColor.save((0xFF000000L or parsed).toInt())
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                label = { Text("Cor do fundo (#RRGGBB)") },
                                                singleLine = true,
                                                enabled = allowed
                                            )
                                        }
                                        val context = LocalContext.current
                                        val scope = rememberCoroutineScope()
                                        val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                                            if (uri != null) scope.launch {
                                                val result = com.movtery.zalithlauncher.tokito.TokitoHomeMedia.importButtonImage(
                                                    context, uri, "button_corner"
                                                )
                                                if (result.status == com.movtery.zalithlauncher.tokito.TokitoHomeMedia.Status.OK) {
                                                    AllSettings.launcherButtonCornerGif.save(result.name.orEmpty())
                                                } else {
                                                    android.widget.Toast.makeText(context, "Escolha um GIF ou PNG válido de até 30 MB.", android.widget.Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        }
                                        IntSliderSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Middle,
                                            unit = AllSettings.launcherButtonCornerImageCount,
                                            title = "Quantidade de elementos nos cantos",
                                            summary = "Escolha de 1 até 10 imagens decorativas.",
                                            valueRange = AllSettings.launcherButtonCornerImageCount.floatRange,
                                            enabled = allowed
                                        )
                                        SettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Bottom
                                        ) {
                                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text("Imagem nos cantos (GIF ou PNG)", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    if (AllSettings.launcherButtonCornerGif.state.isBlank()) "Nenhuma imagem selecionada."
                                                    else "Imagem selecionada: ${AllSettings.launcherButtonCornerGif.state}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(onClick = { imagePicker.launch(arrayOf("image/gif", "image/png")) }, enabled = allowed) {
                                                        Text("Escolher GIF/PNG")
                                                    }

                                                }
                                            }
                                        }
                                    }
                                    if (!allowed) {
                                        Text(
                                            "Esta personalização fica disponível nos temas Liquid Glass, Neon, Transparente e Minecraft. O PlagPunk mantém seu visual próprio.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                }
                                "Vídeo" -> {
                                    Text("Vídeo e fundo", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 6.dp))
                                    val hasVideoBackground = LocalBackgroundViewModel.current?.let { it.isValid && it.isVideo } == true
                                    //Plag Launcher r0.2.4: o vídeo (ou imagem) de fundo e os ajustes dele ficam aqui, fora do Tema
            //启动器背景设置板块
            LocalBackgroundViewModel.current?.let { backgroundViewModel ->
                AnimatedItem { ctx ->
                    SettingsCardColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animated(ctx)
                    ) {
                        SettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Top
                        ) {
                            CustomBackground(
                                modifier = Modifier.fillMaxWidth(),
                                backgroundViewModel = backgroundViewModel,
                                submitError = submitError
                            )
                        }

                        IntSliderSettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Middle,
                            unit = AllSettings.launcherBackgroundOpacity,
                            title = stringResource(R.string.settings_launcher_background_opacity_title),
                            summary = stringResource(R.string.settings_launcher_background_opacity_summary),
                            valueRange = AllSettings.launcherBackgroundOpacity.floatRange,
                            suffix = "%",
                            enabled = backgroundViewModel.isValid,
                            fineTuningControl = true
                        )

                        //Plag Launcher: colors of the background (video, GIF and picture): saturation, brightness and contrast
                        IntSliderSettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Middle,
                            unit = AllSettings.backgroundSaturation,
                            title = stringResource(R.string.plag_bg_saturation_title),
                            summary = stringResource(R.string.plag_bg_saturation_summary),
                            valueRange = AllSettings.backgroundSaturation.floatRange,
                            suffix = "%",
                            enabled = backgroundViewModel.isValid,
                            fineTuningControl = true
                        )

                        IntSliderSettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Middle,
                            unit = AllSettings.backgroundBrightness,
                            title = stringResource(R.string.plag_bg_brightness_title),
                            summary = stringResource(R.string.plag_bg_brightness_summary),
                            valueRange = AllSettings.backgroundBrightness.floatRange,
                            suffix = "",
                            enabled = backgroundViewModel.isValid,
                            fineTuningControl = true
                        )

                        IntSliderSettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Middle,
                            unit = AllSettings.backgroundContrast,
                            title = stringResource(R.string.plag_bg_contrast_title),
                            summary = stringResource(R.string.plag_bg_contrast_summary),
                            valueRange = AllSettings.backgroundContrast.floatRange,
                            suffix = "%",
                            enabled = backgroundViewModel.isValid,
                            fineTuningControl = true
                        )

                        IntSliderSettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Bottom,
                            unit = AllSettings.backgroundBlur,
                            title = stringResource(R.string.settings_title_blur),
                            summary = stringResource(R.string.settings_launcher_background_blur_summary),
                            valueRange = AllSettings.backgroundBlur.floatRange,
                            suffix = "Dp",
                            enabled = backgroundViewModel.isValid,
                            fineTuningControl = true,
                            appendContent = {
                                val unit = AllSettings.backgroundBlurType
                                val state = unit.state
                                IconButton(
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .size(32.dp),
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = DisabledAlpha),
                                        disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = DisabledAlpha),
                                    ),
                                    onClick = {
                                        unit.save(state.switch())
                                    },
                                    enabled = backgroundViewModel.isValid,
                                ) {
                                    Crossfade(
                                        targetState = state
                                    ) { target ->
                                        val painter = when (target) {
                                            BackgroundBlur.Background -> painterResource(R.drawable.ic_blur_circular_outlined)
                                            BackgroundBlur.Foreground -> painterResource(R.drawable.ic_blur_circular_filled)
                                        }
                                        Icon(
                                            painter = painter,
                                            contentDescription = null
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
                                    Text("Volume e abertura", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp))
                                    SettingsCardColumn(modifier = Modifier.fillMaxWidth()) {
                                        IntSliderSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Top,
                                            unit = AllSettings.videoBackgroundVolume,
                                            title = stringResource(R.string.settings_launcher_background_video_volume_title),
                                            summary = stringResource(R.string.settings_launcher_background_video_volume_summary),
                                            valueRange = AllSettings.videoBackgroundVolume.floatRange,
                                            suffix = "%",
                                            enabled = hasVideoBackground,
                                            fineTuningControl = true
                                        )
                                        SwitchSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Middle,
                                            unit = AllSettings.plagIntroVideo,
                                            title = stringResource(R.string.plag_intro_title),
                                            summary = stringResource(R.string.plag_intro_summary)
                                        )
                                        SwitchSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Middle,
                                            unit = AllSettings.plagIntroSound,
                                            title = stringResource(R.string.plag_intro_sound_title),
                                            summary = stringResource(R.string.plag_intro_sound_summary),
                                            enabled = AllSettings.plagIntroVideo.state
                                        )
                                        SwitchSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Middle,
                                            unit = AllSettings.plagUiSounds,
                                            title = stringResource(R.string.plag_ui_sounds_title),
                                            summary = stringResource(R.string.plag_ui_sounds_summary)
                                        )
                                        SwitchSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = CardPosition.Middle,
                                            unit = AllSettings.plagTopOnline,
                                            title = stringResource(R.string.plag_top_online_title),
                                            summary = stringResource(R.string.plag_top_online_summary)
                                        )
                                        SwitchSettingsCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            position = if (com.movtery.zalithlauncher.tokito.PlagRelease.openNow()) CardPosition.Middle else CardPosition.Bottom,
                                            unit = AllSettings.plagNickLockOnline,
                                            title = stringResource(R.string.plag_nick_lock_title),
                                            summary = stringResource(R.string.plag_nick_lock_summary)
                                        )
                                        //the New Year layout card: after the release (countdown ended) or for the administrator
                                        com.movtery.zalithlauncher.ui.components.PlagNewYearLayoutCard(Modifier.fillMaxWidth())
                                    }
                                }
                                "Gráficos" -> {
            Text("Gráficos", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 6.dp))
            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier.fillMaxWidth().animated(ctx)
                ) {
                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Top,
                        unit = AllSettings.plagPunkAnimation,
                        title = "LEDs nas bordas do PlagPunk",
                        summary = "Ativa ou desativa somente os contornos luminosos animados nas bordas. O restante das animações e cores do Launcher continua funcionando."
                    )
                }
            }
            AnimatedItem { ctx ->
                FpsStableCard(modifier = Modifier.fillMaxWidth().animated(ctx))
            }
            AnimatedItem { ctx ->
                CleanMenuCard(modifier = Modifier.fillMaxWidth().animated(ctx))
            }
            //动画设置板块
            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    SwitchSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Top,
                        unit = AllSettings.launcherSwapAnimEnabled,
                        title = stringResource(R.string.settings_launcher_swap_anim_enabled_title),
                        summary = stringResource(R.string.settings_launcher_swap_anim_enabled_summary)
                    )

                    IntSliderSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.launcherAnimateSpeedLevel,
                        title = stringResource(R.string.settings_launcher_animate_speed_title),
                        summary = stringResource(R.string.settings_launcher_animate_speed_summary),
                        valueRange = AllSettings.launcherAnimateSpeedLevel.floatRange,
                        valueText = { value -> "×" + (value / 10f) },
                        enabled = AllSettings.launcherSwapAnimEnabled.state,
                    )

                    //Plag Launcher: the style of the animation (bubbles, bounce, jelly...) and a preview of it
                    ListSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle,
                        unit = AllSettings.launcherAnimationStyle,
                        items = AnimationStyle.entries,
                        title = stringResource(R.string.plag_anim_style_title),
                        summary = stringResource(R.string.plag_anim_style_summary),
                        getItemText = { stringResource(it.textRes) },
                        enabled = AllSettings.launcherSwapAnimEnabled.state
                    )

                    AnimationStylePreview(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Middle
                    )

                }
            }


                                }
                                else -> {
            //Plag Launcher: the Microsoft login needs an app registered with Microsoft and approved by Mojang
            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    val clientId = AllSettings.microsoftClientId.state
                    val clientIdValid = MicrosoftClientId.isValid(clientId)
                    TextInputSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Single,
                        unit = AllSettings.microsoftClientId,
                        title = stringResource(R.string.plag_ms_client_title),
                        summary = stringResource(R.string.plag_ms_client_summary),
                        label = stringResource(R.string.plag_ms_client_label),
                        isError = clientId.isNotBlank() && !clientIdValid,
                        supportingText = {
                            Text(
                                text = stringResource(
                                    when {
                                        clientId.isNotBlank() && clientIdValid -> R.string.plag_ms_client_hint_ok
                                        clientId.isNotBlank() -> R.string.plag_ms_client_hint_invalid
                                        MicrosoftClientId.isValid(MicrosoftClientId.builtIn()) -> R.string.plag_ms_client_hint_built_in
                                        else -> R.string.plag_ms_client_hint_none
                                    }
                                )
                            )
                        }
                    )
                }
            }

            AnimatedItem { ctx ->
                SettingsCardColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animated(ctx)
                ) {
                    //这些镜像源都是为了改善中国大陆内陆的网络环境而存在的
                    //境外不需要这些镜像源，反而可能拖慢境外的下载速度
                    //所以不应该向中国境外开放这些选项
                    val isChinaMainland = remember { isChinaMainland() }
                    if (isChinaMainland) {
                        ListSettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Top,
                            unit = AllSettings.gameDownloadSource,
                            items = MirrorSourceType.entries,
                            title = stringResource(R.string.settings_launcher_mirror_game_source_title),
                            getItemText = { stringResource(it.textRes) }
                        )

                        ListSettingsCard(
                            modifier = Modifier.fillMaxWidth(),
                            position = CardPosition.Middle,
                            unit = AllSettings.addonPlatformSource,
                            items = MirrorSourceType.entries,
                            title = stringResource(R.string.settings_launcher_mirror_addon_platform_source_title),
                            getItemText = { stringResource(it.textRes) }
                        )
                    }

                    IntSliderSettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = if (isChinaMainland) {
                            CardPosition.Middle
                        } else {
                            CardPosition.Top
                        },
                        unit = AllSettings.launcherLogRetentionDays,
                        title = stringResource(R.string.settings_launcher_log_retention_days_title),
                        summary = stringResource(R.string.settings_launcher_log_retention_days_summary),
                        valueRange = AllSettings.launcherLogRetentionDays.floatRange,
                        suffix = stringResource(R.string.unit_day)
                    )

                    SettingsCard(
                        modifier = Modifier.fillMaxWidth(),
                        position = CardPosition.Bottom,
                        title = stringResource(R.string.settings_launcher_log_share_title),
                        summary = stringResource(R.string.settings_launcher_log_share_summary),
                        onClick = {
                            TaskSystem.submitTask(
                                Task.runTask(
                                    id = "ZIP_LOGS",
                                    task = { task ->
                                        task.updateProgress(-1f)
                                        task.updateMessage(androidText(R.string.settings_launcher_log_share_packing))
                                        val logsFile = File(PathManager.DIR_CACHE, "logs.zip")
                                        Logger.pack(logsFile)
                                        task.updateProgress(1f)
                                        task.updateMessage(null)
                                        //分享压缩包
                                        shareFile(
                                            context = context,
                                            file = logsFile
                                        )
                                    },
                                    onError = { e ->
                                        Logger.error(TAG, "Failed to package log files.", e)
                                    }
                                )
                            )
                        }
                    )
                }
            }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { overlayOpen = false }) { Text("Fechar") }
                }
            ) }

        }
    }
}

@Composable
private fun CustomColorOperation(
    customColorOperation: CustomColorOperation,
    updateOperation: (CustomColorOperation) -> Unit
) {
    when (customColorOperation) {
        is CustomColorOperation.None -> {}
        is CustomColorOperation.Dialog -> {
            var tempColor by remember {
                mutableStateOf(Color(AllSettings.launcherCustomColor.getValue()))
            }
            //配色主题临时状态
            val originalStyle = remember { AllSettings.launcherCustomPaletteStyle.getValue() }
            var paletteStyle by remember {
                mutableStateOf(originalStyle)
            }

            val colorController = rememberColorPickerController(initialColor = tempColor)
            val currentColor by remember(colorController) { colorController.color }

            CustomThemeDialog(
                colorController = colorController,
                paletteStyle = paletteStyle,
                onPaletteStyleChange = { style ->
                    paletteStyle = style
                    AllSettings.launcherCustomPaletteStyle.updateState(style)
                },
                onChangeFinished = {
                    AllSettings.launcherCustomColor.updateState(currentColor.toArgb())
                },
                onCancel = {
                    //还原颜色、配色主题
                    AllSettings.launcherCustomColor.updateState(colorController.getOriginalColor().toArgb())
                    AllSettings.launcherCustomPaletteStyle.updateState(originalStyle)
                    updateOperation(CustomColorOperation.None)
                },
                onConfirm = { selectedColor ->
                    AllSettings.launcherCustomColor.save(selectedColor.toArgb())
                    AllSettings.launcherCustomPaletteStyle.save(paletteStyle)
                    updateOperation(CustomColorOperation.None)
                },
            )
        }
    }
}

@Composable
private fun CustomThemeDialog(
    colorController: ColorPickerController,
    paletteStyle: PaletteStyle,
    onPaletteStyleChange: (PaletteStyle) -> Unit,
    onChangeFinished: () -> Unit = {},
    onCancel: () -> Unit,
    onConfirm: (Color) -> Unit,
) {
    val selectedColor by colorController.color
    val selectedHex = remember(selectedColor) {
        selectedColor.toHex()
    }

    /**
     * 是否开启编辑Hex对话框
     */
    var editHex by remember {
        mutableStateOf(false)
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .heightIn(max = rememberDialogMaxHeight())
                .fillMaxHeight(),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .padding(all = 16.dp)
                    .heightIn(max = (maxHeight - 32.dp).coerceAtMost(rememberDialogMaxHeight()))
                    .wrapContentHeight(),
                shadowElevation = 3.dp,
                color = cardColor(false),
                contentColor = onCardColor(),
                shape = MaterialTheme.shapes.extraLarge,
                border = plagDialogBorder()
            ) {
                Column(
                    modifier = Modifier.padding(all = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_launcher_color_theme_title),
                        style = MaterialTheme.typography.titleMedium
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .wrapContentHeight()
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val scrollState = rememberLazyListState()
                            //颜色风格
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fadeEdge(scrollState)
                                    .nonInteractiveScrollbar(
                                        state = scrollState.scrollIndicatorState!!,
                                        orientation = Orientation.Vertical,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                state = scrollState,
                            ) {
                                //标题
                                item {
                                    Text(
                                        text = stringResource(R.string.settings_launcher_color_theme_style),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }

                                items(PaletteStyle.entries) { style ->
                                    RadioCard(
                                        selected = paletteStyle == style,
                                        text = style.name,
                                        onClick = {
                                            onPaletteStyleChange(style)
                                        }
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScrollWithBar(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HueBarPicker(
                                    modifier = Modifier
                                        .height(30.dp)
                                        .fillMaxWidth(),
                                    controller = colorController,
                                    onChangeFinished = onChangeFinished
                                )

                                //颜色预览
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    val originalColor = remember {
                                        colorController.getOriginalColor()
                                    }

                                    //初始颜色
                                    Text(
                                        text = originalColor.toHex(),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(30.dp)
                                            .background(color = originalColor)
                                    )
                                }

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    //当前颜色
                                    Text(
                                        text = selectedHex,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(30.dp)
                                                .background(color = selectedColor)
                                        )
                                        //手动编辑Hex
                                        IconButton(
                                            modifier = Modifier.size(36.dp),
                                            onClick = { editHex = true }
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_edit_outlined),
                                                contentDescription = stringResource(R.string.theme_color_picker_edit_hex)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        FilledTonalButton(
                            shape = PlagCorners.buttonShape,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onChangeFinished()
                                onCancel()
                            }
                        ) {
                            MarqueeText(text = stringResource(R.string.generic_cancel))
                        }
                        Button(
                            shape = PlagCorners.buttonShape,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onConfirm(selectedColor)
                            }
                        ) {
                            MarqueeText(text = stringResource(R.string.generic_confirm))
                        }
                    }
                }
            }
        }
    }

    if (editHex) {
        var value by remember {
            mutableStateOf(selectedHex)
        }
        val newColor = remember(value) {
            //尝试转换为颜色对象
            value.toColorOrNull()
        }

        SimpleEditDialog(
            title = stringResource(R.string.theme_color_picker_edit_hex),
            value = value,
            onValueChange = { new ->
                value = new
            },
            isError = newColor == null,
            supportingText = {
                if (newColor == null) {
                    Text(text = stringResource(R.string.theme_color_picker_edit_hex_invalid))
                }
            },
            onDismissRequest = { editHex = false },
            onConfirm = {
                if (newColor != null) {
                    colorController.setColor(newColor.copy(alpha = 1f))
                    editHex = false
                }
            }
        )
    }
}

private sealed interface BackgroundOperation {
    data object None : BackgroundOperation
    data object PreReset : BackgroundOperation
    data object Reset : BackgroundOperation
}

@Composable
private fun CustomBackground(
    backgroundViewModel: BackgroundViewModel,
    submitError: (ErrorViewModel.ThrowableMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var operation by remember { mutableStateOf<BackgroundOperation>(BackgroundOperation.None) }

    BackgroundOperation(
        operation = operation,
        changeOperation = { operation = it },
        backgroundViewModel = backgroundViewModel
    )

    val importErrorText = stringResource(R.string.error_import_image)
    val importPicked: (List<Uri>?) -> Unit = { result ->
        if (result != null) {
            TaskSystem.submitTask(
                Task.runTask(
                    dispatcher = Dispatchers.IO,
                    task = { task ->
                        task.updateMessage(androidText(R.string.settings_launcher_background_importing))
                        backgroundViewModel.import(context, result[0] /* 取决于上面的allowMultiple，此处一定会是单个元素的列表 */)
                    },
                    onError = { th ->
                        backgroundViewModel.delete()
                        submitError(
                            ErrorViewModel.ThrowableMessage(
                                title = androidText(importErrorText),
                                message = androidText(th.getMessageOrToString())
                            )
                        )
                    }
                )
            )
        }
    }
    val filePicker = rememberLauncherForActivityResult(
        contract = MediaPickerContract(
            allowImages = true,
            allowVideos = true,
            allowMultiple = false
        ),
        onResult = importPicked
    )
    //Plag Launcher r0.2.4: the explicit "Carregar vídeo" and "Carregar imagem" buttons
    val videoPicker = rememberLauncherForActivityResult(
        contract = MediaPickerContract(
            allowImages = false,
            allowVideos = true,
            allowMultiple = false
        ),
        onResult = importPicked
    )
    val imagePicker = rememberLauncherForActivityResult(
        contract = MediaPickerContract(
            allowImages = true,
            allowVideos = false,
            allowMultiple = false
        ),
        onResult = importPicked
    )

    Column(modifier = modifier) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable { filePicker.launch(Unit) }
                .padding(all = 16.dp),
        ) {
            TitleAndSummary(
                title = stringResource(R.string.settings_launcher_background_title),
                summary = stringResource(R.string.settings_launcher_background_summary),
            )
        }

        AnimatedVisibility(
            modifier = Modifier.padding(horizontal = 16.dp),
            visible = backgroundViewModel.isValid
        ) {
            IconTextButton(
                painter = painterResource(R.drawable.ic_restart_alt),
                text = stringResource(R.string.generic_reset),
                onClick = {
                    if (operation == BackgroundOperation.None) {
                        operation = BackgroundOperation.PreReset
                    }
                }
            )
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconTextButton(
            painter = painterResource(R.drawable.ic_video_settings),
            text = stringResource(R.string.plag_load_video),
            onClick = { videoPicker.launch(Unit) }
        )
        IconTextButton(
            painter = painterResource(R.drawable.ic_image_outlined),
            text = stringResource(R.string.plag_load_image),
            onClick = { imagePicker.launch(Unit) }
        )
    }
    }
}

@Composable
private fun BackgroundOperation(
    operation: BackgroundOperation,
    changeOperation: (BackgroundOperation) -> Unit,
    backgroundViewModel: BackgroundViewModel
) {
    when (operation) {
        is BackgroundOperation.None -> {}
        is BackgroundOperation.PreReset -> {
            SimpleAlertDialog(
                title = stringResource(R.string.generic_reset),
                text = stringResource(R.string.settings_launcher_background_reset_message),
                onConfirm = {
                    changeOperation(BackgroundOperation.Reset)
                },
                onDismiss = {
                    changeOperation(BackgroundOperation.None)
                }
            )
        }
        is BackgroundOperation.Reset -> {
            LaunchedEffect(Unit) {
                backgroundViewModel.delete()
                changeOperation(BackgroundOperation.None)
            }
        }
    }
}

/**
 * Plag Launcher r0.1.8: the Stream panel (light live mode, platform shortcuts, voice) moved from the home screen to
 * the settings. It opens the same dialog; the voice mod shortcut opens the Modrinth search in the browser.
 */
@Composable
private fun StreamSettingsCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var show by remember { mutableStateOf(false) }

    SettingsCard(
        modifier = modifier,
        position = CardPosition.Single
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { show = true }
                .padding(all = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                modifier = Modifier.size(24.dp),
                painter = painterResource(R.drawable.ic_video_settings),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            TitleAndSummary(
                modifier = Modifier.weight(1f),
                title = stringResource(R.string.stream_title),
                summary = stringResource(R.string.home_stream_settings_summary)
            )
        }
    }

    if (show) {
        TokitoStreamDialog(
            onOpenLibrary = {
                //the mods screen belongs to the home navigation: here the voice mods are opened on the web
                TokitoLinks.open(context, "https://modrinth.com/mods?q=voice%20chat")
            },
            onOpenLink = { TokitoLinks.open(context, it) },
            onDismiss = { show = false }
        )
    }
}
