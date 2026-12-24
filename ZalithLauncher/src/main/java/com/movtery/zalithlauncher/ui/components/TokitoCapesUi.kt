/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.components

import android.annotation.SuppressLint
import android.graphics.BitmapFactory
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.account.Account
import com.movtery.zalithlauncher.path.PathManager
import com.movtery.zalithlauncher.tokito.TokitoCapes
import com.movtery.zalithlauncher.tokito.TokitoSkins
import com.movtery.zalithlauncher.ui.theme.plagDialogPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Plag Launcher r0.2.5: a floating window with a web site of skins INSIDE the launcher (it does not open the browser of the
 * phone). A link to a PNG (the "Download" of the sites) is caught here and the skin goes straight into the library.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SkinSiteWindow(title: String, url: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }

    fun saveSkinFrom(link: String) {
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                val file = downloadPng(link) ?: return@withContext null
                TokitoSkins.addDownloaded(file, link.substringBefore('?').substringAfterLast('/').substringBeforeLast('.'))
            }
            Toast.makeText(
                context,
                if (saved != null) R.string.plag_site_skin_saved else R.string.plag_site_skin_failed,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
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
                    .padding(2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canGoBack) {
                        IconButton(onClick = { webView?.goBack() }) {
                            Icon(painter = painterResource(R.drawable.ic_arrow_back), contentDescription = null)
                        }
                    }
                    Text(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(painter = painterResource(R.drawable.ic_close), contentDescription = null)
                    }
                }
                if (loading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                AndroidView(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    val target = request.url.toString()
                                    if (target.substringBefore('?').endsWith(".png", ignoreCase = true) ||
                                        target.contains("textures.minecraft.net/texture/")
                                    ) {
                                        saveSkinFrom(target)
                                        return true
                                    }
                                    return false
                                }

                                override fun onPageStarted(view: WebView, pageUrl: String?, favicon: android.graphics.Bitmap?) {
                                    loading = true
                                }

                                override fun onPageFinished(view: WebView, pageUrl: String?) {
                                    loading = false
                                    canGoBack = view.canGoBack()
                                }
                            }
                            setDownloadListener { link, _, _, _, _ -> saveSkinFrom(link) }
                            loadUrl(url)
                            webView = this
                        }
                    },
                    onRelease = { it.destroy() }
                )
            }
        }
    }
}

/** Downloads a PNG (at most 2 MB) into the cache; null when it fails */
private fun downloadPng(link: String): File? = try {
    val connection = URL(link).openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 15_000
    val target = File(PathManager.DIR_CACHE, "site_skin.png")
    target.parentFile?.mkdirs()
    connection.inputStream.use { input ->
        target.outputStream().use { output ->
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > 2L * 1024 * 1024) {
                    target.delete()
                    return@use
                }
                output.write(buffer, 0, read)
            }
        }
    }
    if (target.isFile && target.length() > 0) target else null
} catch (e: Exception) {
    null
}

/** The face of a cape (the 10x16 part that is seen on the back), drawn big with sharp pixels */
@Composable
fun CapeFace(file: File, modifier: Modifier = Modifier) {
    val image by produceState<ImageBitmap?>(null, file, file.lastModified()) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }
    }
    Canvas(modifier = modifier) {
        val img = image ?: return@Canvas
        val scale = (img.width / 64).coerceAtLeast(1)
        drawImage(
            image = img,
            srcOffset = IntOffset(TokitoCapes.FACE_X * scale, TokitoCapes.FACE_Y * scale),
            srcSize = IntSize(TokitoCapes.FACE_W * scale, TokitoCapes.FACE_H * scale),
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            filterQuality = FilterQuality.None
        )
    }
}

/**
 * The Capes category of the Skins window: import a PNG, make a cape from a photo, paint one in the launcher, and put it on the
 * account (only Offline and TokiAuth accounts take local capes).
 */
@Composable
fun CapesSection(account: Account?, local: Boolean, onMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var capes by remember { mutableStateOf(TokitoCapes.list()) }
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<File?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            busy = true
            scope.launch {
                val file = TokitoCapes.importPicked(context, uri)
                capes = TokitoCapes.list()
                onMessage(context.getString(if (file != null) R.string.plag_cape_saved else R.string.plag_cape_import_failed))
                busy = false
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !busy) {
            busy = true
            scope.launch {
                val file = TokitoCapes.fromPhoto(context, uri, "photo")
                capes = TokitoCapes.list()
                onMessage(context.getString(if (file != null) R.string.plag_cape_saved else R.string.plag_cape_photo_failed))
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.plag_capes_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(enabled = !busy, onClick = { importPicker.launch(arrayOf("image/png")) }) {
                Text(text = stringResource(R.string.plag_cape_import))
            }
            FilledTonalButton(enabled = !busy, onClick = { photoPicker.launch(arrayOf("image/*")) }) {
                Text(text = stringResource(R.string.plag_cape_photo))
            }
            FilledTonalButton(enabled = !busy, onClick = { editing = null; showEditor = true }) {
                Text(text = stringResource(R.string.plag_cape_paint))
            }
            OutlinedButton(
                enabled = local && !busy,
                onClick = {
                    val target = account ?: return@OutlinedButton
                    busy = true
                    scope.launch {
                        val done = TokitoCapes.remove(target)
                        onMessage(context.getString(if (done) R.string.plag_cape_removed else R.string.plag_cape_failed))
                        busy = false
                    }
                }
            ) {
                Text(text = stringResource(R.string.plag_cape_remove))
            }
        }
        if (busy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        if (capes.isEmpty()) {
            Text(
                text = stringResource(R.string.plag_cape_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                capes.forEach { file ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CapeFace(file = file, modifier = Modifier.size(width = 50.dp, height = 80.dp))
                        Text(
                            modifier = Modifier.size(width = 70.dp, height = 16.dp),
                            text = TokitoCapes.nameOf(file),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilledTonalButton(
                                enabled = local && !busy,
                                onClick = {
                                    val target = account ?: return@FilledTonalButton
                                    busy = true
                                    scope.launch {
                                        val done = TokitoCapes.apply(target, file)
                                        onMessage(context.getString(if (done) R.string.plag_cape_applied else R.string.plag_cape_failed))
                                        busy = false
                                    }
                                }
                            ) {
                                Text(text = stringResource(R.string.plag_cape_use), style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(
                                modifier = Modifier.size(36.dp),
                                onClick = { editing = file; showEditor = true }
                            ) {
                                Icon(
                                    modifier = Modifier.size(18.dp),
                                    painter = painterResource(R.drawable.ic_edit_outlined),
                                    contentDescription = stringResource(R.string.plag_cape_paint)
                                )
                            }
                            IconButton(
                                modifier = Modifier.size(36.dp),
                                onClick = {
                                    TokitoCapes.delete(file)
                                    capes = TokitoCapes.list()
                                }
                            ) {
                                Icon(
                                    modifier = Modifier.size(18.dp),
                                    painter = painterResource(R.drawable.ic_delete_outlined),
                                    contentDescription = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        CapeEditorDialog(
            initial = editing,
            onSaved = {
                capes = TokitoCapes.list()
                onMessage(context.getString(R.string.plag_cape_saved))
                showEditor = false
            },
            onDismiss = { showEditor = false }
        )
    }
}

private val CapePalette = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047,
    0xFF1E88E5, 0xFF8E24AA, 0xFFEC407A, 0xFF6D4C41, 0xFF9E9E9E, 0x00000000
).map { it.toInt() }

/** A small painter for the face of a cape: 10x16 pixels, a palette, tap or drag to paint (the last color is the eraser) */
@Composable
private fun CapeEditorDialog(initial: File?, onSaved: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pixels = remember {
        mutableStateListOf<Int>().apply {
            val start = initial?.let { TokitoCapes.readFace(it) }
            if (start != null) addAll(start.toList()) else repeat(TokitoCapes.FACE_W * TokitoCapes.FACE_H) { add(0xFF2B2B2B.toInt()) }
        }
    }
    var selected by remember { mutableIntStateOf(CapePalette[2]) }
    var name by remember { mutableStateOf(initial?.let { TokitoCapes.nameOf(it) } ?: "") }
    var saving by remember { mutableStateOf(false) }
    val cell = 16.dp
    val cellPx = with(LocalDensity.current) { cell.toPx() }

    fun paint(position: Offset) {
        val x = (position.x / cellPx).toInt()
        val y = (position.y / cellPx).toInt()
        if (x in 0 until TokitoCapes.FACE_W && y in 0 until TokitoCapes.FACE_H) {
            pixels[y * TokitoCapes.FACE_W + x] = selected
        }
    }

    SimpleAlertDialog(
        title = stringResource(R.string.plag_cape_editor_title),
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .size(width = cell * TokitoCapes.FACE_W, height = cell * TokitoCapes.FACE_H)
                        .pointerInput(Unit) { detectTapGestures { paint(it) } }
                        .pointerInput(Unit) {
                            detectDragGestures(onDragStart = { paint(it) }, onDrag = { change, _ -> paint(change.position) })
                        }
                ) {
                    for (i in pixels.indices) {
                        val x = (i % TokitoCapes.FACE_W) * cellPx
                        val y = (i / TokitoCapes.FACE_W) * cellPx
                        val color = pixels[i]
                        //a transparent pixel is shown as a checker
                        val checker = if (((i % TokitoCapes.FACE_W) + (i / TokitoCapes.FACE_W)) % 2 == 0) Color(0xFF5A5A5A) else Color(0xFF3C3C3C)
                        drawRect(checker, Offset(x, y), Size(cellPx, cellPx))
                        if (android.graphics.Color.alpha(color) > 0) {
                            drawRect(Color(color), Offset(x, y), Size(cellPx, cellPx))
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CapePalette.forEach { color ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (android.graphics.Color.alpha(color) > 0) Color(color) else Color(0xFF5A5A5A))
                                .border(
                                    if (selected == color) 3.dp else 1.dp,
                                    if (selected == color) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(6.dp)
                                )
                                .pointerInput(color) { detectTapGestures { selected = color } }
                        )
                    }
                }
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = name,
                    onValueChange = { name = it.take(24) },
                    singleLine = true,
                    label = { Text(text = stringResource(R.string.plag_cape_name_hint)) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        enabled = !saving,
                        onClick = {
                            saving = true
                            scope.launch {
                                TokitoCapes.save(pixels.toIntArray(), name.ifBlank { "cape" })
                                saving = false
                                onSaved()
                            }
                        }
                    ) {
                        Text(text = stringResource(R.string.plag_cape_save))
                    }
                    OutlinedButton(onClick = { for (i in pixels.indices) pixels[i] = 0 }) {
                        Text(text = stringResource(R.string.plag_cape_clear))
                    }
                }
            }
        },
        onDismiss = onDismiss
    )
}
