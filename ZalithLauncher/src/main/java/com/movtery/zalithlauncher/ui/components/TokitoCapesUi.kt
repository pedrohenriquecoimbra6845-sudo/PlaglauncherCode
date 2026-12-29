/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.components

import com.movtery.zalithlauncher.ui.components.pixel.PixelAwareDialog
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextAlign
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
import com.movtery.zalithlauncher.tokito.OfficialCape
import com.movtery.zalithlauncher.tokito.TokitoCapes
import com.movtery.zalithlauncher.tokito.TokitoMojangCapes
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

/** True when the two files have the same bytes (the skin or the cape of the account is this one). Small files only. */
@Composable
internal fun rememberSameFile(a: File?, b: File?, key: Any?): Boolean {
    val same by produceState(false, a, b, key) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                a != null && b != null && a.isFile && b.isFile && a.length() == b.length() && a.readBytes().contentEquals(b.readBytes())
            }.getOrDefault(false)
        }
    }
    return same
}

/** What happens to the picture of an official cape: it is downloaded the first time */
private sealed interface CapeLoad {
    data object Loading : CapeLoad
    data object Failed : CapeLoad
    data class Ready(val file: File) : CapeLoad
}

/** A card of a cape: a tap anywhere on it puts the cape on the account; the one that is on the account has a colored border */
@Composable
private fun CapeTileFrame(
    name: String,
    isCurrent: Boolean,
    onClick: () -> Unit,
    face: @Composable () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .width(92.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .border(
                if (isCurrent) 3.dp else 1.dp,
                if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        face()
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            text = name,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp),
            text = if (isCurrent) stringResource(R.string.plag_in_use) else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), content = actions)
    }
}

@Composable
private fun OfficialCapeTile(
    cape: OfficialCape,
    account: Account?,
    appliedCount: Int,
    onUse: (File) -> Unit,
    onEdit: (File) -> Unit
) {
    var attempt by remember { mutableIntStateOf(0) }
    val load by produceState<CapeLoad>(
        TokitoMojangCapes.cached(cape)?.let { CapeLoad.Ready(it) } ?: CapeLoad.Loading,
        cape,
        attempt
    ) {
        if (value !is CapeLoad.Ready) {
            value = CapeLoad.Loading
            val file = TokitoMojangCapes.fetch(cape)
            value = if (file != null) CapeLoad.Ready(file) else CapeLoad.Failed
        }
    }
    val ready = (load as? CapeLoad.Ready)?.file
    val isCurrent = rememberSameFile(ready, account?.getCapeFile(), appliedCount)
    CapeTileFrame(
        name = cape.name,
        isCurrent = isCurrent,
        onClick = {
            when (val state = load) {
                is CapeLoad.Ready -> onUse(state.file)
                CapeLoad.Failed -> attempt++
                CapeLoad.Loading -> {}
            }
        },
        face = {
            Box(modifier = Modifier.size(width = 50.dp, height = 80.dp), contentAlignment = Alignment.Center) {
                when (val state = load) {
                    is CapeLoad.Ready -> CapeFace(file = state.file, modifier = Modifier.fillMaxSize())
                    CapeLoad.Loading -> CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    CapeLoad.Failed -> Text(
                        text = stringResource(R.string.plag_cape_unavailable),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        actions = {
            if (ready != null) {
                IconButton(modifier = Modifier.size(32.dp), onClick = { onEdit(ready) }) {
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(R.drawable.ic_edit_outlined),
                        contentDescription = stringResource(R.string.plag_cape_paint)
                    )
                }
            } else {
                Box(modifier = Modifier.size(32.dp))
            }
        }
    )
}

/**
 * The Capes category of the Skins window. Two parts: "Minhas capas" (import a PNG, make a cape from a photo, paint one in the
 * launcher) and "Capas da Mojang" (the official capes of Minecraft). A tap on a cape puts it on the account at once (only Offline
 * and TokiAuth accounts take local capes). The game shows it without any mod (see OfflineYggdrasilServer).
 */
@Composable
fun CapesSection(account: Account?, local: Boolean, onMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var capes by remember { mutableStateOf(TokitoCapes.list()) }
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<File?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    //0 = my capes, 1 = capes of Mojang
    var tab by remember { mutableIntStateOf(0) }
    //goes up every time a cape is put on or taken off the account, to draw the marks "in use" again
    var appliedCount by remember { mutableIntStateOf(0) }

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

    fun use(file: File) {
        val target = account
        if (target == null || !local) {
            onMessage(context.getString(R.string.plag_cape_failed))
            return
        }
        if (busy) return
        busy = true
        scope.launch {
            val done = TokitoCapes.apply(target, file)
            if (done) appliedCount++
            onMessage(context.getString(if (done) R.string.plag_cape_applied else R.string.plag_cape_failed))
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CheckChip(
                selected = tab == 0,
                onClick = { tab = 0 },
                label = { Text(text = stringResource(R.string.plag_capes_tab_mine)) }
            )
            CheckChip(
                selected = tab == 1,
                onClick = { tab = 1 },
                label = { Text(text = stringResource(R.string.plag_capes_tab_mojang)) }
            )
        }
        Text(
            text = stringResource(if (tab == 0) R.string.plag_capes_note else R.string.plag_capes_mojang_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (tab == 0) {
                FilledTonalButton(enabled = !busy, onClick = { importPicker.launch(arrayOf("image/png")) }) {
                    Text(text = stringResource(R.string.plag_cape_import))
                }
                FilledTonalButton(enabled = !busy, onClick = { photoPicker.launch(arrayOf("image/*")) }) {
                    Text(text = stringResource(R.string.plag_cape_photo))
                }
                FilledTonalButton(enabled = !busy, onClick = { editing = null; showEditor = true }) {
                    Text(text = stringResource(R.string.plag_cape_paint))
                }
            }
            OutlinedButton(
                enabled = local && !busy,
                onClick = {
                    val target = account ?: return@OutlinedButton
                    busy = true
                    scope.launch {
                        val done = TokitoCapes.remove(target)
                        if (done) appliedCount++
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

        if (tab == 1) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TokitoMojangCapes.all.forEach { cape ->
                    OfficialCapeTile(
                        cape = cape,
                        account = account,
                        appliedCount = appliedCount,
                        onUse = { use(it) },
                        onEdit = { editing = it; showEditor = true }
                    )
                }
            }
        } else if (capes.isEmpty()) {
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
                    val isCurrent = rememberSameFile(file, account?.getCapeFile(), appliedCount)
                    CapeTileFrame(
                        name = TokitoCapes.nameOf(file),
                        isCurrent = isCurrent,
                        onClick = { use(file) },
                        face = { CapeFace(file = file, modifier = Modifier.size(width = 50.dp, height = 80.dp)) },
                        actions = {
                            IconButton(modifier = Modifier.size(32.dp), onClick = { editing = file; showEditor = true }) {
                                Icon(
                                    modifier = Modifier.size(18.dp),
                                    painter = painterResource(R.drawable.ic_edit_outlined),
                                    contentDescription = stringResource(R.string.plag_cape_paint)
                                )
                            }
                            IconButton(
                                modifier = Modifier.size(32.dp),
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
                    )
                }
            }
        }
    }

    if (showEditor) {
        CapeEditorDialog(
            initial = editing,
            account = account,
            local = local,
            onSaved = { saved, applied ->
                capes = TokitoCapes.list()
                if (applied) appliedCount++
                onMessage(
                    context.getString(
                        when {
                            !saved -> R.string.plag_cape_save_failed
                            applied -> R.string.plag_cape_applied
                            else -> R.string.plag_cape_saved
                        }
                    )
                )
                showEditor = false
                //the painted cape is in "Minhas capas"
                if (saved) tab = 0
            },
            onDismiss = { showEditor = false }
        )
    }
}
