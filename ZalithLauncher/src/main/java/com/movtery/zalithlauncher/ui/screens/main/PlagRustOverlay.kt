/*
 * Plag Launcher - unofficial modified version of Zalith Launcher 2 (GPL-3.0).
 *
 * Rust Edition: Plag's own menu inside the game. A small round button floats over the game (drag it where it suits you); a tap
 * opens the menu, where the options of the game change live through the game's control channel. Everything here runs in the
 * game's process and uses its own windows (a pop-up and a dialog), so the game's surface is left alone.
 */

package com.movtery.zalithlauncher.ui.screens.main

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.PopupWindow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.concurrent.thread
import kotlin.math.abs

/** Lifecycle for the compose view of the menu (the game's activity is not a compose activity) */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)

    init {
        controller.performAttach()
        controller.performRestore(null)
        registry.currentState = Lifecycle.State.CREATED
    }

    fun resume() {
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        registry.currentState = Lifecycle.State.DESTROYED
    }

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry
}

object PlagRustOverlay {
    private const val ORANGE = 0xFFFF7A1A.toInt()

    private var button: PopupWindow? = null
    private var dialog: Dialog? = null

    /** Called by the game's activity when it is created */
    @JvmStatic
    fun attach(activity: Activity) {
        val app = activity.applicationContext
        // The options chosen in Plag go into the game as soon as it answers on its control channel.
        thread(name = "plag-rust-options", isDaemon = true) { applySaved(app) }
        activity.window.decorView.post { showButton(activity) }
    }

    /** Called by the game's activity when it is destroyed */
    @JvmStatic
    fun detach(activity: Activity) {
        runCatching { dialog?.dismiss() }
        runCatching { button?.dismiss() }
        dialog = null
        button = null
        PlagRustControl.close()
    }

    private fun applySaved(context: Context) {
        val deadline = System.currentTimeMillis() + 120_000L
        var answering = false
        while (!answering && System.currentTimeMillis() < deadline) {
            answering = PlagRustControl.request(context, "options-get fov") != null
            if (!answering) Thread.sleep(1500)
        }
        if (!answering) return
        PlagRustOptions.toApply(context).forEach { (key, value) ->
            PlagRustControl.request(context, "options-set $key $value")
        }
    }

    private fun showButton(activity: Activity) {
        if (activity.isFinishing || button != null) return
        try {
            val density = activity.resources.displayMetrics.density
            val size = (44 * density).toInt()
            val pad = (6 * density).toInt()
            val prefs = activity.getSharedPreferences("plag_rust_overlay", Context.MODE_PRIVATE)
            var x = prefs.getInt("x", (16 * density).toInt())
            var y = prefs.getInt("y", (8 * density).toInt())
            val icon = ImageView(activity).apply {
                setImageDrawable(activity.packageManager.getApplicationIcon(activity.packageName))
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(pad, pad, pad, pad)
                alpha = 0.85f
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(AndroidColor.argb(170, 16, 16, 24))
                    setStroke((2 * density).toInt(), ORANGE)
                }
            }
            val popup = PopupWindow(icon, size, size, false)
            popup.isTouchable = true
            popup.isOutsideTouchable = false
            val slop = (8 * density).toInt()
            icon.setOnTouchListener(object : View.OnTouchListener {
                var downX = 0f
                var downY = 0f
                var startX = 0
                var startY = 0
                var moved = false
                override fun onTouch(view: View, event: MotionEvent): Boolean {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = event.rawX
                            downY = event.rawY
                            startX = x
                            startY = y
                            moved = false
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = (event.rawX - downX).toInt()
                            val dy = (event.rawY - downY).toInt()
                            if (abs(dx) > slop || abs(dy) > slop) moved = true
                            if (moved) {
                                x = startX + dx
                                y = startY + dy
                                popup.update(x, y, -1, -1)
                            }
                        }
                        MotionEvent.ACTION_UP -> {
                            if (moved) {
                                prefs.edit().putInt("x", x).putInt("y", y).apply()
                            } else {
                                view.post { openMenu(activity) }
                            }
                        }
                    }
                    return true
                }
            })
            popup.showAtLocation(activity.window.decorView, Gravity.TOP or Gravity.START, x, y)
            button = popup
        } catch (e: Exception) {
            button = null
        }
    }

    private fun openMenu(activity: Activity) {
        if (activity.isFinishing || dialog?.isShowing == true) return
        try {
            val owner = OverlayOwner()
            val shown = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar)
            val content = ComposeView(activity).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    PlagRustQuickMenu(
                        context = activity,
                        onClose = { shown.dismiss() },
                        onQuit = {
                            shown.dismiss()
                            activity.finish()
                        }
                    )
                }
            }
            shown.setContentView(
                content,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
            val decor = shown.window?.decorView
            if (decor != null) {
                decor.setViewTreeLifecycleOwner(owner)
                decor.setViewTreeSavedStateRegistryOwner(owner)
            }
            shown.setOnDismissListener { owner.destroy() }
            dialog = shown
            shown.show()
            owner.resume()
        } catch (e: Exception) {
            dialog = null
        }
    }
}

private val PlagOverlayColors = darkColorScheme(
    primary = Color(0xFFFF7A1A),
    onPrimary = Color(0xFF1A0B00),
    surface = Color(0xFF14141C),
    onSurface = Color(0xFFEDEDF5),
    onSurfaceVariant = Color(0xFFB7B7C8),
    outlineVariant = Color(0xFF3B3B4D),
    surfaceContainerLow = Color(0xFF1B1B26),
    error = Color(0xFFFF6B6B)
)

/** Plag's menu inside the game: options by category, changed live */
@Composable
private fun PlagRustQuickMenu(context: Context, onClose: () -> Unit, onQuit: () -> Unit) {
    val app = context.applicationContext
    val groups = remember {
        listOf(
            "Vídeo" to RustOptionSpecs.video,
            "Desempenho" to RustOptionSpecs.performance,
            "Som" to RustOptionSpecs.sound,
            "Controles" to RustOptionSpecs.controls
        )
    }
    var group by remember { mutableIntStateOf(0) }
    val values = remember { mutableStateMapOf<String, String>() }
    var status by remember { mutableStateOf("Conectando ao jogo...") }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            var answered = false
            RustOptionSpecs.all.forEach { spec ->
                val reply = PlagRustControl.request(app, "options-get ${spec.key}")
                val value = reply?.optJSONObject("options")?.optJSONObject(spec.key)?.opt("value")
                if (value != null && value != JSONObject.NULL) {
                    values[spec.key] = value.toString()
                    answered = true
                }
            }
            status = if (answered) "" else "O jogo ainda não abriu o canal de opções. Espere o mundo carregar e abra o menu de novo."
        }
    }

    MaterialTheme(colorScheme = PlagOverlayColors) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color(0x99000000)),
            contentAlignment = Alignment.Center
        ) {
            val shape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .fillMaxHeight(0.92f)
                    .clip(shape)
                    .background(Color(0xF014141C))
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.width(150.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("PLAG", fontSize = 20.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                    Text("Minecraft Rust Edition", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    groups.forEachIndexed { index, (label, _) ->
                        RustChip(label, group == index) { group = index }
                    }
                    Box(modifier = Modifier.weight(1f))
                    Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Fechar", fontSize = 12.sp) }
                    OutlinedButton(onClick = onQuit, modifier = Modifier.fillMaxWidth()) { Text("Sair do jogo", fontSize = 12.sp) }
                }
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(groups[group].first, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    if (status.isNotEmpty()) {
                        Text(status, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                    }
                    RustOptionControls(groups[group].second, values) { spec, value ->
                        values[spec.key] = value
                        PlagRustOptions.save(app, spec.key, value)
                        Thread {
                            val reply = PlagRustControl.request(app, "options-set ${spec.key} $value")
                            status = when {
                                reply == null -> "O jogo não respondeu. A escolha fica salva para a próxima vez."
                                reply.has("error") -> reply.optString("error")
                                else -> ""
                            }
                        }.start()
                    }
                    Text(
                        "A resolução e o renderizador mudam no Plag, em Ajustes, e valem na próxima vez que abrir o jogo.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
