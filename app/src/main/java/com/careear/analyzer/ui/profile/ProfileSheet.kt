package com.careear.analyzer.ui.profile

import com.careear.analyzer.ui.theme.Space
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.data.JobSite
import com.careear.analyzer.ui.openInCustomTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(vm: AccountsViewModel, onDismiss: () -> Unit) {
    val connected by vm.connected.collectAsStateWithLifecycle()
    val guests by vm.guests.collectAsStateWithLifecycle()
    val loggingIn by vm.loggingIn.collectAsStateWithLifecycle()
    val container = (LocalContext.current.applicationContext as com.careear.analyzer.CareearApp).container
    val tracking by container.accountStore.tracking.collectAsStateWithLifecycle()
    var trackingLogin by remember { mutableStateOf<JobSite?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = Space.xxl)) {
            Text("پروفایل", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))
            Text("توکن‌ها و اتصال حساب‌ها", style = MaterialTheme.typography.titleMedium)
            Text(
                "ورود با حساب در کروم انجام می‌شود، پس رمزهای ذخیره‌شده و ورود با گوگل کار می‌کنند. اپ به نشست کروم دسترسی ندارد؛ برای پیگیری وضعیت رزومه‌ها در جابینجا و جاب‌ویژن، «اتصال برای پیگیری» را بزنید و یک بار داخل اپ وارد شوید. در حالت مهمان فقط جستجو می‌کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs, bottom = Space.sm),
            )
            vm.sites.forEachIndexed { i, site ->
                if (i > 0) HorizontalDivider()
                SiteRow(
                    site = site,
                    isConnected = site.id in connected,
                    isGuest = site.id in guests,
                    tracks = site.id in container.applications.supported,
                    isTracking = site.id in tracking,
                    onTrack = { trackingLogin = site },
                    onLogin = { vm.startLogin(site) },
                    onGuest = { vm.connectAsGuest(site) },
                    onDisconnect = { vm.disconnect(site) },
                )
            }
        }
    }

    loggingIn?.let { site -> SiteLogin(site, onOpened = vm::finishLogin) }
    trackingLogin?.let { site ->
        TrackingLoginDialog(site, onDone = {
            trackingLogin = null
            container.accountStore.connect(site.id, asGuest = false)
            scope.launch { container.applications.refresh(interactive = true) }
        }, onCancel = { trackingLogin = null })
    }
}

@Composable
private fun SiteRow(
    site: JobSite,
    isConnected: Boolean,
    isGuest: Boolean,
    tracks: Boolean,
    isTracking: Boolean,
    onTrack: () -> Unit,
    onLogin: () -> Unit,
    onGuest: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        Column(Modifier.weight(1f)) {
            Text(site.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                // Says what is actually true: the app can only vouch for a login it can read itself.
                when {
                    !isConnected -> "متصل نیست"
                    isGuest -> "مهمان، فقط جستجو"
                    isTracking -> "پیگیری رزومه فعال است"
                    tracks -> "ورود در کروم؛ پیگیری خاموش"
                    else -> "ورود در کروم"
                },
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    isTracking -> androidx.compose.ui.graphics.Color(0xFF34C46A)
                    isConnected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            if (tracks && isConnected && !isTracking) TextButton(onClick = onTrack, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("اتصال برای پیگیری", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        if (isConnected) {
            // A guest can still sign in later.
            if (isGuest) TextButton(onClick = onLogin) { Text("ورود با حساب", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            OutlinedButton(onClick = onDisconnect) { Text("قطع اتصال", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        } else {
            OutlinedButton(onClick = onGuest) { Text("مهمان", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
            Button(onClick = onLogin) { Text("ورود با حساب", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        }
    }
}
