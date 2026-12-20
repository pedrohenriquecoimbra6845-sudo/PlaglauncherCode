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

package com.movtery.layer_controller.observable

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import com.movtery.layer_controller.event.EventHandler

/**
 * 帧级触控事件处理器
 */
class TouchProcessor(
    private val eventHandler: EventHandler,
    private val widgetPosition: (ObservableWidget) -> Offset,
) {
    /**
     * 判断指针坐标是否在控件矩形区域内
     */
    private val hitTest: (widget: ObservableWidget, position: Offset) -> Boolean = { widget, position ->
        val size = widget.internalRenderSize
        val offset = widgetPosition(widget)
        position.x in offset.x..(offset.x + size.width) &&
                position.y in offset.y..(offset.y + size.height)
    }

    // Buffers reutilizados no caminho quente de entrada (movimentos de toque).
    private val targetsBuffer = mutableListOf<ObservableWidget>()
    private val activeWidgetsBuffer = mutableListOf<ObservableWidget>()
    private val outOfBoundsBuffer = mutableListOf<ObservableWidget>()
    private val removedBuffer = mutableListOf<ObservableWidget>()
    private val backInBoundsBuffer = mutableListOf<ObservableWidget>()
    private val remainingBuffer = mutableListOf<ObservableWidget>()



    /**
     * 处理单帧指针事件
     * @param visibleWidgets 预过滤后的可见控件列表
     * @param allLayers 所有控件层
     * @param consumeEvent 消费事件的回调
     * @param markPointerAsMoveOnly 标记指针为仅移动的回调
     */
    fun processFrame(
        session: PointerEventBus,
        change: PointerInputChange,
        visibleWidgets: List<ObservableWidget>,
        allLayers: List<ObservableControlLayer>,
        consumeEvent: (PointerInputChange) -> Unit,
        markPointerAsMoveOnly: (PointerId) -> Unit,
    ) {
        val pointerId = change.id
        val position = change.position

        // Reutiliza buffers para evitar listas temporárias em cada movimento.
        targetsBuffer.clear()
        findTargets(visibleWidgets, position, targetsBuffer)
        handleOutOfBounds(session, pointerId, position, allLayers)

        routeToTargets(
            session = session,
            change = change,
            pointerId = pointerId,
            targets = targetsBuffer,
            allLayers = allLayers,
            consumeEvent = consumeEvent,
            markPointerAsMoveOnly = markPointerAsMoveOnly,
        )
    }

    /**
     * 从可见控件中找出当前指针命中的目标控件
     */
    private fun findTargets(
        visibleWidgets: List<ObservableWidget>,
        position: Offset,
        hits: MutableList<ObservableWidget>,
    ) {
        var deepIndex = -1
        for (widget in visibleWidgets) {
            if (!widget.canTouch() || !hitTest(widget, position)) continue
            hits.add(widget)
            if (deepIndex == -1 && widget.supportsDeepTouchDetection()) deepIndex = hits.lastIndex
        }
        if (deepIndex == -1) return
        for (i in hits.lastIndex downTo deepIndex) {
            if (i > deepIndex || hits[i].canProcess()) hits.removeAt(i)
        }
    }

    /**
     * 处理活跃控件的越界释放
     */
    private fun handleOutOfBounds(
        session: PointerEventBus,
        pointerId: PointerId,
        position: Offset,
        allLayers: List<ObservableControlLayer>,
    ) {
        session.copyActiveWidgets(pointerId, outOfBoundsBuffer)
        if (outOfBoundsBuffer.isEmpty()) return

        removedBuffer.clear()
        backInBoundsBuffer.clear()
        for (widget in outOfBoundsBuffer) {
            if (!widget.behavior.releaseOnOutOfBounds) continue
            if (!hitTest(widget, position)) {
                widget.onReleaseEvent(eventHandler, allLayers)
                removedBuffer.add(widget)
            } else {
                backInBoundsBuffer.add(widget)
            }
        }

        if (removedBuffer.isNotEmpty()) {
            remainingBuffer.clear()
            for (widget in outOfBoundsBuffer) {
                if (widget !in removedBuffer) remainingBuffer.add(widget)
            }
            session.setActiveWidgets(pointerId, remainingBuffer)
        }

        for (widget in backInBoundsBuffer) {
            widget.onPointerBackInBounds(eventHandler, allLayers)
        }

        session.copyActiveWidgets(pointerId, activeWidgetsBuffer)
        val currentWidgets = activeWidgetsBuffer
        if (
            currentWidgets.isEmpty() &&
            outOfBoundsBuffer.any { it.behavior is InteractionBehavior.Swipable }
        ) {
            session.enterSwipeChain(pointerId)
        }
        if (currentWidgets.isNotEmpty() && session.isInSwipeChain(pointerId)) {
            session.exitSwipeChain(pointerId)
        }
    }


    private fun routeToTargets(
        session: PointerEventBus,
        change: PointerInputChange,
        pointerId: PointerId,
        targets: List<ObservableWidget>,
        allLayers: List<ObservableControlLayer>,
        consumeEvent: (PointerInputChange) -> Unit,
        markPointerAsMoveOnly: (PointerId) -> Unit,
    ) {
        if (targets.isEmpty()) return

        session.copyActiveWidgets(pointerId, activeWidgetsBuffer)
        val activeWidgets = activeWidgetsBuffer

        for (target in targets) {
            if (target.canProcess()) return

            //只允许可滑动且非可切换的控件通过
            if (
                session.isInSwipeChain(pointerId) &&
                !target.behavior.canBeSwipedTo
            ) {
                continue
            }

            target.onTouchEvent(
                eventHandler = eventHandler,
                allLayers = allLayers,
                activeWidgets = activeWidgets,
                addThis = {
                    session.addActiveWidget(pointerId, target)
                },
                consumeEvent = { shouldConsume ->
                    if (shouldConsume) {
                        consumeEvent(change)
                    } else {
                        markPointerAsMoveOnly(pointerId)
                    }
                },
            )
        }
    }
}
