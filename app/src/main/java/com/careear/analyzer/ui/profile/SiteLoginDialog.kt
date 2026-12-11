package com.careear.analyzer.ui.profile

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
 * The site's own login page inside the app. Every WebView of the app shares one cookie store,
 * so once the user signs in here, the background reader is signed in too.
 *
 * The user types their own credentials into the site's page; the app never reads or keeps them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SiteLoginDialog(site: JobSite, onDone: () -> Unit, onCancel: () -> Unit) {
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
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("ورود به ${site.name}", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.Filled.Close, "بستن") } },
                    actions = {
                        Button(onClick = { CookieManager.getInstance().flush(); onDone() }, modifier = Modifier.padding(end = 8.dp)) {
                            Text("وارد شدم")
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (onGoogle) "ورود با گوگل داخل اپ کار نمی‌کند (گوگل اجازه نمی‌دهد). برگردید و با ایمیل یا موبایل و رمز خود ${site.name} وارد شوید."
                        else "در صفحهٔ خود ${site.name} وارد حسابتان شوید، بعد «وارد شدم» را بزنید. رمز شما فقط به خود سایت می‌رود و اپ آن را نمی‌خواند.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                        loading = true
                                        onGoogle = url?.let { android.net.Uri.parse(it).host }?.endsWith("google.com") == true
                                    }

                                    override fun onPageFinished(view: WebView, url: String?) {
                                        loading = false
                                    }
                                }
                                loadUrl(site.loginUrl)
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

/** Signs the app out of [site] by expiring the cookies its pages set. */
fun clearSiteCookies(site: JobSite) {
    val manager = CookieManager.getInstance()
    listOf("https://${site.host}", "https://www.${site.host}").forEach { url ->
        manager.getCookie(url)?.split(";")?.map { it.substringBefore("=").trim() }?.filter { it.isNotEmpty() }?.forEach { name ->
            listOf(site.host, ".${site.host}", "www.${site.host}").forEach { domain ->
                manager.setCookie(url, "$name=; Max-Age=0; Path=/; Domain=$domain")
            }
            manager.setCookie(url, "$name=; Max-Age=0; Path=/")
        }
    }
    manager.flush()
}
