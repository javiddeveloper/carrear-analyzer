package com.careear.analyzer.ui.profile

import androidx.compose.foundation.layout.Arrangement
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.Accents
import com.careear.analyzer.ui.common.IconTile
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.clickable
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.common.AppIcons

/** Profile tab: a list of settings pages, with the app version at the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onOpenAlerts: () -> Unit,
    onOpenResume: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenAi: () -> Unit,
    accountsVm: AccountsViewModel = viewModel(factory = AppViewModels.Factory),
) {
    var showTokens by rememberSaveable { mutableStateOf(false) }
    val ai = (LocalContext.current.applicationContext as com.careear.analyzer.CareearApp).container
    val balance by ai.aiClient.balance.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (ai.aiSettings.config.value.hasKey) runCatching { ai.aiClient.refreshBalance() }
    }
    val connected by accountsVm.connected.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }

    Scaffold(topBar = { TopAppBar(title = { Text("پروفایل", fontWeight = FontWeight.Bold) }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Icons.Outlined.Lock, Accents.purple, "توکن‌ها و اتصال حساب‌ها",
                "${PersianText.toPersianDigits(connected.size.toString())} سایت متصل",
            ) { showTokens = true }
            Row(Icons.Outlined.Notifications, Accents.amber, "اعلان‌ها", "جستجوهای تحت نظر و فاصلهٔ بررسی", onOpenAlerts)
            Row(AppIcons.Resume, Accents.blue, "رزومهٔ من", "رزومه، پروفایل و موقعیت هدف", onOpenResume)
            Row(
                Icons.Outlined.Settings, Accents.pink, "هوش مصنوعی",
                balance?.let { if (it.unlimited) "مصرف این کلید: ${com.careear.analyzer.ui.ai.usdt(it.used)}" else "اعتبار باقی‌مانده: ${com.careear.analyzer.ui.ai.formatBalance(it)}" } ?: "سرویس، مدل و کلید API برای تحلیل",
                onOpenAi,
            )
            Row(Icons.Outlined.Info, Accents.green, "دربارهٔ ما", null, onOpenAbout)
            Spacer(Modifier.weight(1f))
            Text(
                "نسخهٔ ${PersianText.toPersianDigits(version)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(24.dp),
            )
        }
    }

    if (showTokens) ProfileSheet(accountsVm, onDismiss = { showTokens = false })
}

@Composable
private fun Row(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, title: String, subtitle: String?, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), onClick = onClick) {
        ListItem(
            headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
            supportingContent = subtitle?.let { { Text(it) } },
            leadingContent = { IconTile(icon, tint) },
            colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        )
    }
}
