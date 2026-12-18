package com.careear.analyzer.ui.profile

import com.careear.analyzer.ui.theme.Space
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.animation.togetherWith
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.BookmarkBorder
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
    onOpenSaved: () -> Unit,
    onOpenHidden: () -> Unit,
    onOpenFollowed: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenRecent: () -> Unit,
    onOpenSettings: () -> Unit,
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

    Scaffold(topBar = { TopAppBar(title = { Text("پروفایل", fontWeight = FontWeight.Bold) }, actions = { com.careear.analyzer.ui.common.HelpButton(com.careear.analyzer.ui.common.HelpTopics.profile) }) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.lg, vertical = Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            val shelf = com.careear.analyzer.ui.common.rememberShelf()
            val saved by shelf.saved.collectAsStateWithLifecycle()
            val hidden by shelf.hidden.collectAsStateWithLifecycle()
            val followed by remember { ai.follows }.follows.collectAsStateWithLifecycle()
            val channels by remember { ai.sourceSettings }.channels.collectAsStateWithLifecycle()
            val publicOn = com.careear.analyzer.data.JobSites.publicSources.count { it.id in connected }
            val boardsOn = com.careear.analyzer.data.JobSites.boards.count { it.id in connected }
            val recent by shelf.recent.collectAsStateWithLifecycle()
            MenuGroup("کارهای من") {
                MenuRow(
                    Icons.Outlined.History, Accents.teal, "اخیراً دیده‌شده",
                    recent.firstOrNull()?.let { "آخرین: ${it.title}" } ?: "آگهی‌ها و پروژه‌هایی که باز کرده‌اید",
                    onOpenRecent,
                )
                MenuRow(
                    Icons.Outlined.BookmarkBorder, Accents.blue, "آگهی‌های نشان‌شده",
                    if (saved.isEmpty()) "آگهی‌هایی که با نشانک نگه می‌دارید" else "${PersianText.toPersianDigits(saved.size.toString())} آگهی",
                    onOpenSaved,
                )
                MenuRow(
                    Icons.Outlined.Apartment, Accents.green, "شرکت‌های دنبال‌شده",
                    if (followed.isEmpty()) "آگهی و تجربهٔ تازهٔ شرکت‌های دلخواه را خبر بگیرید"
                    else followed.take(3).joinToString("، ") { it.hit.name } + if (followed.size > 3) " و ${PersianText.toPersianDigits((followed.size - 3).toString())} شرکت دیگر" else "",
                    onOpenFollowed,
                )
                MenuRow(
                    Icons.Outlined.VisibilityOff, Accents.purple, "آگهی‌های پنهان",
                    if (hidden.isEmpty()) "آگهی‌هایی که با کشیدن کنار گذاشته‌اید" else "${PersianText.toPersianDigits(hidden.size.toString())} آگهی؛ برگرداندن از این‌جا",
                    onOpenHidden,
                )
            }
            MenuGroup("رزومه و تحلیل") {
                val library by remember { ai.resumeStore }.library.collectAsStateWithLifecycle()
                val kb by remember { ai.knowledge }.entries.collectAsStateWithLifecycle()
                MenuRow(
                    AppIcons.Resume, Accents.blue, "رزومه‌های من",
                    if (library.items.isEmpty()) "رزومه برای استخدام و برای کارهای فریلنسر"
                    else com.careear.analyzer.data.profiles.ProfileCategory.entries.mapNotNull { c ->
                        library.of(c).size.takeIf { it > 0 }?.let { "${c.label}: ${PersianText.toPersianDigits(it.toString())}" }
                    }.joinToString("، "),
                    onOpenResume,
                )
                MenuRow(
                    Icons.Outlined.Settings, Accents.pink, "هوش مصنوعی",
                    listOfNotNull(
                        balance?.let { if (it.unlimited) "مصرف: ${com.careear.analyzer.ui.ai.usdt(it.used)}" else "اعتبار: ${com.careear.analyzer.ui.ai.formatBalance(it)}" }
                            ?: "اتصال به سرویس".takeIf { !ai.aiSettings.config.value.hasKey },
                        "پایگاه دانش: ${PersianText.toPersianDigits(kb.count { it.enabled }.toString())} مورد",
                    ).joinToString(" · "),
                    onOpenAi,
                )
            }
            MenuGroup("منابع و اعلان‌ها") {
                MenuRow(
                    Icons.Outlined.Lock, Accents.purple, "حساب سایت‌های کاریابی",
                    "${PersianText.toPersianDigits(boardsOn.toString())} سایت متصل؛ ورود و پیگیری رزومه",
                ) { showTokens = true }
                MenuRow(
                    Icons.Outlined.Search, Accents.teal, "منابع جستجو",
                    "${PersianText.toPersianDigits(publicOn.toString())} منبع عمومی روشن · ${PersianText.toPersianDigits(channels.size.toString())} کانال تلگرام",
                    onOpenSources,
                )
                MenuRow(Icons.Outlined.Notifications, Accents.amber, "اعلان‌ها", "جستجوهای تحت نظر، شرکت‌های دنبال‌شده و فاصلهٔ بررسی", onOpenAlerts)
            }
            MenuGroup("برنامه") {
                MenuRow(Icons.Outlined.Tune, Accents.green, "تنظیمات", "ظاهر برنامه و دادهٔ ذخیره‌شده", onOpenSettings)
                MenuRow(Icons.Outlined.Info, Accents.blue, "دربارهٔ ما", null, onOpenAbout)
            }
            Spacer(Modifier.weight(1f))
            Text(
                "نسخهٔ ${PersianText.toPersianDigits(version)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(Space.xl),
            )
        }
    }

    if (showTokens) ProfileSheet(accountsVm, onDismiss = { showTokens = false })
}

/** A titled group of menu rows in one card, the rows split by thin lines. */
@Composable
internal fun MenuGroup(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text(
            title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = Space.sm, top = Space.sm),
        )
        AppCard(Modifier.fillMaxWidth()) {
            Column { content() }
        }
    }
}

@Composable
internal fun MenuRow(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, title: String, subtitle: String?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
        supportingContent = subtitle?.let { { Text(it, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        leadingContent = { IconTile(icon, tint) },
        trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/**
 * The theme choice as three small previews of the app itself (light, dark, and one split down the
 * middle for "follow the phone"), under a sun that turns into a moon. Colors fade across on change.
 */
@Composable
internal fun ThemePicker() {
    val shelf = com.careear.analyzer.ui.common.rememberShelf()
    val name by shelf.theme.collectAsStateWithLifecycle()
    val mode = com.careear.analyzer.ui.theme.ThemeMode.entries.firstOrNull { it.name == name } ?: com.careear.analyzer.ui.theme.ThemeMode.System
    val dark = com.careear.analyzer.ui.theme.LocalDarkTheme.current
    com.careear.analyzer.ui.common.AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Box(
                    Modifier.size(40.dp).background(if (dark) Color(0xFF3B4A8C) else Color(0xFFFFB627), androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    // The sun sets and the moon rises: each turns in as it fades in.
                    androidx.compose.animation.AnimatedContent(
                        dark,
                        transitionSpec = {
                            (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(350)) + androidx.compose.animation.scaleIn(initialScale = 0.4f))
                                .togetherWith(androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(200)) + androidx.compose.animation.scaleOut(targetScale = 0.4f))
                        },
                        label = "icon",
                    ) { d ->
                        val turn by androidx.compose.animation.core.animateFloatAsState(0f, label = "turn")
                        Icon(
                            if (d) Icons.Outlined.DarkMode else Icons.Outlined.LightMode, null,
                            tint = Color.White, modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = turn },
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("ظاهر برنامه", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        when (mode) {
                            com.careear.analyzer.ui.theme.ThemeMode.System -> "همراه با گوشی؛ الان ${if (dark) "تیره" else "روشن"}"
                            else -> "همیشه ${mode.label}"
                        },
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                com.careear.analyzer.ui.theme.ThemeMode.entries.forEach { m ->
                    ThemeTile(m, selected = m == mode, modifier = Modifier.weight(1f)) { shelf.setTheme(m.name) }
                }
            }
        }
    }
}

/** A tiny screen in the theme's own colors: a bar, two lines and the blue button. */
@Composable
private fun ThemeTile(mode: com.careear.analyzer.ui.theme.ThemeMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scale by androidx.compose.animation.core.animateFloatAsState(if (selected) 1f else 0.94f, label = "tileScale")
    val border by androidx.compose.animation.animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, label = "tileBorder")
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = "انتخاب تم ${mode.label}", onClick = onClick)
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        Box(
            Modifier.fillMaxWidth().height(86.dp)
                .border(2.dp, border, MaterialTheme.shapes.medium)
                .padding(Space.xs)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(9.dp)),
        ) {
            when (mode) {
                com.careear.analyzer.ui.theme.ThemeMode.Light -> MiniScreen(false, Modifier.fillMaxSize())
                com.careear.analyzer.ui.theme.ThemeMode.Dark -> MiniScreen(true, Modifier.fillMaxSize())
                com.careear.analyzer.ui.theme.ThemeMode.System -> androidx.compose.foundation.layout.Row(Modifier.fillMaxSize()) {
                    MiniScreen(false, Modifier.weight(1f).fillMaxHeight())
                    MiniScreen(true, Modifier.weight(1f).fillMaxHeight())
                }
            }
            if (selected) Box(
                Modifier.align(Alignment.TopStart).padding(Space.xs).size(18.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
        }
        Text(mode.label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MiniScreen(dark: Boolean, modifier: Modifier) {
    val bg = if (dark) Color(0xFF16171E) else Color(0xFFF3F4F8)
    val card = if (dark) Color(0xFF2A2B36) else Color.White
    val line = if (dark) Color(0xFF4A4C5C) else Color(0xFFD5D8E2)
    Column(modifier.background(bg).padding(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Box(Modifier.fillMaxWidth().height(10.dp).background(card, androidx.compose.foundation.shape.RoundedCornerShape(5.dp)))
        Column(Modifier.fillMaxWidth().background(card, androidx.compose.foundation.shape.RoundedCornerShape(5.dp)).padding(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Box(Modifier.fillMaxWidth(0.8f).height(4.dp).background(line, androidx.compose.foundation.shape.RoundedCornerShape(2.dp)))
            Box(Modifier.fillMaxWidth(0.5f).height(4.dp).background(line, androidx.compose.foundation.shape.RoundedCornerShape(2.dp)))
        }
        Box(Modifier.fillMaxWidth().height(9.dp).background(Color(0xFF2F6BFF), androidx.compose.foundation.shape.CircleShape))
    }
}
