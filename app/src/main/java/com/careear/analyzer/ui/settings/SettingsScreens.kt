package com.careear.analyzer.ui.settings

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
private fun SubScreen(title: String, onBack: () -> Unit, snackbar: SnackbarHostState? = null, help: com.careear.analyzer.ui.common.HelpTopic? = null, content: @Composable () -> Unit) {
    Scaffold(
        snackbarHost = { snackbar?.let { SnackbarHost(it) } },
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
                actions = { help?.let { com.careear.analyzer.ui.common.HelpButton(it) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.lg),
        ) { content() }
    }
}

@Composable
private fun Group(title: String, note: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = Space.sm))
        AppCard(Modifier.fillMaxWidth()) { Column { content() } }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.sm)) }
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
    SubScreen("تنظیمات", onBack, snackbar, com.careear.analyzer.ui.common.HelpTopics.settings) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text("ظاهر", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = Space.sm))
            com.careear.analyzer.ui.profile.ThemePicker()
        }
        val showHelp by c.helpSettings.show.collectAsStateWithLifecycle()
        Group("راهنما", note = "دکمهٔ گرد «؟» گوشهٔ هر صفحه، اجزای همان صفحه را ساده توضیح می‌دهد. اگر دیگر لازمش ندارید خاموشش کنید.") {
            ListItem(
                headlineContent = { Text("دکمهٔ راهنما در صفحه‌ها", maxLines = 1) },
                supportingContent = { Text(if (showHelp) "روشن" else "خاموش", maxLines = 1) },
                trailingContent = { Switch(checked = showHelp, onCheckedChange = c.helpSettings::setShow) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
        SearchTabs()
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
                        Text("پاک کردن", Modifier.padding(start = Space.sm), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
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
            }) { Text("پاک شود", color = MaterialTheme.colorScheme.error, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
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
    SubScreen("منابع جستجو", onBack, snackbar, com.careear.analyzer.ui.common.HelpTopics.sources) {
        listOf(SiteKind.Public, SiteKind.Freelance).forEach { kind ->
            Group(kind.label, note = if (kind == SiteKind.Freelance) "پروژه‌ها هم مثل آگهی‌ها در تب خودشان می‌آیند و برای جستجوهای تحت نظر اعلان می‌شوند." else null) {
                JobSites.publicSources.filter { it.kind == kind }.forEachIndexed { i, site ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = Space.lg), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    val on = site.id in connected
                    ListItem(
                        headlineContent = { Text(site.name) },
                        supportingContent = { Text(site.about) },
                        trailingContent = {
                            Switch(checked = on, onCheckedChange = { v -> if (v) c.accountStore.connect(site.id, asGuest = true) else c.accountStore.disconnect(site.id) })
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.padding(vertical = Space.xs),
                    )
                }
            }
        }
        TelegramChannels(snackbar)
        LinkedInPlace()
    }
}

/** Places LinkedIn has many jobs in; blank is remote anywhere. */
private val LINKEDIN_PLACES = listOf("" to "دورکاری، همه‌جا", "Germany" to "آلمان", "Netherlands" to "هلند", "United Arab Emirates" to "امارات", "Turkey" to "ترکیه", "Canada" to "کانادا")

/** Where LinkedIn's tab looks: it lists no jobs located in Iran. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LinkedInPlace() {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val place by c.sourceSettings.linkedinLocation.collectAsStateWithLifecycle()
    var input by remember(place) { mutableStateOf(place) }
    var signedIn by remember { mutableStateOf(c.linkedIn.isSignedIn()) }
    var postsOn by remember { mutableStateOf(c.linkedIn.postsOn) }
    var login by remember { mutableStateOf(false) }
    Group("حساب لینکدین", note = "با ورود، پست‌های استخدام هم در تب لینکدین می‌آیند و در صفحهٔ شرکتِ هر آگهی می‌توانید کارکنان فعلی و قبلی را ببینید. این‌ها فقط موقع جستجوی خودتان خوانده می‌شوند، نه در بررسی پس‌زمینه.") {
        ListItem(
            headlineContent = { Text(if (signedIn) "وارد شده‌اید" else "وارد نشده‌اید") },
            trailingContent = { TextButton(onClick = { login = true }) { Text(if (signedIn) "ورود دوباره" else "ورود به لینکدین") } },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        HorizontalDivider(Modifier.padding(start = Space.lg), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ListItem(
            headlineContent = { Text("پست‌های استخدام") },
            supportingContent = { Text("پست‌هایی که کسی در آن‌ها نیرو می‌خواهد، بالای آگهی‌های لینکدین") },
            trailingContent = { Switch(checked = postsOn, enabled = signedIn, onCheckedChange = { postsOn = it; c.linkedIn.postsOn = it }) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
    if (login) com.careear.analyzer.ui.profile.TrackingLoginDialog(
        site = JobSites.LINKEDIN, title = "ورود به لینکدین", note = com.careear.analyzer.ui.detail.LINKEDIN_LOGIN_NOTE,
        onDone = { login = false; signedIn = c.linkedIn.isSignedIn() }, onCancel = { login = false },
    )
    Group("مکان آگهی‌های لینکدین", note = "لینکدین آگهی با محل ایران ندارد. پیش‌فرض، کارهای دورکاری در همهٔ دنیاست؛ می‌توانید یک کشور یا شهر را به انگلیسی بنویسید.") {
        Column(Modifier.padding(horizontal = Space.lg, vertical = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                LINKEDIN_PLACES.forEach { (value, label) ->
                    androidx.compose.material3.FilterChip(
                        selected = place.equals(value, ignoreCase = true),
                        onClick = { c.sourceSettings.setLinkedinLocation(value) },
                        label = { Text(label) },
                    )
                }
            }
            com.careear.analyzer.ui.common.AppTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("مکان دیگر (به انگلیسی)") },
                singleLine = true,
                trailingIcon = {
                    if (input.trim() != place) TextButton(onClick = { c.sourceSettings.setLinkedinLocation(input) }) { Text("ذخیره") }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Channels known to post jobs; offered with one tap when not in the list yet. */
private val SUGGESTED = com.careear.analyzer.data.adapter.sources.TelegramAdapter.DEFAULT_CHANNELS + com.careear.analyzer.data.adapter.sources.TelegramAdapter.SUGGESTED_CHANNELS

/**
 * Telegram channels: each one as who it is (photo, name, members), how alive it is and how much
 * of it is job ads, switched on or off without losing it. A new channel is looked up first and
 * shown as a preview, so nothing that isn't a public channel gets added.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TelegramChannels(snackbar: SnackbarHostState) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val channels by c.sourceSettings.channels.collectAsStateWithLifecycle()
    val off by c.sourceSettings.off.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val infos = remember { androidx.compose.runtime.mutableStateMapOf<String, com.careear.analyzer.data.adapter.sources.ChannelInfo?>() }
    androidx.compose.runtime.LaunchedEffect(channels) {
        channels.filter { it !in infos }.forEach { ch -> launch { infos[ch] = runCatching { c.telegram.info(ch) }.getOrNull() } }
    }
    var input by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<com.careear.analyzer.data.adapter.sources.ChannelInfo?>(null) }
    var looking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val lookUp: () -> Unit = {
        val name = c.sourceSettings.normalize(input)
        error = null; preview = null
        when {
            name == null -> error = "نام کانال باید با حرف انگلیسی شروع شود و ۵ تا ۳۲ نویسه باشد."
            channels.any { it.equals(name, true) } -> error = "@$name همین الان در فهرست است."
            else -> { looking = true; scope.launch { preview = runCatching { c.telegram.info(name) }.getOrNull(); if (preview == null) error = "کانال عمومی با نام @$name پیدا نشد."; looking = false } }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = Space.sm)) {
            Text("کانال‌های تلگرام", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            Text("${PersianText.toPersianDigits(c.sourceSettings.active.size.toString())} از ${PersianText.toPersianDigits(channels.size.toString())} روشن", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Add: type, look it up, see it, then add.
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    com.careear.analyzer.ui.common.AppTextField(
                        value = input, onValueChange = { input = it; error = null; preview = null }, singleLine = true,
                        label = { Text("افزودن کانال") }, placeholder = { Text("@channel یا لینک t.me") },
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { lookUp() }),
                        modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material3.FilledTonalButton(onClick = lookUp, enabled = input.isNotBlank() && !looking, modifier = Modifier.heightIn(min = 48.dp)) {
                        if (looking) androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("بررسی", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
                androidx.compose.animation.AnimatedVisibility(preview != null) {
                    preview?.let { p ->
                        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                                ChannelSummary(p)
                                androidx.compose.material3.Button(
                                    onClick = {
                                        c.sourceSettings.add(p.name); infos[p.name] = p
                                        preview = null; input = ""
                                        scope.launch { snackbar.showSnackbar("@${p.name} اضافه شد و در جستجو می‌آید") }
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) { Icon(Icons.Outlined.Add, null); Text("افزودن به منابع", Modifier.padding(start = Space.sm), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                            }
                        }
                    }
                }
                val suggestions = SUGGESTED.filter { s -> channels.none { it.equals(s, true) } }
                if (suggestions.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text("پیشنهادی", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        suggestions.forEach { s ->
                            androidx.compose.material3.AssistChip(
                                onClick = { c.sourceSettings.add(s) },
                                label = { Text("@$s", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                                leadingIcon = { Icon(Icons.Outlined.Add, "افزودن @$s", Modifier.size(18.dp)) },
                            )
                        }
                    }
                }
            }
        }
        if (channels.isEmpty()) Text(
            "هنوز کانالی ندارید؛ از پیشنهادی‌ها بزنید یا نام کانالی را بنویسید.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.sm),
        ) else AppCard(Modifier.fillMaxWidth()) {
            Column {
                channels.forEachIndexed { i, ch ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    val info = infos[ch]
                    val on = ch !in off
                    Row(
                        Modifier.fillMaxWidth().padding(start = Space.md, end = Space.xs, top = Space.md, bottom = Space.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Space.md),
                    ) {
                        com.careear.analyzer.ui.common.CompanyLogo(info?.photo, info?.title ?: ch, size = 44.dp)
                        Column(Modifier.weight(1f).then(if (on) Modifier else Modifier.alpha(0.55f)), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                            Text(info?.title ?: "@$ch", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull("@$ch", info?.members?.let { "${membersFa(it)} عضو" }, info?.lastPost?.let { lastPostFa(it) })
                                    .joinToString(" · ") + if (ch in infos && info == null) " · خوانده نشد" else "",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            info?.jobShare?.let { JobShareBar(it) }
                        }
                        Switch(checked = on, onCheckedChange = { c.sourceSettings.setOn(ch, it) })
                        IconButton(onClick = {
                            c.sourceSettings.remove(ch)
                            scope.launch {
                                val r = snackbar.showSnackbar("@$ch برداشته شد", actionLabel = "برگردان", withDismissAction = true)
                                if (r == androidx.compose.material3.SnackbarResult.ActionPerformed) c.sourceSettings.add(ch)
                            }
                        }) { Icon(Icons.Outlined.DeleteOutline, "برداشتن @$ch", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
        Text(
            "فقط کانال‌های عمومی خوانده می‌شوند و پست‌های بیش از ۴۵ روز پیش نمی‌آیند. نوار سبز یعنی چه سهمی از پست‌های اخیر کانال آگهی کاری است.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.sm),
        )
    }
}

@Composable
private fun ChannelSummary(p: com.careear.analyzer.data.adapter.sources.ChannelInfo) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        com.careear.analyzer.ui.common.CompanyLogo(p.photo, p.title, size = 52.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(p.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2)
            Text(
                listOfNotNull("@${p.name}", p.members?.let { "${membersFa(it)} عضو" }, p.lastPost?.let { lastPostFa(it) }).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "${PersianText.toPersianDigits(p.postsPerWeek.toString())} پست در هفتهٔ اخیر",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            p.jobShare?.let { JobShareBar(it) }
        }
    }
}

/** How much of a channel is job ads, as a short green bar with its percent. */
@Composable
private fun JobShareBar(percent: Int) {
    val color = when { percent >= 60 -> Color(0xFF34C46A); percent >= 30 -> Color(0xFFF5B425); else -> MaterialTheme.colorScheme.outline }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(top = Space.xs)) {
        androidx.compose.foundation.layout.Box(
            Modifier.width(72.dp).height(5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(percent / 100f).height(5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(color))
        }
        Text("${PersianText.toPersianDigits(percent.toString())}٪ آگهی کاری", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** «26.3K» → «۲۶٫۳ هزار». */
private fun membersFa(m: String): String {
    val t = m.trim()
    val n = t.dropLast(1)
    return PersianText.toPersianDigits(
        when {
            t.endsWith("K", true) -> "$n هزار"
            t.endsWith("M", true) -> "$n میلیون"
            else -> t
        },
    ).replace('.', '٫')
}

private fun lastPostFa(at: Long): String {
    val days = ((System.currentTimeMillis() - at) / (24 * 60 * 60 * 1000L)).toInt()
    return when {
        days <= 0 -> "پست امروز"
        else -> "آخرین پست ${PersianText.toPersianDigits(days.toString())} روز پیش"
    }
}

/**
 * The search tabs: switch the whole job or freelance half off, hide single tabs, and order them.
 * Only connected sites are listed; the last tab or section left on can't be switched off.
 */
@Composable
private fun SearchTabs() {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val connected by c.accountStore.connected.collectAsStateWithLifecycle()
    val layout by c.tabLayout.layout.collectAsStateWithLifecycle()
    val sites = JobSites.all.filter { it.id in connected }
    val ordered = layout.sorted(sites)
    val shownCount = layout.tabs(sites).size
    val divider = @Composable { HorizontalDivider(Modifier.padding(start = Space.lg), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)) }

    Group("بخش‌ها", note = "بخشی که خاموش باشد در جستجو و اعلان‌ها نمی‌آید؛ هر وقت خواستید دوباره روشنش کنید.") {
        com.careear.analyzer.data.Section.entries.forEachIndexed { i, section ->
            if (i > 0) divider()
            val on = section !in layout.sectionsOff
            val lastOn = on && layout.sectionsOff.size == com.careear.analyzer.data.Section.entries.size - 1
            ListItem(
                headlineContent = { Text(section.label) },
                supportingContent = { Text(if (lastOn) "دست‌کم یک بخش باید روشن بماند" else section.about) },
                trailingContent = { Switch(checked = on, enabled = !lastOn, onCheckedChange = { c.tabLayout.setSection(section, it) }) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }

    Group(
        "ستون‌های جستجو",
        note = "با فلش‌ها جای هر ستون را عوض کنید؛ ستون بالایی اول می‌آید. سایتی که این‌جا نیست وصل نشده؛ از «منابع جستجو» یا «اتصال به سایت‌ها» روشنش کنید.",
    ) {
        if (ordered.isEmpty()) Text(
            "هنوز به هیچ سایتی وصل نیستید.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(Space.lg),
        )
        ordered.forEachIndexed { i, site ->
            if (i > 0) divider()
            val sectionOn = layout.sectionOn(site.kind)
            val shown = layout.shows(site)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = Space.xs, end = Space.md).alpha(if (sectionOn) 1f else 0.45f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { c.tabLayout.move(sites, site.id, -1) }, enabled = i > 0) {
                    Icon(Icons.Filled.KeyboardArrowUp, "بردن ${site.name} به بالا")
                }
                IconButton(onClick = { c.tabLayout.move(sites, site.id, +1) }, enabled = i < ordered.lastIndex) {
                    Icon(Icons.Filled.KeyboardArrowDown, "بردن ${site.name} به پایین")
                }
                Column(Modifier.weight(1f).padding(horizontal = Space.sm)) {
                    Text(site.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                    Text(
                        if (!sectionOn) "بخش ${com.careear.analyzer.data.Section.of(site.kind).label} خاموش است" else site.kind.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Switch(
                    checked = shown,
                    enabled = sectionOn && !(shown && shownCount == 1),
                    onCheckedChange = { c.tabLayout.setShown(site.id, it) },
                )
            }
        }
        if (layout != com.careear.analyzer.data.Layout()) {
            divider()
            TextButton(onClick = { c.tabLayout.reset() }, modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xs).heightIn(min = 48.dp)) {
                Text("برگرداندن به حالت اول", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}
