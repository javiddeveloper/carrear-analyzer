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
    val connected by vm.connected.collectAsStateWithLifecycle()
    val guests by vm.guests.collectAsStateWithLifecycle()
    val loggingIn by vm.loggingIn.collectAsStateWithLifecycle()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text("پروفایل", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))
            Text("توکن‌ها و اتصال حساب‌ها", style = MaterialTheme.typography.titleMedium)
            Text(
                "ورود با حساب در کروم انجام می‌شود، پس رمزهای ذخیره‌شده و ورود با گوگل کار می‌کنند. نشست در کروم می‌ماند؛ برای همین وضعیت رزومه‌ها را در خود سایت می‌بینید. در حالت مهمان فقط جستجو می‌کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            vm.sites.forEachIndexed { i, site ->
                if (i > 0) HorizontalDivider()
                SiteRow(
                    site = site,
                    isConnected = site.id in connected,
                    isGuest = site.id in guests,
                    onLogin = { vm.startLogin(site) },
                    onGuest = { vm.connectAsGuest(site) },
                    onDisconnect = { vm.disconnect(site) },
                )
            }
        }
    }

    loggingIn?.let { site -> SiteLogin(site, onOpened = vm::finishLogin) }
}

@Composable
private fun SiteRow(
    site: JobSite,
    isConnected: Boolean,
    isGuest: Boolean,
    onLogin: () -> Unit,
    onGuest: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(site.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                when {
                    !isConnected -> "متصل نیست"
                    isGuest -> "متصل، مهمان"
                    else -> "متصل با حساب"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isConnected) {
            // A guest can still sign in later.
            if (isGuest) TextButton(onClick = onLogin) { Text("ورود با حساب") }
            OutlinedButton(onClick = onDisconnect) { Text("قطع اتصال") }
        } else {
            OutlinedButton(onClick = onGuest) { Text("مهمان") }
            Button(onClick = onLogin) { Text("ورود با حساب") }
        }
    }
}
