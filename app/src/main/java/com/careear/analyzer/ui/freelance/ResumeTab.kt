package com.careear.analyzer.ui.freelance

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.resume.TailorItem
import com.careear.analyzer.ui.analysis.ChartColors
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.EmptyState
import kotlinx.coroutines.launch

private val SECTION_ORDER = listOf("عنوان", "خلاصه", "سوابق کاری", "مهارت‌ها", "پروژه‌ها", "تحصیلات", "دوره‌ها")

private fun actionLabel(a: String) = when (a.lowercase()) { "add" -> "اضافه کنید"; "edit" -> "بازنویسی"; "move" -> "جابه‌جا کنید"; "remove" -> "بردارید"; else -> a }
private fun actionColor(a: String) = when (a.lowercase()) { "add" -> ChartColors.good; "edit" -> ChartColors.info; "move" -> ChartColors.mid; else -> ChartColors.bad }

/**
 * «رزومه»: what to put where in the résumé for this one ad — grouped by résumé section, each
 * change ready to paste with the ad line it answers. Made on request and kept with the ad.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResumeTailorTab(job: JobPosting, detail: JobDetail?, listState: LazyListState) {
    val context = LocalContext.current
    val c = (context.applicationContext as CareearApp).container
    val all by c.resumeTailor.all.collectAsStateWithLifecycle()
    val saved = all.firstOrNull { it.key == "${job.siteId}:${job.id}" }
    // The résumé for this ad's category (or the one picked for this ad).
    val picked = com.careear.analyzer.ui.resume.rememberPickedResume(job)
    val resume = picked?.resume
    val ai by c.aiSettings.config.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var askAgain by remember { mutableStateOf(false) }
    val ready = resume?.text?.isNotBlank() == true && ai.hasKey && ai.consented && detail != null
    val run: () -> Unit = {
        if (ready && !busy) {
            busy = true; error = null
            scope.launch {
                runCatching { c.resumeTailor.tailor(resume!!.text, job, detail!!, com.careear.analyzer.data.knowledge.KnowledgePrompt.resumeLine(picked, com.careear.analyzer.data.profiles.ProfileCategory.forSite(job.siteId))) }.onFailure { error = it.message ?: "پیشنهادها ساخته نشد" }
                busy = false
            }
        }
    }
    LazyColumn(state = listState, contentPadding = PaddingValues(Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.cardGap), modifier = Modifier.fillMaxSize()) {
        if (resume != null && !busy) item { com.careear.analyzer.ui.resume.ResumePickerChip(job) }
        when {
            busy -> item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.xl).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.cardGap)) {
                        CircularProgressIndicator()
                        Text("در حال مقایسهٔ رزومه با خواسته‌های این آگهی…")
                    }
                }
            }
            saved == null -> item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    EmptyState(
                        Icons.Outlined.Description, "رزومه برای همین آگهی",
                        when {
                            resume?.text.isNullOrBlank() -> "برای این کار، ابتدا رزومه را اضافه کنید."
                            !ai.hasKey || !ai.consented -> "برای این کار، ابتدا سرویس هوش مصنوعی را متصل کنید."
                            else -> "می‌گوییم چه چیزی را در کدام بخش رزومه بگذارید، بازنویسی کنید یا بردارید تا با خواسته‌های این آگهی جور شود؛ فقط از سوابق واقعی خودتان."
                        },
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    // What is missing is one tap away, instead of a greyed-out button that says where to go.
                    val openResume = com.careear.analyzer.ui.search.LocalOpenResume.current
                    val openAi = com.careear.analyzer.ui.search.LocalOpenAi.current
                    when {
                        resume?.text.isNullOrBlank() -> Button(onClick = openResume, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Outlined.Description, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("افزودن رزومه", maxLines = 1)
                        }
                        !ai.hasKey || !ai.consented -> Button(onClick = openAi, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("اتصال هوش مصنوعی", maxLines = 1)
                        }
                        else -> Button(onClick = run, enabled = ready, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("پیشنهاد برای رزومه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            else -> {
                if (saved.headline.isNotBlank()) item(key = "headline") {
                    AppCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = Space.lg, top = Space.sm, bottom = Space.sm, end = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("عنوان بالای رزومه", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(saved.headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = { copyText(context, saved.headline) }) { Icon(Icons.Outlined.ContentCopy, "کپی عنوان") }
                        }
                    }
                }
                if (saved.keywords.isNotEmpty()) item(key = "kw") {
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Text("کلیدواژه‌های آگهی که در رزومه نیست", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("اگر واقعاً بلدید، با همین کلمه‌ها در رزومه بیاورید؛ سامانه‌های غربالگری دنبال همین‌ها هستند.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) { saved.keywords.forEach { SuggestionChip(onClick = { copyText(context, it) }, label = { Text(it, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }) } }
                        }
                    }
                }
                val groups = saved.items.groupBy { it.section }.toList().sortedBy { (s, _) -> SECTION_ORDER.indexOf(s).let { if (it < 0) 99 else it } }
                groups.forEach { (section, list) ->
                    item(key = "s$section") { Text(section, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = Space.xs, top = Space.sm)) }
                    items(list, key = { "i" + section + it.text.hashCode() }) { TailorCard(it) }
                }
                item(key = "again") {
                    TextButton(onClick = { askAgain = true }, modifier = Modifier.fillMaxWidth()) { Text("ساخت دوباره", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                }
                error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            }
        }
    }
    if (askAgain) AlertDialog(
        onDismissRequest = { askAgain = false },
        title = { Text("دوباره ساخته شود؟") },
        text = { Text("یک درخواست تازه به هوش مصنوعی می‌رود و توکن مصرف می‌کند؛ برای وقتی خوب است که رزومه را عوض کرده‌اید.") },
        confirmButton = { TextButton(onClick = { askAgain = false; run() }) { Text("بساز", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        dismissButton = { TextButton(onClick = { askAgain = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    )
}

@Composable
private fun TailorCard(t: TailorItem) {
    val context = LocalContext.current
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = Space.lg, end = Space.xs, top = Space.md, bottom = Space.md), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val col = actionColor(t.action)
                Surface(color = col.copy(alpha = 0.16f), shape = MaterialTheme.shapes.small) {
                    Text(actionLabel(t.action), color = col, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xs))
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { copyText(context, t.text) }) { Icon(Icons.Outlined.ContentCopy, "کپی متن") }
            }
            t.current?.takeIf { it.isNotBlank() }?.let {
                Text("الان: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = Space.md))
            }
            Text(t.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = Space.md))
            if (t.why.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(end = Space.md)) {
                Text("چرا:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(t.why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

internal fun copyText(context: android.content.Context, text: String) {
    context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("رزومه", text))
    android.widget.Toast.makeText(context, "کپی شد", android.widget.Toast.LENGTH_SHORT).show()
}
