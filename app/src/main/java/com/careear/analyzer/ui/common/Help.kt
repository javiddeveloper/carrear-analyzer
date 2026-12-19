package com.careear.analyzer.ui.common

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.careear.analyzer.data.util.PersianText

/** One screen explained: what each part is, then how to use it, in words a 16-year-old gets at once. */
data class HelpTopic(
    val title: String,
    val intro: String,
    val parts: List<Pair<String, String>>,
    val steps: List<String> = emptyList(),
    val tip: String? = null,
)

/** Whether the help button shows at all; switched in settings. */
class HelpSettings(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("help", android.content.Context.MODE_PRIVATE)
    private val _show = kotlinx.coroutines.flow.MutableStateFlow(prefs.getBoolean(KEY, true))
    val show: kotlinx.coroutines.flow.StateFlow<Boolean> = _show

    fun setShow(on: Boolean) { prefs.edit().putBoolean(KEY, on).apply(); _show.value = on }

    private companion object { const val KEY = "show_fab" }
}

/**
 * The help of the screens on show. Each screen registers its topic (and whether it has a bottom
 * action bar) with [HelpButton]; the newest one wins, so during a navigation the screen coming in
 * takes over as soon as it's composed and the one leaving drops out when it's disposed.
 */
object HelpHost {
    class Entry(val topic: HelpTopic?, val overBar: Boolean)
    private val entries = androidx.compose.runtime.mutableStateMapOf<Any, Entry>()
    private val order = androidx.compose.runtime.mutableStateListOf<Any>()
    val current: Entry? get() = order.lastOrNull()?.let { entries[it] }

    internal fun put(owner: Any, e: Entry) { entries[owner] = e; if (owner !in order) order.add(owner) }
    internal fun drop(owner: Any) { entries.remove(owner); order.remove(owner) }
}

/**
 * This screen's help, as a «?» in its top bar (where people look for it, and where it covers nothing).
 * Hidden when help is switched off in settings. [overBar] is kept for callers; the button no longer floats.
 */
@Composable
fun HelpButton(topic: HelpTopic, @Suppress("UNUSED_PARAMETER") overBar: Boolean = false) {
    val settings = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.careear.analyzer.CareearApp).container.helpSettings
    val show by settings.show.collectAsState()
    if (!show) return
    var open by remember { mutableStateOf(false) }
    androidx.compose.material3.IconButton(onClick = { open = true }) {
        Icon(Icons.AutoMirrored.Outlined.HelpOutline, "راهنمای این صفحه", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) HelpSheet(topic) { open = false }
}

/** For full-screen web pages (a site's own page): the help FAB stays away so it covers none of its buttons. */
@Composable
fun HideHelp() {
    val owner = remember { Any() }
    androidx.compose.runtime.DisposableEffect(owner) { onDispose { HelpHost.drop(owner) } }
    androidx.compose.runtime.SideEffect { HelpHost.put(owner, HelpHost.Entry(null, false)) }
}

/**
 * Dialog windows draw edge to edge with their own system bars: make the status and navigation bar
 * icons dark on a light theme and light on a dark one, so they never vanish into the background.
 */
@Composable
fun DialogSystemBars() {
    val view = androidx.compose.ui.platform.LocalView.current
    val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    androidx.compose.runtime.SideEffect {
        (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }
}

/**
 * The app's one help button, over every screen: small, at the end corner, out of the way while
 * scrolling down (back on the first move up). Hidden when switched off in settings.
 */
@Composable
fun HelpFab(show: Boolean, scrolledAway: Boolean, modifier: Modifier = Modifier) {
    val e = HelpHost.current
    var open by remember { mutableStateOf(false) }
    val visible = show && e?.topic != null && !scrolledAway
    val bottom by androidx.compose.animation.core.animateDpAsState(if (e?.overBar == true) 88.dp else 16.dp, label = "helpFabLift")
    androidx.compose.animation.AnimatedVisibility(
        visible,
        modifier = modifier.navigationBarsPadding().padding(end = Space.xs, bottom = bottom),
        enter = androidx.compose.animation.scaleIn() + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut(),
    ) {
        // Small and quiet so it doesn't sit on the content: a faint 36dp disc in a 48dp touch area.
        androidx.compose.foundation.layout.Box(
            Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape).clickable(onClickLabel = "راهنمای این صفحه") { open = true },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                shadowElevation = 1.dp, modifier = Modifier.size(36.dp),
            ) {
                androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Outlined.HelpOutline, "راهنمای این صفحه", Modifier.size(20.dp))
                }
            }
        }
    }
    val topic = e?.topic
    if (open && topic != null) HelpSheet(topic) { open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSheet(topic: HelpTopic, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(
            Modifier.fillMaxWidth().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                        Icon(Icons.AutoMirrored.Outlined.HelpOutline, null, Modifier.padding(Space.md).size(24.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Text(topic.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                }
            }
            item { Text(topic.intro, style = MaterialTheme.typography.bodyLarge) }
            if (topic.parts.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text("این صفحه چه چیزهایی دارد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    AppCard(Modifier.fillMaxWidth()) {
                        Column {
                            topic.parts.forEachIndexed { i, (name, text) ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            if (topic.steps.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    Text("چطور استفاده کنم", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    topic.steps.forEachIndexed { i, s ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.Top) {
                            Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                                Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape, modifier = Modifier.size(26.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(PersianText.toPersianDigits((i + 1).toString()), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(s, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(top = Space.xs))
                        }
                    }
                }
            }
            topic.tip?.let { tip ->
                item {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                        Row(Modifier.padding(Space.md), horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Outlined.Lightbulb, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(tip, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                }
            }
            item { Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("فهمیدم", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } }
        }
    }
}


/**
 * Loads [url] once the WebView has its real size. A page loaded while the view is still 0×0
 * keeps 100vh = 0 for good, so pages built on vh units (Divar's chat) are never drawn.
 */
fun android.webkit.WebView.loadWhenLaidOut(url: String) {
    if (width > 0 && height > 0) { loadUrl(url); return }
    addOnLayoutChangeListener(object : android.view.View.OnLayoutChangeListener {
        override fun onLayoutChange(v: android.view.View, l: Int, t: Int, r: Int, b: Int, ol: Int, ot: Int, or: Int, ob: Int) {
            if (r - l > 0 && b - t > 0) { v.removeOnLayoutChangeListener(this); loadUrl(url) }
        }
    })
}
