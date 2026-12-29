/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.components

import com.movtery.zalithlauncher.ui.components.pixel.PixelAwareDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.tokito.TokitoCapes
import com.movtery.zalithlauncher.ui.theme.plagDialogPanel
import kotlinx.coroutines.launch
import java.io.File

/** The tools of the painter of capes */
private enum class CapeTool(val label: Int) {
    PENCIL(R.string.plag_tool_pencil),
    ERASER(R.string.plag_tool_eraser),
    FILL(R.string.plag_tool_fill),
    PICKER(R.string.plag_tool_picker),
    LINE(R.string.plag_tool_line),
    RECT(R.string.plag_tool_rect),
    RECT_FILL(R.string.plag_tool_rect_fill)
}

private const val CW = TokitoCapes.FACE_W
private const val CH = TokitoCapes.FACE_H

/** The pixels of the face of the cape with undo and redo (60 steps) */
private class CapePixels(start: IntArray) {
    val pixels = mutableStateListOf<Int>().apply { addAll(start.toList()) }
    private val undoStack = ArrayDeque<IntArray>()
    private val redoStack = ArrayDeque<IntArray>()

    /** goes up when the stacks change, so the buttons know when they can be used */
    private var version by mutableIntStateOf(0)

    val canUndo: Boolean get() = version >= 0 && undoStack.isNotEmpty()
    val canRedo: Boolean get() = version >= 0 && redoStack.isNotEmpty()

    private fun snapshot() = pixels.toIntArray()

    private fun restore(data: IntArray) {
        for (i in data.indices) pixels[i] = data[i]
    }

    /** call BEFORE a change */
    fun checkpoint() {
        undoStack.addLast(snapshot())
        if (undoStack.size > 60) undoStack.removeFirst()
        redoStack.clear()
        version++
    }

    fun undo() {
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(snapshot())
        restore(previous)
        version++
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(snapshot())
        restore(next)
        version++
    }

    fun clear() {
        checkpoint()
        for (i in pixels.indices) pixels[i] = 0
    }

    operator fun get(x: Int, y: Int): Int = pixels[y * CW + x]

    fun set(x: Int, y: Int, color: Int) {
        if (x in 0 until CW && y in 0 until CH) pixels[y * CW + x] = color
    }

    /** Fills the area of the same color that touches (x, y) */
    fun flood(x: Int, y: Int, color: Int) {
        val target = this[x, y]
        fun same(a: Int, b: Int) = a == b || (android.graphics.Color.alpha(a) == 0 && android.graphics.Color.alpha(b) == 0)
        if (same(target, color)) return
        val queue = ArrayDeque<Int>()
        queue.addLast(y * CW + x)
        val seen = BooleanArray(CW * CH)
        seen[y * CW + x] = true
        while (queue.isNotEmpty()) {
            val index = queue.removeFirst()
            pixels[index] = color
            val px = index % CW
            val py = index / CW
            for ((dx, dy) in NEIGHBORS) {
                val nx = px + dx
                val ny = py + dy
                if (nx !in 0 until CW || ny !in 0 until CH) continue
                val ni = ny * CW + nx
                if (seen[ni] || !same(pixels[ni], target)) continue
                seen[ni] = true
                queue.addLast(ni)
            }
        }
    }

    private companion object {
        val NEIGHBORS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}

/** The cells of a straight line between two cells (Bresenham) */
private fun lineCells(x0: Int, y0: Int, x1: Int, y1: Int): List<Pair<Int, Int>> {
    val cells = ArrayList<Pair<Int, Int>>()
    var x = x0
    var y = y0
    val dx = kotlin.math.abs(x1 - x0)
    val dy = -kotlin.math.abs(y1 - y0)
    val sx = if (x0 < x1) 1 else -1
    val sy = if (y0 < y1) 1 else -1
    var err = dx + dy
    while (true) {
        cells.add(x to y)
        if (x == x1 && y == y1) break
        val e2 = 2 * err
        if (e2 >= dy) {
            err += dy
            x += sx
        }
        if (e2 <= dx) {
            err += dx
            y += sy
        }
    }
    return cells
}

private fun rectCells(x0: Int, y0: Int, x1: Int, y1: Int, filled: Boolean): List<Pair<Int, Int>> {
    val cells = ArrayList<Pair<Int, Int>>()
    val minX = minOf(x0, x1)
    val maxX = maxOf(x0, x1)
    val minY = minOf(y0, y1)
    val maxY = maxOf(y0, y1)
    for (y in minY..maxY) {
        for (x in minX..maxX) {
            if (filled || x == minX || x == maxX || y == minY || y == maxY) cells.add(x to y)
        }
    }
    return cells
}

private fun hsvOf(color: Int): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color, hsv)
    return hsv
}

/**
 * Plag Launcher r0.2.5: the painter of capes. The face of the cape is 10x16 pixels. Tools: pencil, eraser, fill, color picker
 * (eyedropper), line, rectangle and filled rectangle, mirror (paints both halves), undo, redo and clear. The colors come from a
 * square of colors (saturation and brightness) with a bar of hues, a code of the color, the recent colors and a base palette.
 */
@Composable
fun CapeEditorDialog(
    initial: File?,
    account: Account?,
    local: Boolean,
    onSaved: (saved: Boolean, applied: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val state = remember {
        CapePixels(
            initial?.let { TokitoCapes.readFace(it) }
                ?: IntArray(CW * CH) { 0xFF2B2B2B.toInt() }
        )
    }
    var tool by remember { mutableStateOf(CapeTool.PENCIL) }
    var mirror by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }

    val startHsv = remember { hsvOf(0xFFE53935.toInt()) }
    var hue by remember { mutableFloatStateOf(startHsv[0]) }
    var sat by remember { mutableFloatStateOf(startHsv[1]) }
    var value by remember { mutableFloatStateOf(startHsv[2]) }
    val selected: Int = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    val recent = remember { mutableStateListOf<Int>() }
    var hexText by remember { mutableStateOf("") }

    var name by remember { mutableStateOf(initial?.let { TokitoCapes.nameOf(it) } ?: "") }
    var saving by remember { mutableStateOf(false) }

    //what is being drawn with a line or a rectangle (only shown until the finger goes up)
    var preview by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }

    fun setColor(color: Int) {
        val hsv = hsvOf(color)
        hue = hsv[0]
        sat = hsv[1]
        value = hsv[2]
    }

    fun rememberColor(color: Int) {
        if (android.graphics.Color.alpha(color) == 0) return
        recent.remove(color)
        recent.add(0, color)
        while (recent.size > 14) recent.removeAt(recent.size - 1)
    }

    fun paintCell(x: Int, y: Int, color: Int) {
        state.set(x, y, color)
        if (mirror) state.set(CW - 1 - x, y, color)
    }

    //read when the finger touches (not when the screen is drawn), so a color that was just picked is the one that paints
    fun currentColor(): Int = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    fun toolColor(): Int = if (tool == CapeTool.ERASER) 0 else currentColor()

    fun saveCape(thenUse: Boolean) {
        saving = true
        scope.launch {
            val file = TokitoCapes.save(state.pixels.toIntArray(), name.ifBlank { "cape" }, replace = initial)
            var applied = false
            if (file != null && thenUse && account != null && local) {
                applied = TokitoCapes.apply(account, file)
            }
            saving = false
            onSaved(file != null, applied)
        }
    }

    PixelAwareDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .plagDialogPanel()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.plag_cape_editor_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(painter = painterResource(R.drawable.ic_close), contentDescription = null)
                    }
                }

                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val wide = maxWidth >= 480.dp
                    //the board takes the height that is left (wide) or a fixed size (narrow)
                    val cell: Dp = if (wide) ((maxHeight - 64.dp) / CH).coerceIn(10.dp, 26.dp) else 18.dp
                    val cellPx = with(LocalDensity.current) { cell.toPx() }

                    fun cellAt(position: Offset): Pair<Int, Int> =
                        (position.x / cellPx).toInt().coerceIn(0, CW - 1) to (position.y / cellPx).toInt().coerceIn(0, CH - 1)

                    val board: @Composable () -> Unit = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Canvas(
                                modifier = Modifier
                                    .size(width = cell * CW, height = cell * CH)
                                    .clip(RoundedCornerShape(4.dp))
                                    .pointerInput(tool, mirror) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            val first = cellAt(down.position)
                                            var last = first
                                            val shape = tool == CapeTool.LINE || tool == CapeTool.RECT || tool == CapeTool.RECT_FILL
                                            when (tool) {
                                                CapeTool.PENCIL, CapeTool.ERASER -> {
                                                    state.checkpoint()
                                                    val color = toolColor()
                                                    rememberColor(color)
                                                    paintCell(first.first, first.second, color)
                                                }

                                                CapeTool.FILL -> {
                                                    state.checkpoint()
                                                    val color = currentColor()
                                                    rememberColor(color)
                                                    state.flood(first.first, first.second, color)
                                                }

                                                CapeTool.PICKER -> {
                                                    val picked = state[first.first, first.second]
                                                    if (android.graphics.Color.alpha(picked) > 0) {
                                                        setColor(picked or 0xFF000000.toInt())
                                                        tool = CapeTool.PENCIL
                                                    }
                                                }

                                                else -> preview = listOf(first)
                                            }
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (change.changedToUp() || !change.pressed) {
                                                    change.consume()
                                                    break
                                                }
                                                if (change.positionChanged()) {
                                                    change.consume()
                                                    val now = cellAt(change.position)
                                                    when {
                                                        tool == CapeTool.PENCIL || tool == CapeTool.ERASER -> {
                                                            val color = toolColor()
                                                            lineCells(last.first, last.second, now.first, now.second)
                                                                .forEach { paintCell(it.first, it.second, color) }
                                                        }

                                                        shape -> preview = when (tool) {
                                                            CapeTool.LINE -> lineCells(first.first, first.second, now.first, now.second)
                                                            CapeTool.RECT -> rectCells(first.first, first.second, now.first, now.second, false)
                                                            else -> rectCells(first.first, first.second, now.first, now.second, true)
                                                        }
                                                    }
                                                    last = now
                                                }
                                            }
                                            if (shape) {
                                                val cells = preview
                                                preview = emptyList()
                                                if (cells.isNotEmpty()) {
                                                    state.checkpoint()
                                                    val color = currentColor()
                                                    rememberColor(color)
                                                    cells.forEach { paintCell(it.first, it.second, color) }
                                                }
                                            }
                                        }
                                    }
                            ) {
                                for (i in state.pixels.indices) {
                                    val x = (i % CW) * cellPx
                                    val y = (i / CW) * cellPx
                                    val color = state.pixels[i]
                                    //a transparent pixel is shown as a checker
                                    val checker = if (((i % CW) + (i / CW)) % 2 == 0) Color(0xFF5A5A5A) else Color(0xFF3C3C3C)
                                    drawRect(checker, Offset(x, y), Size(cellPx, cellPx))
                                    if (android.graphics.Color.alpha(color) > 0) {
                                        drawRect(Color(color), Offset(x, y), Size(cellPx, cellPx))
                                    }
                                }
                                for ((px, py) in preview) {
                                    drawRect(Color(selected).copy(alpha = 0.8f), Offset(px * cellPx, py * cellPx), Size(cellPx, cellPx))
                                }
                                if (showGrid) {
                                    val lineColor = Color.Black.copy(alpha = 0.22f)
                                    for (gx in 1 until CW) drawLine(lineColor, Offset(gx * cellPx, 0f), Offset(gx * cellPx, size.height), 1f)
                                    for (gy in 1 until CH) drawLine(lineColor, Offset(0f, gy * cellPx), Offset(size.width, gy * cellPx), 1f)
                                }
                                if (mirror) {
                                    drawLine(
                                        Color.Cyan.copy(alpha = 0.8f),
                                        Offset(size.width / 2, 0f),
                                        Offset(size.width / 2, size.height),
                                        2f
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(enabled = state.canUndo, onClick = { state.undo() }) {
                                    Text(text = stringResource(R.string.plag_tool_undo), style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(enabled = state.canRedo, onClick = { state.redo() }) {
                                    Text(text = stringResource(R.string.plag_tool_redo), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    val controls: @Composable () -> Unit = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            //the tools
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                CapeTool.entries.forEach { entry ->
                                    FilterChip(
                                        selected = tool == entry,
                                        onClick = { tool = entry },
                                        label = { Text(text = stringResource(entry.label), style = MaterialTheme.typography.labelMedium) }
                                    )
                                }
                                FilterChip(
                                    selected = mirror,
                                    onClick = { mirror = !mirror },
                                    label = { Text(text = stringResource(R.string.plag_tool_mirror), style = MaterialTheme.typography.labelMedium) }
                                )
                                FilterChip(
                                    selected = showGrid,
                                    onClick = { showGrid = !showGrid },
                                    label = { Text(text = stringResource(R.string.plag_tool_grid), style = MaterialTheme.typography.labelMedium) }
                                )
                            }

                            //the square of colors
                            Text(
                                text = stringResource(R.string.plag_capecolor_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                SaturationValueSquare(
                                    modifier = Modifier.size(150.dp),
                                    hue = hue,
                                    saturation = sat,
                                    brightness = value,
                                    onChange = { s, v ->
                                        sat = s
                                        value = v
                                        if (tool == CapeTool.ERASER || tool == CapeTool.PICKER) tool = CapeTool.PENCIL
                                    }
                                )
                                HueBar(
                                    modifier = Modifier.width(26.dp).height(150.dp),
                                    hue = hue,
                                    onChange = { hue = it }
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(selected))
                                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                    )
                                    val code = "#%06X".format(selected and 0xFFFFFF)
                                    OutlinedTextField(
                                        modifier = Modifier.fillMaxWidth(),
                                        value = if (hexText.isEmpty()) code else hexText,
                                        onValueChange = { raw ->
                                            val clean = raw.filter { it.isLetterOrDigit() || it == '#' }.take(7)
                                            hexText = clean
                                            val digits = clean.removePrefix("#")
                                            if (digits.length == 6) {
                                                digits.toIntOrNull(16)?.let { setColor(it or 0xFF000000.toInt()) }
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodySmall,
                                        label = { Text(text = stringResource(R.string.plag_capecolor_code), style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            if (recent.isNotEmpty()) {
                                Text(text = stringResource(R.string.plag_capecolor_recent), style = MaterialTheme.typography.labelMedium)
                                ColorRow(colors = recent.toList(), selected = selected) {
                                    setColor(it)
                                    hexText = ""
                                    if (tool == CapeTool.ERASER) tool = CapeTool.PENCIL
                                }
                            }
                            Text(text = stringResource(R.string.plag_capecolor_base), style = MaterialTheme.typography.labelMedium)
                            ColorRow(colors = BasePalette, selected = selected) {
                                setColor(it)
                                hexText = ""
                                if (tool == CapeTool.ERASER) tool = CapeTool.PENCIL
                            }

                            OutlinedTextField(
                                modifier = Modifier.fillMaxWidth(),
                                value = name,
                                onValueChange = { name = it.take(24) },
                                singleLine = true,
                                label = { Text(text = stringResource(R.string.plag_cape_name_hint)) }
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilledTonalButton(enabled = !saving, onClick = { saveCape(false) }) {
                                    Text(text = stringResource(R.string.plag_cape_save))
                                }
                                FilledTonalButton(enabled = !saving && local && account != null, onClick = { saveCape(true) }) {
                                    Text(text = stringResource(R.string.plag_cape_save_use))
                                }
                                OutlinedButton(onClick = { state.clear() }) {
                                    Text(text = stringResource(R.string.plag_cape_clear))
                                }
                            }
                        }
                    }

                    if (wide) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.TopCenter) { board() }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                            ) { controls() }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            board()
                            controls()
                        }
                    }
                }
            }
        }
    }
}

private val BasePalette = listOf(
    0xFFFFFFFF, 0xFFBDBDBD, 0xFF757575, 0xFF212121, 0xFF000000, 0xFFE53935, 0xFFFF7043, 0xFFFB8C00,
    0xFFFDD835, 0xFFC0CA33, 0xFF43A047, 0xFF00897B, 0xFF00ACC1, 0xFF1E88E5, 0xFF3949AB, 0xFF8E24AA,
    0xFFEC407A, 0xFF6D4C41
).map { it.toInt() }

@Composable
private fun ColorRow(colors: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        colors.forEach { color ->
            val on = (selected and 0xFFFFFF) == (color and 0xFFFFFF)
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(color))
                    .border(
                        if (on) 3.dp else 1.dp,
                        if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { onPick(color) }
            )
        }
    }
}

/** The square of colors: to the right the color is more intense, to the top it is lighter (saturation and brightness) */
@Composable
private fun SaturationValueSquare(
    modifier: Modifier,
    hue: Float,
    saturation: Float,
    brightness: Float,
    onChange: (Float, Float) -> Unit
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    fun update(position: Offset) {
                        onChange(
                            (position.x / size.width).coerceIn(0f, 1f),
                            1f - (position.y / size.height).coerceIn(0f, 1f)
                        )
                    }
                    update(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUp() || !change.pressed) {
                            change.consume()
                            break
                        }
                        if (change.positionChanged()) {
                            change.consume()
                            update(change.position)
                        }
                    }
                }
            }
    ) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val center = Offset(saturation * size.width, (1f - brightness) * size.height)
        drawCircle(Color.Black, radius = 10.dp.toPx(), center = center, style = Stroke(1.5.dp.toPx()))
        drawCircle(Color.White, radius = 8.dp.toPx(), center = center, style = Stroke(2.5.dp.toPx()))
    }
}

/** The bar of hues (the rainbow), vertical */
@Composable
private fun HueBar(modifier: Modifier, hue: Float, onChange: (Float) -> Unit) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    fun update(position: Offset) {
                        onChange((position.y / size.height).coerceIn(0f, 1f) * 359.9f)
                    }
                    update(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUp() || !change.pressed) {
                            change.consume()
                            break
                        }
                        if (change.positionChanged()) {
                            change.consume()
                            update(change.position)
                        }
                    }
                }
            }
    ) {
        drawRect(Brush.verticalGradient((0..6).map { Color.hsv(it * 60f % 360f, 1f, 1f) }))
        val y = (hue / 360f).coerceIn(0f, 1f) * size.height
        drawRect(Color.White, Offset(0f, y - 3.dp.toPx()), Size(size.width, 6.dp.toPx()), style = Stroke(2.dp.toPx()))
    }
}
