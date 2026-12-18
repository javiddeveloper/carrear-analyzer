package com.careear.analyzer.ui.linkedin

import com.careear.analyzer.ui.theme.Space
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.linkedin.LinkedInPerson
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.ui.common.VerificationOverlay

/** Opens a LinkedIn person's own screen; provided by the app's navigation. */
val LocalOpenLinkedInPerson = staticCompositionLocalOf<(LinkedInPerson, com.careear.analyzer.data.linkedin.ConnectContext?) -> Unit> { { _, _ -> } }

/**
 * Persian for LinkedIn's free text: asks Google Translate for [texts] once and gives back a lookup
 * that returns the Persian once it's there (the original until then, or if translation fails).
 * Names, companies and schools are never passed here.
 */
@Composable
fun rememberFa(texts: List<String?>): (String?) -> String? {
    val tr = (LocalContext.current.applicationContext as CareearApp).container.translator
    val known by tr.known.collectAsStateWithLifecycle()
    val list = remember(texts) { texts.filterNotNull().map { it.trim() }.filter { it.isNotEmpty() }.distinct() }
    LaunchedEffect(list) { if (list.isNotEmpty()) tr.toPersian(list) }
    return { t -> t?.let { known[it.trim()] ?: tr.cached(it) ?: it } }
}

/**
 * One section's translation, switched by the user with its translate button. Off by default; the
 * choice is kept per kind of section (e.g. every profile's «سوابق کاری»), so it stays as set.
 */
class FaSection(val on: Boolean, val busy: Boolean, val toggle: () -> Unit, val fa: (String?) -> String?, val alpha: () -> Float = { 1f })

/**
 * The translated texts of a section fade: out while the translation is on its way (dimmed, still
 * readable), then the new words fade in together; switching off fades back the same way.
 * Read in the draw phase, so the fade itself doesn't recompose the section.
 */
fun Modifier.faFade(s: FaSection): Modifier = this.graphicsLayer { alpha = s.alpha() }

@Composable
fun rememberFaSection(key: String, texts: List<String?>): FaSection {
    val context = LocalContext.current
    val tr = (context.applicationContext as CareearApp).container.translator
    val prefs = remember { context.getSharedPreferences("translate_sections", android.content.Context.MODE_PRIVATE) }
    var on by remember(key) { mutableStateOf(prefs.getBoolean(key, false)) }
    var busy by remember(key) { mutableStateOf(false) }
    val known by tr.known.collectAsStateWithLifecycle()
    val list = remember(texts) { texts.filterNotNull().map { it.trim() }.filter { it.isNotEmpty() }.distinct() }
    // shown: the Persian words are on screen. It changes only at the low point of a fade, so all the
    // texts of the section swap at once instead of word by word as answers arrive.
    var shown by remember(key) { mutableStateOf(on && list.all { tr.cached(it) != null }) }
    var ready by remember(key) { mutableStateOf(shown) }
    val alpha = remember(key) { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(list, on) {
        if (!on) { ready = false; return@LaunchedEffect }
        if (list.any { tr.cached(it) == null }) {
            if (!shown) ready = false
            busy = true
            try { tr.toPersian(list) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { } finally { busy = false }
        }
        ready = true
    }
    LaunchedEffect(on, ready) {
        val target = on && ready
        when {
            on && !ready -> alpha.animateTo(0.4f, androidx.compose.animation.core.tween(220))
            target != shown -> {
                alpha.animateTo(0f, androidx.compose.animation.core.tween(140, easing = androidx.compose.animation.core.FastOutLinearInEasing))
                shown = target
                alpha.animateTo(1f, androidx.compose.animation.core.tween(320, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
            }
            else -> alpha.animateTo(1f, androidx.compose.animation.core.tween(200))
        }
    }
    return FaSection(
        on = on, busy = busy,
        toggle = { on = !on; prefs.edit().putBoolean(key, on).apply() },
        fa = if (shown) { t -> t?.let { known[it.trim()] ?: tr.cached(it) ?: it } } else { t -> t },
        alpha = { alpha.value },
    )
}

/**
 * The translate button of a section: a small, quiet icon in the card's top corner (its touch area
 * stays 48dp); blue while the section is translated.
 */
@Composable
fun TranslateButton(s: FaSection, modifier: Modifier = Modifier) {
    val label = if (s.on) "خاموش کردن ترجمه" else "ترجمه به فارسی"
    androidx.compose.material3.IconButton(onClick = s.toggle, modifier = modifier) {
        if (s.busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp)
        else androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Outlined.Translate, contentDescription = label, modifier = Modifier.size(18.dp),
            tint = if (s.on) androidx.compose.material3.MaterialTheme.colorScheme.primary
            else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        )
    }
}

/** A section's title with its translate button at the end. */
@Composable
fun SectionTitle(title: String, s: FaSection) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { com.careear.analyzer.ui.common.SectionHeader(title) }
        // Pulled into the card's corner: the 48dp touch area would otherwise leave it indented.
        TranslateButton(s, Modifier.offset(x = 14.dp, y = (-10).dp).size(48.dp))
    }
}

/**
 * Parts in different scripts on one line («Karaj, Iran» and «ارتباط درجهٔ ۲»): each is isolated
 * (Unicode FSI…PDI) so it keeps its own direction and the separators stay where they belong.
 */
fun joinMixed(parts: List<String>, sep: String = "، "): String = parts.joinToString(sep) { "\u2068$it\u2069" }

/** A line with any Persian in it reads right to left as a whole; an all-English one keeps its own direction. */
fun lineDirection(text: String): androidx.compose.ui.text.style.TextDirection =
    if (text.any { it in '\u0600'..'\u06FF' }) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Content

/** LinkedIn's English numbers and labels, written in Persian without a translator. */
object LiFa {
    private fun digits(s: String) = PersianText.toPersianDigits(s)
    private fun amount(s: String) = digits(s.replace(Regex("""(\d)K\b"""), "$1 هزار").replace(Regex("""(\d)M\b"""), "$1 میلیون"))

    fun followers(s: String?) = s?.let { amount(it.replace(Regex("""\s*followers?""", RegexOption.IGNORE_CASE), "")) + " دنبال‌کننده" }
    fun connections(s: String?) = s?.replace(Regex("""\s*connections?""", RegexOption.IGNORE_CASE), "")?.let {
        if (it.endsWith("+")) "بیش از ${digits(it.dropLast(1))} ارتباط" else "${digits(it)} ارتباط"
    }
    fun employees(s: String?) = s?.replace(Regex("""\s*employees?""", RegexOption.IGNORE_CASE), "")?.trim()?.let {
        when {
            it.endsWith("+") -> "بیش از ${digits(it.dropLast(1))} نفر"
            "-" in it || "–" in it -> it.split('-', '–').let { p -> "${digits(p[0].trim())} تا ${digits(p[1].trim())} نفر" }
            else -> "${digits(it)} نفر"
        }
    }
    fun members(s: String?) = s?.let { Regex("""[\d,]+""").find(it)?.value }?.let { "${digits(it)} عضو در لینکدین" }
    fun degree(s: String?) = when (s?.trim()?.removePrefix("·")?.trim()) {
        "1st" -> "ارتباط درجهٔ ۱"
        "2nd" -> "ارتباط درجهٔ ۲"
        "3rd", "3rd+" -> "ارتباط درجهٔ ۳"
        else -> null
    }

    /** «2025-12» → «آذر ۱۴۰۴». */
    fun month(ym: String): String = PersianText.shamsi(ym)

    /** «Aug 2025 - Present · 1 yr 5 mos» → «مرداد ۱۴۰۴ تا اکنون، ۱ سال و ۵ ماه»: dates in the solar calendar. */
    fun dates(s: String?): String? = s?.let {
        val t = PersianText.shamsi(it).replace(Regex("""\s*·\s*"""), "، ").replace("Present", "اکنون").replace(Regex("""\s+[-–]\s+"""), " تا ")
            .replace(Regex("""(\d+) yrs?\s+(\d+) mos?"""), "$1 سال و $2 ماه")
            .replace(Regex("""(\d+) yrs?"""), "$1 سال").replace(Regex("""(\d+) mos?"""), "$1 ماه")
            .replace(Regex("""^Verified\s*"""), "")
        digits(t)
    }

    /** LinkedIn's «4h», «2w», «1mo» → «۴ ساعت پیش». */
    fun ago(s: String?): String? = PersianText.relative(s)
}

/** A person in a list: photo, name, how close they are, headline and place in Persian. */
@Composable
fun PersonRow(p: LinkedInPerson, fa: (String?) -> String?, photoSize: Dp = 48.dp, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        PersonPhoto(p.photo, p.name, photoSize)
        Column(Modifier.weight(1f)) {
            Text(p.name, style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            p.headline?.let { Text(fa(it) ?: it, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), maxLines = 2, overflow = TextOverflow.Ellipsis) }
            val sub = joinMixed(listOfNotNull(p.place?.let { fa(it) }, LiFa.degree(p.degree)))
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelSmall.copy(textDirection = lineDirection(sub)), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            p.match?.takeIf { it.isNotBlank() }?.let { m -> m.replace(Regex("^Current:\\s*"), "اکنون: ").replace(Regex("^Past:\\s*"), "قبلاً: ").replace(Regex("^Summary:\\s*"), "خلاصه: ") }?.let { Text(it, style = MaterialTheme.typography.labelSmall.copy(textDirection = lineDirection(it)), color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
fun PersonPhoto(url: String?, name: String, size: Dp) {
    if (url != null) AsyncImage(url, contentDescription = "عکس $name", modifier = Modifier.size(size).clip(CircleShape))
    else CompanyLogo(null, name, size = size, modifier = Modifier.clip(CircleShape))
}

/**
 * LinkedIn's security check, shown full-screen while [busy] and the check is up: inside a list
 * item the WebView would get no height.
 */
@Composable
fun LinkedInVerification(busy: Boolean, onCancel: () -> Unit) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val verifying by c.jobRepository.sitesNeedingVerification.collectAsStateWithLifecycle()
    if (busy && JobSites.LINKEDIN.id in verifying) androidx.compose.ui.window.Dialog(
        onDismissRequest = onCancel,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) { VerificationOverlay(JobSites.LINKEDIN, onCancel = onCancel) }
}
