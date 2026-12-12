package com.careear.analyzer.ui.profile

import android.webkit.CookieManager
import androidx.compose.runtime.Composable
import com.careear.analyzer.data.JobSite

/**
 * Signs in to [site] in Chrome itself, through a Custom Tab, so Chrome's saved passwords, Google
 * sign-in and autofill all work. The session stays in Chrome: the app's own reader (applications,
 * background checks) can't use it.
 */
@Composable
fun SiteLogin(site: JobSite, onOpened: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(site) {
        com.careear.analyzer.ui.openInCustomTab(context, site.loginUrl)
        onOpened()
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
