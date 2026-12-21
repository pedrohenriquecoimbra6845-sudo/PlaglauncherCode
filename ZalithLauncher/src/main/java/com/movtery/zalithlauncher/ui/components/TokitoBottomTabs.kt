/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors (Zalith Launcher 2)
 * Modifications Copyright (C) 2026 Plag Launcher contributors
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

package com.movtery.zalithlauncher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.screens.content.elements.CategoryItem
import com.movtery.zalithlauncher.ui.theme.LocalPlagPalette
import com.movtery.zalithlauncher.ui.theme.plagButtonSurface
import com.movtery.zalithlauncher.ui.theme.tokitoPanel
import com.movtery.zalithlauncher.ui.theme.LauncherStyle

private data class TabBounds(val x: Float, val y: Float, val width: Float, val height: Float)

@Composable
fun TokitoBottomTabs(
    items: List<CategoryItem>,
    isSelected: (CategoryItem) -> Boolean,
    onSelect: (CategoryItem) -> Unit,
    modifier: Modifier = Modifier,
    gridColumns: Int = 1,
    vertical: Boolean = false
) {
    val style = AllSettings.launcherStyle.state
    val liquidGlass = style == LauncherStyle.LIQUID_GLASS
    val scroll = rememberScrollState()
    val bounds = remember { mutableStateMapOf<Int, TabBounds>() }
    val rootPosition = remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val selectedIndex = items.indexOfFirst(isSelected)
    val selectedBounds = bounds[selectedIndex]
    val density = LocalDensity.current

    val targetX = with(density) { ((selectedBounds?.x ?: 0f) / density.density).dp }
    val targetY = with(density) { ((selectedBounds?.y ?: 0f) / density.density).dp }
    val targetWidth = with(density) { ((selectedBounds?.width ?: 0f) / density.density).dp }
    val targetHeight = with(density) { ((selectedBounds?.height ?: 0f) / density.density).dp }
    val bubbleX = animateDpAsState(targetX, spring(dampingRatio = 0.82f, stiffness = 520f), label = "tab_bubble_x").value
    val bubbleY = animateDpAsState(targetY, spring(dampingRatio = 0.82f, stiffness = 520f), label = "tab_bubble_y").value
    val bubbleWidth = animateDpAsState(targetWidth, spring(dampingRatio = 0.82f, stiffness = 520f), label = "tab_bubble_width").value
    val bubbleHeight = animateDpAsState(targetHeight, spring(dampingRatio = 0.82f, stiffness = 520f), label = "tab_bubble_height").value

    Box(
        modifier = modifier
            .then(
                if (style.isFloating) Modifier.tokitoPanel(
                    shape = RoundedCornerShape(style.panelCornerDp.dp),
                    tint = MaterialTheme.colorScheme.surfaceContainerLow
                ) else Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)
            )
            .onGloballyPositioned { rootPosition.value = it.positionInRoot() }
    ) {
        if (liquidGlass && selectedBounds != null) {
            Box(
                modifier = Modifier
                    .offset(x = bubbleX, y = bubbleY)
                    .width(bubbleWidth)
                    .height(bubbleHeight)
                    .clip(RoundedCornerShape(50))
                    .plagButtonSurface(shape = RoundedCornerShape(50), selected = true)
            )
        }

        if (vertical) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 5.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items.forEachIndexed { index, item ->
                    if (item.division) {
                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
                        )
                    }
                    BottomTab(
                        item = item,
                        selected = isSelected(item),
                        liquidGlass = liquidGlass,
                        vertical = true,
                        onClick = { onSelect(item) },
                        onDragSelect = { direction -> items.getOrNull(index + direction)?.let(onSelect) },
                        dragEnabled = liquidGlass,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coordinates ->
                                val p = coordinates.positionInRoot() - rootPosition.value
                                val next = TabBounds(p.x, p.y, coordinates.size.width.toFloat(), coordinates.size.height.toFloat())
                                if (bounds[index] != next) bounds[index] = next
                            }
                    )
                }
            }
        } else if (gridColumns > 1) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items.chunked(gridColumns.coerceAtLeast(1)).forEach { rowItems ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowItems.forEachIndexed { index, item ->
                            BottomTab(
                                item = item,
                                selected = isSelected(item),
                                liquidGlass = liquidGlass,
                                vertical = false,
                                onClick = { onSelect(item) },
                                onDragSelect = { direction -> rowItems.getOrNull(index + direction)?.let(onSelect) },
                                dragEnabled = liquidGlass,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat((gridColumns - rowItems.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(scroll)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    if (item.division) {
                        Box(
                            Modifier.padding(horizontal = 4.dp).width(1.dp).height(30.dp)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f))
                        )
                    }
                    BottomTab(
                        item = item,
                        selected = isSelected(item),
                        liquidGlass = liquidGlass,
                        vertical = false,
                        onClick = { onSelect(item) },
                        onDragSelect = { direction -> items.getOrNull(index + direction)?.let(onSelect) },
                        dragEnabled = liquidGlass,
                        modifier = Modifier.onGloballyPositioned { coordinates ->
                            val p = coordinates.positionInRoot() - rootPosition.value
                            val next = TabBounds(p.x, p.y, coordinates.size.width.toFloat(), coordinates.size.height.toFloat())
                            if (bounds[index] != next) bounds[index] = next
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomTab(
    item: CategoryItem,
    selected: Boolean,
    liquidGlass: Boolean,
    vertical: Boolean,
    onClick: () -> Unit,
    onDragSelect: (Int) -> Unit,
    dragEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val containerColor = animateColorAsState(
        targetValue = if (selected && !liquidGlass) accent else Color.Transparent,
        label = "download_tab_container"
    ).value
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else onSurface
    val shape = if (liquidGlass) RoundedCornerShape(50) else MaterialTheme.shapes.small
    val hasPalette = LocalPlagPalette.current != null
    val tabSurface = when {
        liquidGlass -> Modifier.background(Color.Transparent, shape)
        hasPalette -> Modifier.plagButtonSurface(shape = shape, selected = selected)
        else -> Modifier.background(containerColor, shape).then(
            if (selected) Modifier else Modifier.border(1.dp, onSurface.copy(alpha = 0.72f), shape)
        )
    }

    val gestureModifier = if (dragEnabled) {
        Modifier.pointerInput(dragEnabled, vertical) {
            var dragDistance = 0f
            detectDragGestures(
                onDragEnd = { dragDistance = 0f },
                onDragCancel = { dragDistance = 0f },
                onDrag = { change, amount ->
                    change.consume()
                    dragDistance += if (vertical) amount.y else amount.x
                    // Advance as the finger crosses each tab-sized threshold, rather than
                    // waiting for gesture end (which could be consumed by the scroll parent).
                    while (kotlin.math.abs(dragDistance) >= 42f) {
                        val direction = if (dragDistance > 0f) 1 else -1
                        onDragSelect(direction)
                        dragDistance -= direction * 42f
                    }
                }
            )
        }
    } else Modifier

    Column(
        modifier = modifier
            .then(if (vertical) Modifier.fillMaxWidth() else Modifier.widthIn(min = 64.dp, max = 112.dp))
            .clip(shape)
            .then(tabSurface)
            .then(gestureModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = if (vertical) 5.dp else 8.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            item.icon()
        }
        Text(
            text = stringResource(item.textRes),
            style = MaterialTheme.typography.labelSmall,
            fontSize = if (vertical) 9.sp else 10.sp,
            lineHeight = 11.sp,
            color = content,
            textAlign = TextAlign.Center,
            maxLines = if (vertical) 2 else 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
