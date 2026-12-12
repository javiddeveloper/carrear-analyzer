package com.careear.analyzer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.SiteKind
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.common.AppCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubScreen(title: String, onBack: () -> Unit, snackbar: SnackbarHostState? = null, content: @Composable () -> Unit) {
    Scaffold(
        snackbarHost = { snackbar?.let { SnackbarHost(it) } },
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) { content() }
    }
}

@Composable
private fun Group(title: String, note: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp))
        AppCard(Modifier.fillMaxWidth()) { Column { content() } }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp)) }
    }
}

/** App settings: appearance, and the data the app keeps on the phone. */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var historySize by remember { mutableIntStateOf(-1) }
    androidx.compose.runtime.LaunchedEffect(Unit) { historySize = c.adHistory.size() }
    var confirm by remember { mutableStateOf(false) }
    SubScreen("تنظیمات", onBack, snackbar) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("ظاهر", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp))
            com.careear.analyzer.ui.profile.ThemePicker()
        }
        Group(
            "داده‌های روی گوشی",
            note = "تاریخچهٔ آگهی‌ها فقط روی همین گوشی است و برای «چند روز باز است»، «چندمین بار آگهی شده» و حقوق بازار به کار می‌رود.",
        ) {
            ListItem(
                headlineContent = { Text("تاریخچهٔ آگهی‌های دیده‌شده") },
                supportingContent = { Text(if (historySize < 0) "…" else "${PersianText.toPersianDigits(historySize.toString())} آگهی") },
                trailingContent = {
                    TextButton(onClick = { confirm = true }, enabled = historySize > 0) {
                        Icon(Icons.Outlined.DeleteOutline, null)
                        Text("پاک کردن", Modifier.padding(start = 6.dp))
                    }
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("تاریخچه پاک شود؟") },
        text = { Text("مقایسهٔ حقوق و سابقهٔ آگهی‌ها از صفر شروع می‌شود. آگهی‌های نشان‌شده و تحلیل‌ها می‌مانند.") },
        confirmButton = {
            TextButton(onClick = {
                confirm = false
                scope.launch { c.adHistory.clear(); historySize = 0; snackbar.showSnackbar("تاریخچهٔ آگهی‌ها پاک شد") }
            }) { Text("پاک شود", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("انصراف") } },
    )
}

/** Where search looks besides the job boards: public sources on or off, and the Telegram channels. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourcesScreen(onBack: () -> Unit) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val connected by c.accountStore.connected.collectAsStateWithLifecycle()
    val channels by c.sourceSettings.channels.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    SubScreen("منابع جستجو", onBack, snackbar) {
        listOf(SiteKind.Public, SiteKind.Freelance).forEach { kind ->
            Group(kind.label, note = if (kind == SiteKind.Freelance) "پروژه‌ها هم مثل آگهی‌ها در تب خودشان می‌آیند و برای جستجوهای تحت نظر اعلان می‌شوند." else null) {
                JobSites.publicSources.filter { it.kind == kind }.forEachIndexed { i, site ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    val on = site.id in connected
                    ListItem(
                        headlineContent = { Text(site.name) },
                        supportingContent = { Text(site.about) },
                        trailingContent = {
                            Switch(checked = on, onCheckedChange = { v -> if (v) c.accountStore.connect(site.id, asGuest = true) else c.accountStore.disconnect(site.id) })
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
            }
        }
        Group(
            "کانال‌های تلگرام",
            note = "فقط کانال‌های عمومی؛ پست‌های بیش از ۴۵ روز پیش نمی‌آیند. نام کانال را با @ یا لینک t.me وارد کنید.",
        ) {
            var input by remember { mutableStateOf("") }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    channels.forEach { ch ->
                        InputChip(
                            selected = false,
                            onClick = {},
                            label = { Text("@$ch") },
                            trailingIcon = {
                                IconButton(onClick = {
                                    c.sourceSettings.remove(ch)
                                    scope.launch {
                                        val r = snackbar.showSnackbar("@$ch برداشته شد", actionLabel = "برگردان", withDismissAction = true)
                                        if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) c.sourceSettings.add(ch)
                                    }
                                }, modifier = Modifier.padding(0.dp)) { Icon(Icons.Outlined.DeleteOutline, "برداشتن @$ch") }
                            },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = input, onValueChange = { input = it }, singleLine = true,
                        label = { Text("کانال تازه") }, placeholder = { Text("@channel") },
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = {
                        val added = c.sourceSettings.add(input)
                        scope.launch { snackbar.showSnackbar(if (added != null) "@$added اضافه شد" else "این نام کانال درست نیست") }
                        if (added != null) input = ""
                    }, enabled = input.isNotBlank()) { Icon(Icons.Outlined.Add, "افزودن کانال") }
                }
            }
        }
    }
}
