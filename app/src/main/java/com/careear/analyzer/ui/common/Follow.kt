package com.careear.analyzer.ui.common

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.company.CompanyHit
import com.careear.analyzer.work.JobAlerts
import kotlinx.coroutines.launch

/** Following one company from any page: whether it's followed, and a toggle that asks for notification permission first. */
class FollowAction(val following: Boolean, val toggle: () -> Unit)

/**
 * [seenJobs] and [seenReviews] are what the page shows now (null while unknown): they count as
 * seen, so only what comes later is announced.
 */
@Composable
fun rememberFollowAction(
    hit: CompanyHit?,
    snackbar: SnackbarHostState,
    seenJobs: () -> Collection<String>? = { null },
    seenReviews: () -> Collection<String>? = { null },
): FollowAction {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val follows = remember { (context.applicationContext as CareearApp).container.follows }
    val all by follows.follows.collectAsStateWithLifecycle()
    val following = hit != null && all.any { it.hit.siteId == hit.siteId && it.hit.id == hit.id }
    val follow = {
        if (hit != null) {
            follows.follow(hit, seenJobs(), seenReviews())
            scope.launch { snackbar.showSnackbar("${hit.name} را دنبال می‌کنید؛ آگهی و تجربهٔ تازه اعلان می‌شود. تنظیم در «حساب کاربری».", withDismissAction = true) }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) follow() else scope.launch { snackbar.showSnackbar("بدون اجازهٔ اعلان، خبر آگهی و تجربهٔ تازه نمی‌رسد.", withDismissAction = true) }
    }
    return FollowAction(following) {
        when {
            hit == null -> Unit
            following -> { follows.unfollow(hit); scope.launch { snackbar.showSnackbar("دیگر ${hit.name} را دنبال نمی‌کنید") } }
            JobAlerts.canNotify(context) -> follow()
            Build.VERSION.SDK_INT >= 33 -> permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> follow()
        }
    }
}
