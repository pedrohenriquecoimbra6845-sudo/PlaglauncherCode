/*
 * Plag Launcher - an unofficial modified version of Zalith Launcher 2.
 * Licensed under the GNU General Public License v3.0 (see LICENSE and the notices of this project).
 * Created by Claude (Anthropic) and pedznb.
 */

package com.movtery.zalithlauncher.ui.components

import com.movtery.zalithlauncher.ui.components.pixel.PixelAwareDialog
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.ui.theme.plagDialogPanel

/**
 * Plag Launcher r0.2.6: the sign-in of the Microsoft account in a window that floats over the launcher (it is not a page that
 * takes the whole screen, and the browser of the phone is not opened).
 *
 * Microsoft gives the launcher a short code that has to be typed in its page. Here the code is already in the link and, if the
 * page still asks for it, it is filled in and sent by the launcher. The player only signs in with his own account and confirms;
 * the launcher is already waiting for the answer of Microsoft, so when the confirmation is done the window closes by itself and
 * the account is added. The sign-in itself (e-mail, password, the confirmation of Microsoft) cannot be skipped: it is Microsoft who
 * authorizes the account, never the launcher.
 */
object TokitoMicrosoftLogin {
    /** The address that is open in the window (null = the window is closed) */
    var url by mutableStateOf<String?>(null)
        private set

    /** The code that Microsoft asked for */
    var code by mutableStateOf("")
        private set

    fun isOpen(): Boolean = url != null

    fun open(verificationUrl: String, userCode: String) {
        code = userCode
        url = withCode(verificationUrl, userCode)
    }

    fun close() {
        url = null
    }

    /** The page of the code with the code already in the address (`?otc=`) */
    fun withCode(verificationUrl: String, userCode: String): String {
        if (verificationUrl.contains("otc=")) return verificationUrl
        val safeCode = userCode.filter { it.isLetterOrDigit() }
        val glue = if (verificationUrl.contains('?')) "&" else "?"
        return "$verificationUrl${glue}otc=$safeCode"
    }

    /** Script that fills the code into the page and confirms it, only when the page still asks for a code */
    fun fillScript(userCode: String): String {
        val safeCode = userCode.filter { it.isLetterOrDigit() }
        return """
            (function(){
              try {
                var input = document.querySelector('input[name="otc"],input#otc,input[name="code"]');
                if (!input || input.value) return;
                var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
                setter.call(input, "$safeCode");
                input.dispatchEvent(new Event('input', {bubbles: true}));
                input.dispatchEvent(new Event('change', {bubbles: true}));
                var button = document.querySelector('#idSIButton9,input[type="submit"],button[type="submit"]');
                if (button) setTimeout(function(){ button.click(); }, 350);
              } catch (e) {}
            })();
        """.trimIndent()
    }

    /** Only the pages of Microsoft get the script (never another site that the page may link to) */
    fun isMicrosoftPage(address: String?): Boolean {
        val host = runCatching { android.net.Uri.parse(address ?: return false).host }.getOrNull()?.lowercase() ?: return false
        return host.endsWith("microsoft.com") || host.endsWith("microsoftonline.com") || host.endsWith("live.com")
    }
}

/** The floating window of the sign-in. Put it once at the root of the app. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MicrosoftLoginOverlay() {
    val address = TokitoMicrosoftLogin.url ?: return
    val code = TokitoMicrosoftLogin.code
    var loading by remember { mutableStateOf(true) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    PixelAwareDialog(
        onDismissRequest = { TokitoMicrosoftLogin.close() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        //back goes to the previous page of the sign-in; when there is none, the window closes
        androidx.activity.compose.BackHandler(enabled = webView?.canGoBack() == true) { webView?.goBack() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .plagDialogPanel()
                    .padding(2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.plag_ms_login_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.plag_ms_login_hint, code),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    //the page can also be opened in the browser of the phone while this window stays (the sign-in waits here)
                    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                    androidx.compose.material3.TextButton(onClick = { runCatching { uriHandler.openUri(address) } }) {
                        Text("Abrir no navegador", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { TokitoMicrosoftLogin.close() }) {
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
                            settings.javaScriptCanOpenWindowsAutomatically = false
                            settings.setSupportMultipleWindows(false)
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            //Microsoft sign-in passes cookies between login.live.com and microsoftonline.com
                            runCatching {
                                android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                                android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            }
                            webViewClient = object : WebViewClient() {
                                //only web pages open inside; any other scheme (an app link) is ignored instead of showing an error page
                                override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest): Boolean {
                                    val scheme = request.url.scheme?.lowercase()
                                    return scheme != "http" && scheme != "https"
                                }

                                override fun onPageStarted(view: WebView, pageUrl: String?, favicon: Bitmap?) {
                                    loading = true
                                }

                                override fun onPageFinished(view: WebView, pageUrl: String?) {
                                    loading = false
                                    if (TokitoMicrosoftLogin.isMicrosoftPage(pageUrl)) {
                                        view.evaluateJavascript(TokitoMicrosoftLogin.fillScript(code), null)
                                    }
                                }
                            }
                            loadUrl(address)
                            webView = this
                        }
                    },
                    onRelease = {
                        webView = null
                        it.destroy()
                    }
                )
            }
        }
    }
}
