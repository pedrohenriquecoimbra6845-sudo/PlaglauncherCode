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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.ui.screens.content.elements.CategoryItem
import com.movtery.zalithlauncher.ui.theme.LauncherStyle
import com.movtery.zalithlauncher.ui.theme.LocalPlagPalette
import com.movtery.zalithlauncher.ui.theme.plagButtonSurface
import com.movtery.zalithlauncher.ui.theme.tokitoPanel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private data class TabBounds(val x: Float, val y: Float, val width: Float, val height: Float)

/**
 * Plag Launcher: the tabs of a screen (settings, version, downloads). The horizontal row, the grid and the vertical rail
 * behave the same way, in every launcher style:
 *
 * - a selection bubble slides to the selected tab with a spring (it is placed in the layout phase, so a slide does not
 *   recompose the tabs) and swells a little while the finger drags;
 * - the finger can drag along the tabs, and the next tab is selected when the finger has crossed 70% of the size of a tab
 *   (its height on the rail, its width in a row) instead of a fixed number of pixels;
 * - a selected tab that is out of sight scrolls into view.
 */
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
    val hasPalette = LocalPlagPalette.current != null
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val bounds = remember { mutableStateMapOf<Int, TabBounds>() }
    val rootPosition = remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var dragging by remember { mutableStateOf(false) }
    val selectedIndex = items.indexOfFirst(isSelected)
    val selectedBounds = bounds[selectedIndex]
    val bubbleShape = if (liquidGlass) RoundedCornerShape(50) else MaterialTheme.shapes.small

    //the bubble: it jumps to the first place it gets and slides after that (it never flies in from the corner)
    val bubbleX = remember { Animatable(0f) }
    val bubbleY = remember { Animatable(0f) }
    val bubbleW = remember { Animatable(0f) }
    val bubbleH = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    LaunchedEffect(selectedBounds) {
        val b = selectedBounds ?: return@LaunchedEffect
        val spec = spring<Float>(dampingRatio = 0.78f, stiffness = 560f)
        if (!placed) {
            bubbleX.snapTo(b.x)
            bubbleY.snapTo(b.y)
            bubbleW.snapTo(b.width)
            bubbleH.snapTo(b.height)
            placed = true
        } else {
            launch { bubbleX.animateTo(b.x, spec) }
            launch { bubbleY.animateTo(b.y, spec) }
            launch { bubbleW.animateTo(b.width, spec) }
            launch { bubbleH.animateTo(b.height, spec) }
        }
    }
    val swell = animateFloatAsState(
        targetValue = if (dragging) 1.08f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "tab_bubble_swell"
    )

    //a selected tab that is out of sight comes into view (the tabs are selected by dragging, so the finger may go past the edge)
    LaunchedEffect(selectedIndex, selectedBounds != null, containerSize, vertical, gridColumns) {
        val b = selectedBounds ?: return@LaunchedEffect
        val margin = 8f
        if (vertical) {
            when {
                b.y < margin -> vScroll.animateScrollBy(b.y - margin)
                b.y + b.height > containerSize.height - margin ->
                    vScroll.animateScrollBy(b.y + b.height - (containerSize.height - margin))
            }
        } else if (gridColumns <= 1) {
            when {
                b.x < margin -> hScroll.animateScrollBy(b.x - margin)
                b.x + b.width > containerSize.width - margin ->
                    hScroll.animateScrollBy(b.x + b.width - (containerSize.width - margin))
            }
        }
    }

    Box(
        modifier = modifier
            .then(
                if (style.isFloating) Modifier.tokitoPanel(
                    shape = RoundedCornerShape(style.panelCornerDp.dp),
                    tint = MaterialTheme.colorScheme.surfaceContainerLow
                ) else Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)
            )
            .onGloballyPositioned {
                rootPosition.value = it.positionInRoot()
                if (containerSize != it.size) containerSize = it.size
            }
    ) {
        if (selectedBounds != null && placed) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(bubbleX.value.roundToInt(), bubbleY.value.roundToInt()) }
                    .layout { measurable, _ ->
                        val w = bubbleW.value.roundToInt().coerceAtLeast(0)
                        val h = bubbleH.value.roundToInt().coerceAtLeast(0)
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(w, h) { placeable.place(0, 0) }
                    }
                    .graphicsLayer {
                        scaleX = swell.value
                        scaleY = swell.value
                    }
                    .clip(bubbleShape)
                    .then(
                        if (liquidGlass || hasPalette) Modifier.plagButtonSurface(shape = bubbleShape, selected = true)
                        else Modifier.background(MaterialTheme.colorScheme.primary, bubbleShape)
                    )
            )
        }

        if (vertical) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .verticalScroll(vScroll)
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
                        onDragging = { dragging = it },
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
                items.chunked(gridColumns.coerceAtLeast(1)).forEachIndexed { rowIndex, rowItems ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowItems.forEachIndexed { index, item ->
                            val globalIndex = rowIndex * gridColumns + index
                            BottomTab(
                                item = item,
                                selected = isSelected(item),
                                liquidGlass = liquidGlass,
                                vertical = false,
                                onClick = { onSelect(item) },
                                onDragSelect = { direction -> rowItems.getOrNull(index + direction)?.let(onSelect) },
                                onDragging = { dragging = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .onGloballyPositioned { coordinates ->
                                        val p = coordinates.positionInRoot() - rootPosition.value
                                        val next = TabBounds(p.x, p.y, coordinates.size.width.toFloat(), coordinates.size.height.toFloat())
                                        if (bounds[globalIndex] != next) bounds[globalIndex] = next
                                    }
                            )
                        }
                        repeat((gridColumns - rowItems.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(hScroll)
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
                        onDragging = { dragging = it },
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
    onDragging: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else onSurface
    val shape = if (liquidGlass) RoundedCornerShape(50) else MaterialTheme.shapes.small
    val hasPalette = LocalPlagPalette.current != null
    //the selected look is the bubble that slides under the tabs; only the tabs that are not selected have a surface of their own
    val tabSurface = when {
        selected || liquidGlass -> Modifier.background(Color.Transparent, shape)
        hasPalette -> Modifier.plagButtonSurface(shape = shape, selected = false)
        else -> Modifier.border(1.dp, onSurface.copy(alpha = 0.72f), shape)
    }

    val dragSelect by rememberUpdatedState(onDragSelect)
    val dragState by rememberUpdatedState(onDragging)
    //the same gesture on the row, the grid and the rail: the finger drags along the tabs
    val gestureModifier = Modifier.pointerInput(vertical) {
        var dragDistance = 0f
        //70% of the size of the tab (its height on the rail, its width in a row), never less than 40 px
        val step = ((if (vertical) size.height else size.width) * 0.7f).coerceAtLeast(40f)
        detectDragGestures(
            onDragStart = {
                dragDistance = 0f
                dragState(true)
            },
            onDragEnd = {
                dragDistance = 0f
                dragState(false)
            },
            onDragCancel = {
                dragDistance = 0f
                dragState(false)
            },
            onDrag = { change, amount ->
                change.consume()
                dragDistance += if (vertical) amount.y else amount.x
                // Advance as the finger crosses each tab-sized threshold, rather than
                // waiting for gesture end (which could be consumed by the scroll parent).
                while (abs(dragDistance) >= step) {
                    val direction = if (dragDistance > 0f) 1 else -1
                    dragSelect(direction)
                    dragDistance -= direction * step
                }
            }
        )
    }

    val iconScale = animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "tab_icon_scale"
    )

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
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = iconScale.value
                    scaleY = iconScale.value
                }
            ) {
                item.icon()
            }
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
