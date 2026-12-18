package com.careear.analyzer.ui.profile

import com.careear.analyzer.ui.theme.Space
import com.careear.analyzer.ui.common.loadWhenLaidOut
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.careear.analyzer.data.JobSite

/**
 * The site's own login page inside the app, used only to track applications. A Chrome login
 * can't be read by the app; every WebView of the app shares one cookie store and local storage,
 * so once the user signs in here the applications reader is signed in too.
 *
 * The user types their own credentials into the site's page; the app never reads or keeps them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TrackingLoginDialog(
    site: JobSite,
    onDone: () -> Unit,
    onCancel: () -> Unit,
    title: String = "اتصال پیگیری ${site.name}",
    note: String = "فقط برای پیگیری وضعیت رزومه‌ها: در صفحهٔ خود ${site.name} یک بار وارد شوید و «وارد شدم» را بزنید. رمز فقط به خود سایت می‌رود و اپ آن را نمی‌خواند. بقیهٔ کارها مثل قبل در کروم می‌ماند.",
    /** The page to open; the site's login page unless another is given (LinkedIn's invite page, say). */
    url: String = site.loginUrl,
    doneLabel: String = "وارد شدم",
    /** Run in each page once it has loaded (e.g. to fill LinkedIn's invite note; never to send). */
    pageScript: String? = null,
) {
    var loading by remember { mutableStateOf(true) }
    var onGoogle by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            CookieManager.getInstance().flush()
            webView?.destroy()
        }
    }

    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        com.careear.analyzer.ui.common.DialogSystemBars()
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title, fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.Filled.Close, "بستن") } },
                    actions = {
                        Button(onClick = { CookieManager.getInstance().flush(); onDone() }, modifier = Modifier.padding(end = Space.sm)) {
                            Text(doneLabel, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (onGoogle) "ورود با گوگل داخل اپ کار نمی‌کند (گوگل اجازه نمی‌دهد). برگردید و با ایمیل یا موبایل و رمز خود ${site.name} وارد شوید."
                        else note,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.sm),
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT) // see loadWhenLaidOut
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                com.careear.analyzer.data.remote.WebPageLoader.userAgentFor(site)?.let { settings.userAgentString = it }
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                        loading = true
                                        onGoogle = url?.let { android.net.Uri.parse(it).host }?.endsWith("google.com") == true
                                    }

                                    override fun onPageFinished(view: WebView, url: String?) {
                                        loading = false
                                        pageScript?.let { view.evaluateJavascript(it, null) }
                                    }
                                }
                                // Load only once laid out, or pages built on vh units get 0 height.
                                loadWhenLaidOut(url)
                                webView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
