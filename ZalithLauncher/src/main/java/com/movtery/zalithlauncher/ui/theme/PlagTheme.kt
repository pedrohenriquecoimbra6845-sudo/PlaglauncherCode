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

package com.movtery.zalithlauncher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * "Plag": the black, white and gray theme of Plag Launcher. There is no hue at all: every surface is a step of
 * gray, the accent is white (dark theme) or almost black (light theme). Only the error colors keep a red,
 * because a red warning has to stay readable. All values were chosen for this project.
 */
internal val plagDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFF2F2F2),
    onPrimary = Color(0xFF0A0A0A),
    primaryContainer = Color(0xFF2A2A2A),
    onPrimaryContainer = Color(0xFFEDEDED),
    secondary = Color(0xFFBDBDBD),
    onSecondary = Color(0xFF101010),
    secondaryContainer = Color(0xFF333333),
    onSecondaryContainer = Color(0xFFE4E4E4),
    tertiary = Color(0xFF9E9E9E),
    onTertiary = Color(0xFF101010),
    tertiaryContainer = Color(0xFF3D3D3D),
    onTertiaryContainer = Color(0xFFE0E0E0),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF050505),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF080808),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF1C1C1C),
    onSurfaceVariant = Color(0xFFB5B5B5),
    outline = Color(0xFF7A7A7A),
    outlineVariant = Color(0xFF333333),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFEDEDED),
    inverseOnSurface = Color(0xFF101010),
    inversePrimary = Color(0xFF2B2B2B),
    surfaceDim = Color(0xFF030303),
    surfaceBright = Color(0xFF2E2E2E),
    surfaceContainerLowest = Color(0xFF020202),
    surfaceContainerLow = Color(0xFF0E0E0E),
    surfaceContainer = Color(0xFF151515),
    surfaceContainerHigh = Color(0xFF1D1D1D),
    surfaceContainerHighest = Color(0xFF262626),
)

internal val plagLight: ColorScheme = lightColorScheme(
    primary = Color(0xFF1A1A1A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE6E6E6),
    onPrimaryContainer = Color(0xFF111111),
    secondary = Color(0xFF4A4A4A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCDCDC),
    onSecondaryContainer = Color(0xFF1A1A1A),
    tertiary = Color(0xFF6B6B6B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD6D6D6),
    onTertiaryContainer = Color(0xFF1A1A1A),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7F7F7),
    onBackground = Color(0xFF121212),
    surface = Color(0xFFF7F7F7),
    onSurface = Color(0xFF121212),
    surfaceVariant = Color(0xFFE3E3E3),
    onSurfaceVariant = Color(0xFF4A4A4A),
    outline = Color(0xFF7D7D7D),
    outlineVariant = Color(0xFFCACACA),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2B2B2B),
    inverseOnSurface = Color(0xFFF2F2F2),
    inversePrimary = Color(0xFFEDEDED),
    surfaceDim = Color(0xFFDADADA),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F1F1),
    surfaceContainer = Color(0xFFEBEBEB),
    surfaceContainerHigh = Color(0xFFE5E5E5),
    surfaceContainerHighest = Color(0xFFDFDFDF),
)

/** Palette of the Liquid Glass "Plag" mode: dark gray glass, always in the dark theme */
internal val glassMono: ColorScheme = plagDark


/** PlagPunk Pre-Beta: black glass surfaces, red neon and cyan secondary signals. */
internal val plagPunkDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFFF4655),
    onPrimary = Color(0xFF170609),
    primaryContainer = Color(0xFF4A101B),
    onPrimaryContainer = Color(0xFFFFD9DE),
    secondary = Color(0xFF22DDF2),
    onSecondary = Color(0xFF001519),
    secondaryContainer = Color(0xFF073B43),
    onSecondaryContainer = Color(0xFFB9F6FF),
    tertiary = Color(0xFFFF3F9A),
    onTertiary = Color(0xFF240013),
    tertiaryContainer = Color(0xFF4C1231),
    onTertiaryContainer = Color(0xFFFFD8E9),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF09070B),
    onBackground = Color(0xFFF6EAF0),
    surface = Color(0xFF100B12),
    onSurface = Color(0xFFF6EAF0),
    surfaceVariant = Color(0xFF21121C),
    onSurfaceVariant = Color(0xFFD7B9C7),
    outline = Color(0xFF8E344E),
    outlineVariant = Color(0xFF48202F),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFF6EAF0),
    inverseOnSurface = Color(0xFF21121C),
    inversePrimary = Color(0xFF9F2438),
    surfaceDim = Color(0xFF080609),
    surfaceBright = Color(0xFF30202B),
    surfaceContainerLowest = Color(0xFF060508),
    surfaceContainerLow = Color(0xFF130C14),
    surfaceContainer = Color(0xFF1A101A),
    surfaceContainerHigh = Color(0xFF241421),
    surfaceContainerHighest = Color(0xFF301A2A),
)

/** Plag Launcher r0.2.7: the New Year layout. Night navy with gold, magenta and ice-blue light. */
internal val newYearDark: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFD54A),
    onPrimary = Color(0xFF2B2000),
    primaryContainer = Color(0xFF4A3A00),
    onPrimaryContainer = Color(0xFFFFEDB0),
    secondary = Color(0xFFFF4FD8),
    onSecondary = Color(0xFF3A0030),
    secondaryContainer = Color(0xFF4A0E41),
    onSecondaryContainer = Color(0xFFFFB0EE),
    tertiary = Color(0xFF3DF0FF),
    onTertiary = Color(0xFF00252A),
    tertiaryContainer = Color(0xFF0B3C44),
    onTertiaryContainer = Color(0xFF8CF7FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF070A1A),
    onBackground = Color(0xFFF1EEFF),
    surface = Color(0xFF0B1024),
    onSurface = Color(0xFFF1EEFF),
    surfaceVariant = Color(0xFF1A1E3A),
    onSurfaceVariant = Color(0xFFC9C6E6),
    outline = Color(0xFF6A6FA8),
    outlineVariant = Color(0xFF2B3060),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFF1EEFF),
    inverseOnSurface = Color(0xFF1A1E3A),
    inversePrimary = Color(0xFF7A5C00),
    surfaceDim = Color(0xFF060816),
    surfaceBright = Color(0xFF272C52),
    surfaceContainerLowest = Color(0xFF050714),
    surfaceContainerLow = Color(0xFF0D1228),
    surfaceContainer = Color(0xFF131833),
    surfaceContainerHigh = Color(0xFF1B2142),
    surfaceContainerHighest = Color(0xFF242B54),
)

internal val plagPunkLight: ColorScheme = lightColorScheme(
    primary = Color(0xFFB51F3A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9DE),
    onPrimaryContainer = Color(0xFF41000F),
    secondary = Color(0xFF006875),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB9F6FF),
    onSecondaryContainer = Color(0xFF001F25),
    tertiary = Color(0xFF9A245C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E9),
    onTertiaryContainer = Color(0xFF3D0020),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFF7FA),
    onBackground = Color(0xFF211116),
    surface = Color(0xFFFFF7FA),
    onSurface = Color(0xFF211116),
    surfaceVariant = Color(0xFFF4DDE5),
    onSurfaceVariant = Color(0xFF514047),
    outline = Color(0xFF856B74),
    outlineVariant = Color(0xFFD8BFC8),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF362930),
    inverseOnSurface = Color(0xFFFFECF2),
    inversePrimary = Color(0xFFFFB2BF),
    surfaceDim = Color(0xFFE5D6DC),
    surfaceBright = Color(0xFFFFF7FA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFEFF4),
    surfaceContainer = Color(0xFFF9E8EE),
    surfaceContainerHigh = Color(0xFFF3E1E8),
    surfaceContainerHighest = Color(0xFFEDDBE2),
)
