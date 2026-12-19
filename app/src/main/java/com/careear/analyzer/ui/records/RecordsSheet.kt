package com.careear.analyzer.ui.records

import com.careear.analyzer.ui.theme.Space
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.records.RecordExplanation
import com.careear.analyzer.data.records.RecordKind
import com.careear.analyzer.data.records.RecordList
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.analysis.ChartColors
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.openInCustomTab
import kotlinx.coroutines.launch

/**
 * A company in one official register, inside the app: the entries come from the register's
 * API, newest first; under them the AI explains in plain words what they mean.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsSheet(kind: RecordKind, company: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = (context.applicationContext as CareearApp).container
    val ai by c.aiSettings.config.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    var list by remember { mutableStateOf<RecordList?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var explaining by remember { mutableStateOf(false) }
    var explanation by remember { mutableStateOf<RecordExplanation?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reload) {
        loading = true; error = null
        runCatching { c.records.load(kind, company, fresh = reload > 0) }
            .onSuccess { list = it }
            .onFailure { error = it.message ?: it.javaClass.simpleName }
        loading = false
    }
    val name = company.substringBefore('|').trim()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(
            Modifier.fillMaxWidth().navigationBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        ) {
            item(key = "head") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
                        Icon(if (kind == RecordKind.Codal) Icons.Outlined.AccountBalance else Icons.Outlined.Gavel, null, Modifier.padding(Space.md).size(24.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("${kind.title} · $name", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(kind.about, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { reload++ }, enabled = !loading) { Icon(Icons.Outlined.Refresh, "دوباره گرفتن") }
                }
            }
            val l = list
            when {
                loading -> item(key = "loading") {
                    Column(Modifier.fillMaxWidth().padding(Space.xxl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        CircularProgressIndicator()
                        Text("در حال گرفتن اطلاعات از ${kind.title}…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                error != null -> item(key = "error") {
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Text("${kind.title} جواب نداد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("ممکن است سایت شلوغ باشد یا اینترنت قطع شده باشد. چند لحظه بعد دوباره امتحان کنید.", style = MaterialTheme.typography.bodySmall)
                            Text(error.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(onClick = { reload++ }, modifier = Modifier.heightIn(min = 48.dp)) { Text("دوباره امتحان کن", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                        }
                    }
                }
                l == null || l.items.isEmpty() -> item(key = "empty") {
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Text("چیزی پیدا نشد", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                if (kind == RecordKind.Codal) "«$name» در کدال نیست. کدال فقط مال شرکت‌های بورسی و چند ناشر ثبت‌شده است؛ بیشتر شرکت‌های فناوری و استارتاپ‌ها آن‌جا نیستند و این بد نیست."
                                else "آگهی‌ای با نام «$name» در روزنامهٔ رسمی پیدا نشد. شاید شرکت با نام دیگری (معمولاً نام فارسی کامل) ثبت شده باشد.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                else -> {
                    item(key = "count") {
                        Text(
                            listOfNotNull(l.matchedName?.let { "به نام «$it»" }, l.symbol?.let { "نماد $it" }, "${PersianText.toPersianDigits(l.total.toString())} مورد").joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item(key = "items") {
                        AppCard(Modifier.fillMaxWidth()) {
                            Column {
                                l.items.take(20).forEachIndexed { i, it ->
                                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                            .then(if (it.url != null) Modifier.clickable(onClickLabel = "دیدن متن اصلی") { openInCustomTab(context, it.url) } else Modifier)
                                            .padding(horizontal = Space.lg, vertical = Space.md),
                                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md),
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                                            Text(it.title, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                            val sub = listOfNotNull(it.date, it.detail.takeIf { d -> d.isNotBlank() && d != l.matchedName }).joinToString(" · ")
                                            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (it.url != null) Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    item(key = "ai") {
                        val e = explanation
                        when {
                            explaining -> AppCard(Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(Space.lg), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                                    Text("هوش مصنوعی دارد ساده‌اش می‌کند…")
                                }
                            }
                            e != null -> Explanation(e)
                            else -> Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                                Button(
                                    onClick = {
                                        explaining = true; aiError = null
                                        scope.launch {
                                            runCatching { c.records.explain(l, company) }.onSuccess { explanation = it }.onFailure { aiError = it.message ?: "توضیح ساخته نشد" }
                                            explaining = false
                                        }
                                    },
                                    enabled = ai.hasKey && ai.consented,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("به زبان ساده بگو یعنی چه", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                }
                                Text(
                                    if (ai.hasKey && ai.consented) "هوش مصنوعی این موارد را می‌خواند و ساده می‌گوید برای کسی که می‌خواهد آن‌جا کار کند یعنی چه. کمی توکن مصرف می‌کند."
                                    else "برای این کار اول کلید هوش مصنوعی را در «حساب کاربری» وارد کنید.",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                aiError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Explanation(e: RecordExplanation) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text("به زبان ساده", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        if (e.summary.isNotBlank()) Text(e.summary, style = MaterialTheme.typography.bodyMedium)
        e.points.forEach { p ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = Space.sm).size(10.dp).background(tone(p.tone), CircleShape))
                Column(Modifier.weight(1f)) {
                    if (p.title.isNotBlank()) Text(p.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(p.text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (e.verdict.isNotBlank()) Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
            Text(e.verdict, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(Space.md))
        }
        Text("این توضیح را هوش مصنوعی از روی همین موارد نوشته و ممکن است اشتباه کند.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun tone(t: String): Color = when (t.lowercase()) { "good" -> ChartColors.good; "bad" -> ChartColors.bad; "warn" -> ChartColors.mid; else -> Color(0xFF8A93A6) }
