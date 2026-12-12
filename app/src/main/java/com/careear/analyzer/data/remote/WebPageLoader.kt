package com.careear.analyzer.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.careear.analyzer.data.JobSite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Loads a site's pages in an off-screen WebView (one per site, so cookies and a passed security
 * check are reused) and returns what the site's extraction script reads from the page.
 *
 * When the site shows a security check instead of results, [extract] keeps waiting and the site
 * is listed in [sitesNeedingVerification]; the UI then shows [viewFor] so the user can complete
 * the check. When the site reloads the results page, extraction continues automatically.
 */
class WebPageLoader(private val appContext: Context) {

    private val webViews = mutableMapOf<String, WebView>()

    // Not View.post: on a WebView that isn't attached to a window, posted work waits until it is.
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _sitesNeedingVerification = MutableStateFlow<Set<String>>(emptySet())
    val sitesNeedingVerification: StateFlow<Set<String>> = _sitesNeedingVerification.asStateFlow()

    /** The site's WebView, detached from any previous parent so it can be shown. Main thread only. */
    fun viewFor(site: JobSite): View = webViewFor(site).also { (it.parent as? ViewGroup)?.removeView(it) }

    /** One page at a time per site: each site has a single WebView. */
    private val locks = mutableMapOf<String, Mutex>()

    /**
     * @param interactive false for background checks: nobody can pass a security check then, so a
     *   challenge fails with [ChallengeRequiredException] instead of waiting for the user.
     */
    suspend fun extract(site: JobSite, url: String, script: String, interactive: Boolean = true): String =
        synchronized(locks) { locks.getOrPut(site.id) { Mutex() } }.withLock { load(site, url, script, interactive) }

    private suspend fun load(site: JobSite, url: String, script: String, interactive: Boolean): String = withContext(Dispatchers.Main) {
        val webView = webViewFor(site)
        try {
            suspendCancellableCoroutine { cont ->
                webView.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean =
                        !isOnSite(req.url.host, site)

                    /** Bumped on every page load so polls from an older page stop. */
                    private var generation = 0

                    override fun onPageFinished(view: WebView, pageUrl: String?) {
                        Log.d(TAG, "${site.id}: page finished $pageUrl")
                        if (!cont.isActive || !isOnSite(android.net.Uri.parse(pageUrl ?: "").host, site)) return
                        poll(view, ++generation, startedAt = System.currentTimeMillis())
                    }

                    // Client-rendered sites (e.g. Jobvision) fill the list after the page has
                    // finished loading; the script reports `pending` until its items are there.
                    private fun poll(view: WebView, gen: Int, startedAt: Long) {
                        view.evaluateJavascript(script) { raw ->
                            if (!cont.isActive || gen != generation) return@evaluateJavascript
                            // evaluateJavascript hands back the JS string as a JSON string literal.
                            val json = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull()
                            Log.d(TAG, "${site.id}: extracted ${json?.take(200)}")
                            val obj = json?.let { runCatching { JSONObject(it) }.getOrNull() }
                            val timedOut = System.currentTimeMillis() - startedAt > PENDING_TIMEOUT_MS
                            when {
                                json == null || obj == null ->
                                    cont.resumeWithException(IOException("خواندن صفحه ناموفق بود"))
                                obj.optBoolean("challenge") && !interactive ->
                                    cont.resumeWithException(ChallengeRequiredException(site))
                                obj.optBoolean("challenge") -> setVerifying(site, true)
                                obj.optBoolean("pending") && !timedOut ->
                                    mainHandler.postDelayed({ poll(view, gen, startedAt) }, POLL_INTERVAL_MS)
                                else -> {
                                    CookieManager.getInstance().flush()
                                    cont.resume(json)
                                }
                            }
                        }
                    }

                    override fun onReceivedError(view: WebView, req: WebResourceRequest, error: WebResourceError) {
                        if (req.isForMainFrame) Log.w(TAG, "${site.id}: ${error.errorCode} ${error.description}")
                        if (req.isForMainFrame && cont.isActive) {
                            cont.resumeWithException(IOException("خطای شبکه: ${error.description}"))
                        }
                    }
                }
                cont.invokeOnCancellation { mainHandler.post { webView.stopLoading() } }
                Log.d(TAG, "${site.id}: load $url")
                webView.loadUrl(url)
            }
        } finally {
            setVerifying(site, false)
        }
    }

    /** Must not be shown while running in the background. */
    private fun setVerifying(site: JobSite, on: Boolean) =
        _sitesNeedingVerification.update { if (on) it + site.id else it - site.id }

    private fun isOnSite(host: String?, site: JobSite) =
        host != null && (host == site.host || host.endsWith(".${site.host}"))

    @SuppressLint("SetJavaScriptEnabled")
    private fun webViewFor(site: JobSite): WebView = webViews.getOrPut(site.id) {
        WebView(appContext).apply {
            // Shown later in an AndroidView: MATCH_PARENT keeps 100vh real (wrap-content makes it 0,
            // which cut security checks in half).
            layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            CookieManager.getInstance().setAcceptCookie(true)
            // Lay out off-screen at about the size the page is shown at later (the screen minus the bars
            // and the banner above it): a security check centred on the full height had its lower half
            // behind the bottom bar when shown, on pages that don't reflow.
            val dm = appContext.resources.displayMetrics
            val h = (dm.heightPixels * 0.7f).toInt()
            measure(
                View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
            )
            layout(0, 0, dm.widthPixels, h)
        }
    }

    private companion object {
        const val TAG = "WebPageLoader"
        const val POLL_INTERVAL_MS = 700L
        const val PENDING_TIMEOUT_MS = 20_000L
    }
}

/** The site wants a security check that only the user can pass (in the app). */
class ChallengeRequiredException(site: JobSite) : IOException("${site.name} بررسی امنیتی می‌خواهد")
