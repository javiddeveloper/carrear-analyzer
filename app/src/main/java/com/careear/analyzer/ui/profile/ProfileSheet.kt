package com.careear.analyzer.ui.profile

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
    val context = LocalContext.current
    val connected by vm.connected.collectAsStateWithLifecycle()
    val pending by vm.pendingLogin.collectAsStateWithLifecycle()
    var askConfirm by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { vm.onAppPaused() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (vm.onAppResumed()) askConfirm = true }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text("پروفایل", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))
            Text("توکن‌ها و اتصال حساب‌ها", style = MaterialTheme.typography.titleMedium)
            Text(
                "ورود در Chrome انجام می‌شود؛ آگهی‌هایی که از اپ باز می‌کنید هم در Chrome باز می‌شوند و با همین حساب می‌توانید درخواست بدهید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            vm.sites.forEachIndexed { i, site ->
                if (i > 0) HorizontalDivider()
                SiteRow(
                    site = site,
                    isConnected = site.id in connected,
                    onLogin = {
                        vm.onLoginStarted(site)
                        openInCustomTab(context, site.loginUrl)
                    },
                    onDisconnect = { vm.disconnect(site) },
                )
            }
        }
    }

    val site = pending
    if (askConfirm && site != null) {
        AlertDialog(
            onDismissRequest = { askConfirm = false; vm.confirmLogin(false) },
            title = { Text("ورود به ${site.name}") },
            text = { Text("وارد حساب ${site.name} شدید؟") },
            confirmButton = { TextButton(onClick = { askConfirm = false; vm.confirmLogin(true) }) { Text("بله، وارد شدم") } },
            dismissButton = { TextButton(onClick = { askConfirm = false; vm.confirmLogin(false) }) { Text("نه هنوز") } },
        )
    }
}

@Composable
private fun SiteRow(site: JobSite, isConnected: Boolean, onLogin: () -> Unit, onDisconnect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(site.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                if (isConnected) "متصل" else "متصل نیست",
                style = MaterialTheme.typography.labelMedium,
                color = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isConnected) {
            OutlinedButton(onClick = onDisconnect) { Text("قطع اتصال") }
        } else {
            Button(onClick = onLogin) { Text("ورود") }
        }
    }
}
