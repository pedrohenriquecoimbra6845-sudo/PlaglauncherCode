/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.screens.content.home

import com.movtery.zalithlauncher.ui.components.PlagOverlayOpenSound
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.game.version.installed.VersionsManager
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.tokito.TokitoSystemInfo
import com.movtery.zalithlauncher.ui.screens.content.elements.VersionIconImage
import com.movtery.zalithlauncher.ui.screens.content.home.version.VersionCardManager
import com.movtery.zalithlauncher.ui.screens.content.home.version.VersionCardStatus
import com.movtery.zalithlauncher.ui.theme.PlagFonts
import com.movtery.zalithlauncher.ui.theme.launcherButtonPanel
import com.movtery.zalithlauncher.ui.theme.launcherButtonShape
import com.movtery.zalithlauncher.ui.theme.plagOptionFill
import com.movtery.zalithlauncher.ui.theme.plagOutline
import com.movtery.zalithlauncher.ui.theme.tokitoPanel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Plag Launcher r0.2.4: asks the launcher settings to open the "Layouts" tab as soon as they are shown
 * (the "Layout" button of the home screen sets it, the settings screen takes it).
 */
object PlagNavRequest {
    var openLayouts by mutableStateOf(false)
}

private val PanelHeight = 188.dp

/** The smallest height of the panel; the board makes it taller when there is room left beside it (r0.2.5) */
val HomeShowcaseMinHeight = PanelHeight
private val PanelShape = CutCornerShape(topStart = 26.dp, bottomEnd = 26.dp)

private const val SOCIAL_TIKTOK_PLAG = "https://tiktok.com/@plaglauncher"
private const val SOCIAL_TIKTOK_PEDZ = "https://tiktok.com/@pedznb"
private const val SOCIAL_YOUTUBE = "https://www.youtube.com/@PedzMC"

/**
 * The "screen" of the home: a panel with geometric borders that works like a personalized wallpaper (the picture of the first
 * entry until the player picks another one), with the facts of the current version (name, Minecraft, loader and mods) in the
 * middle and the squares of the versions of the player below. Beside it: the buttons "Layout" and "Redes Sociais".
 *
 * The letters are always Lilita One, whatever font the player chose for the launcher.
 */
@Composable
fun HomeShowcase(
    onLaunchGame: (Version) -> Unit,
    onOpenLayouts: () -> Unit,
    modifier: Modifier = Modifier,
    /** r0.2.5: the height of the panel; the board gives it the room that was left empty beside it */
    panelHeight: Dp = PanelHeight
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val customName = AllSettings.homeShowcaseImage.state
    val customFile = remember(customName) {
        customName.takeIf { it.isNotBlank() }
            ?.let { File(context.filesDir, it) }
            ?.takeIf { it.isFile }
    }
    var showSocial by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val name = importShowcaseImage(context, uri)
                if (name != null) {
                    val old = AllSettings.homeShowcaseImage.getValue()
                    AllSettings.homeShowcaseImage.save(name)
                    if (old.isNotBlank()) File(context.filesDir, old).delete()
                }
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(panelHeight),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .width(78.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShowcaseSideButton(
                iconRes = R.drawable.ic_setting_launcher,
                label = stringResource(R.string.showcase_layout),
                onClick = onOpenLayouts,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            ShowcaseSideButton(
                iconRes = R.drawable.ic_link,
                label = stringResource(R.string.showcase_social),
                onClick = { showSocial = true },
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(PanelShape)
                .border(1.5.dp, scheme.primary.copy(alpha = 0.55f), PanelShape)
                .plagOutline(PanelShape)
                .drawWithContent {
                    drawContent()
                    //geometric ticks on the two square corners
                    val tick = 14.dp.toPx()
                    val gap = 5.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val color = scheme.primary.copy(alpha = 0.9f)
                    for (i in 0 until 3) {
                        val o = 10.dp.toPx() + i * gap
                        //top right corner
                        drawLine(color, Offset(size.width - o - tick, 10.dp.toPx()), Offset(size.width - o, 10.dp.toPx() + tick), stroke)
                        //bottom left corner
                        drawLine(color, Offset(o, size.height - 10.dp.toPx()), Offset(o + tick, size.height - 10.dp.toPx() - tick), stroke)
                    }
                }
        ) {
            val narrow = maxWidth < 300.dp
            //the background: the picture of the first entry, or the one that the player picked
            if (customFile != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(customFile).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                //r0.2.4 OverFix: Coil decodes it outside of the main thread and keeps it in memory; painterResource decoded this
                //1280x720 picture again, on the main thread, every time the home page was opened (a hitch when changing page)
                AsyncImage(
                    model = ImageRequest.Builder(context).data(R.drawable.plag_first_entry).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            //dark veils on top and bottom so the letters can always be read
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.55f),
                            0.35f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.68f)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                if (panelHeight >= 230.dp) HonorLine()
                //the current version: its name, Minecraft, the loader and the mods (the skin lives on the welcome screen now)
                ShowcaseGameInfo(
                    narrow = narrow,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                ShowcaseVersions(onLaunchGame = onLaunchGame, rowHeight = (54.dp + (panelHeight - PanelHeight) * 0.35f).coerceIn(54.dp, 88.dp))
            }

            //change or restore the background
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 34.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (customFile != null) {
                    MiniRoundButton(
                        iconRes = R.drawable.ic_refresh,
                        description = stringResource(R.string.showcase_reset_bg),
                        onClick = {
                            val old = AllSettings.homeShowcaseImage.getValue()
                            AllSettings.homeShowcaseImage.save("")
                            if (old.isNotBlank()) File(context.filesDir, old).delete()
                        }
                    )
                }
                MiniRoundButton(
                    iconRes = R.drawable.ic_photo_library_outlined,
                    description = stringResource(R.string.showcase_change_bg),
                    onClick = { picker.launch(arrayOf("image/*")) }
                )
            }
        }
    }

    if (showSocial) {
        SocialDialog(onDismiss = { showSocial = false })
    }
}

/** The name of the current version, its Minecraft and loader (Fabric, Forge or none) and how many mods it has */
@Composable
private fun ShowcaseGameInfo(narrow: Boolean, modifier: Modifier = Modifier) {
    val version by VersionsManager.currentVersion.collectAsStateWithLifecycle()
    val facts by produceState<TokitoSystemInfo.GameFacts?>(initialValue = null, version) {
        value = version?.let { current ->
            withContext(Dispatchers.IO) { runCatching { TokitoSystemInfo.game(current) }.getOrNull() }
        }
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = version?.getVersionName() ?: stringResource(R.string.showcase_no_versions),
            style = showcaseText(if (narrow) 17.sp else 24.sp),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val minecraft = facts?.minecraft.orEmpty()
        if (minecraft.isNotBlank()) {
            Text(
                text = if (minecraft.contains("·")) "Minecraft $minecraft" else "Minecraft $minecraft · Vanilla",
                style = showcaseText(14.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(text = "${facts?.mods ?: 0} mods", style = showcaseText(14.sp), maxLines = 1)
        }
    }
}

/** Lilita One with a soft shadow, always (it does not follow the font that the player picked). */
@Composable
private fun showcaseText(size: androidx.compose.ui.unit.TextUnit): TextStyle = TextStyle(
    fontFamily = PlagFonts.lilitaFamily,
    fontSize = size,
    color = Color.White,
    shadow = Shadow(color = Color.Black.copy(alpha = 0.75f), offset = Offset(0f, 3f), blurRadius = 8f)
)

/** The squares of the versions: the cards that the player pinned, or else the installed versions. */
@Composable
private fun ShowcaseVersions(onLaunchGame: (Version) -> Unit, rowHeight: Dp) {
    val cards by VersionCardManager.cards.collectAsStateWithLifecycle()
    val installed by VersionsManager.versions.collectAsStateWithLifecycle()
    val shown = remember(cards, installed) {
        val pinned = cards.mapNotNull { (it.status as? VersionCardStatus.Available)?.version }
        if (pinned.isNotEmpty()) pinned else installed.filter { it.isValid() }.take(12)
    }
    if (shown.isEmpty()) {
        Text(
            text = stringResource(R.string.showcase_no_versions),
            style = showcaseText(14.sp),
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    } else {
        LazyRow(
            modifier = Modifier.fillMaxWidth().height(rowHeight),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(shown, key = { it.getVersionName() + it.getVersionPath().absolutePath }) { version ->
                val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)
                Column(
                    modifier = Modifier
                        .size(width = rowHeight * 0.97f, height = rowHeight - 4.dp)
                        .clip(shape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .border(1.dp, Color.White.copy(alpha = 0.55f), shape)
                        .clickable { onLaunchGame(version) }
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    VersionIconImage(version = version, modifier = Modifier.size(rowHeight * 0.43f))
                    Text(
                        text = version.getVersionName(),
                        style = showcaseText(11.sp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        lineHeight = 12.sp
                    )
                }
            }
        }
    }
}

/** The line of honor below the squares: it changes by itself every few seconds. */
@Composable
private fun HonorLine() {
    val lines = listOf(
        stringResource(R.string.showcase_honor_1),
        stringResource(R.string.showcase_honor_2),
        stringResource(R.string.showcase_honor_3),
        stringResource(R.string.showcase_honor_4),
        stringResource(R.string.showcase_honor_5)
    )
    val owner = LocalLifecycleOwner.current
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(owner, lines.size) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(5_000L)
                index = (index + 1) % lines.size
            }
        }
    }
    Crossfade(targetState = index, label = "HonorLine") { current ->
        Text(
            modifier = Modifier.padding(horizontal = 6.dp),
            text = lines[current % lines.size],
            style = showcaseText(14.sp),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniRoundButton(iconRes: Int, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.5f))
            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
    }
}

/** A button of the column beside the panel: same fill as the option cards of the Layouts tab. */
@Composable
private fun ShowcaseSideButton(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = launcherButtonShape(CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp))
    Box(
        modifier = modifier
            .launcherButtonPanel(shape = shape, tint = scheme.surfaceContainerLow)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .plagOptionFill(customizable = true)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                modifier = Modifier.size(20.dp),
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = scheme.onSurface
            )
            Text(
                modifier = Modifier.padding(top = 2.dp),
                text = label,
                style = TextStyle(fontFamily = PlagFonts.lilitaFamily, fontSize = 12.sp, lineHeight = 13.sp, color = scheme.onSurface),
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

/** The social networks of the Plag Launcher. The window uses the panel of the chosen layout. */
@Composable
private fun SocialDialog(onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val shape = CutCornerShape(topStart = 22.dp, bottomEnd = 22.dp)
    PlagOverlayOpenSound()
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .tokitoPanel(shape = shape, tint = scheme.surfaceContainerLow)
                .clip(shape)
                .plagOptionFill()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.showcase_social_title),
                style = TextStyle(fontFamily = PlagFonts.lilitaFamily, fontSize = 22.sp, color = scheme.onSurface)
            )
            SocialRow("TikTok", "@plaglauncher", SOCIAL_TIKTOK_PLAG) { uriHandler.openUri(it) }
            SocialRow("TikTok", "@pedznb", SOCIAL_TIKTOK_PEDZ) { uriHandler.openUri(it) }
            SocialRow("YouTube", "@PedzMC", SOCIAL_YOUTUBE) { uriHandler.openUri(it) }
        }
    }
}

@Composable
private fun SocialRow(network: String, handle: String, url: String, open: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, scheme.primary.copy(alpha = 0.5f), shape)
            .clickable { open(url) }
            .plagOptionFill()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            modifier = Modifier.size(22.dp),
            painter = painterResource(R.drawable.ic_link),
            contentDescription = null,
            tint = scheme.onSurface
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = network,
                style = TextStyle(fontFamily = PlagFonts.lilitaFamily, fontSize = 17.sp, color = scheme.onSurface)
            )
            Text(
                text = handle,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant
            )
        }
    }
}

/** Copies the picked picture into the app (smaller than 1800 px) and returns its file name, or null if it failed. */
private suspend fun importShowcaseImage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 1800 || bounds.outHeight / sample > 1800) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return@withContext null
        val name = "home_showcase_${System.currentTimeMillis()}.jpg"
        File(context.filesDir, name).outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        bitmap.recycle()
        name
    }.getOrNull()
}
