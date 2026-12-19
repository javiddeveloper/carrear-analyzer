package com.careear.analyzer.ui.freelance

import com.careear.analyzer.ui.theme.Space
import com.careear.analyzer.ui.common.loadWhenLaidOut
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.clickable
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSite
import com.careear.analyzer.data.freelance.BidRecord
import com.careear.analyzer.data.freelance.BidStatus
import com.careear.analyzer.data.freelance.EmployerProfile
import com.careear.analyzer.data.freelance.FreelanceRepository
import com.careear.analyzer.data.freelance.ProjectInfo
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.analysis.ChartColors
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.theme.AppTheme
import com.careear.analyzer.ui.theme.forRating
import kotlinx.coroutines.launch

private fun fa(n: Number) = PersianText.toPersianDigits(n.toString())
private fun fa1(f: Float) = PersianText.toPersianDigits("%.1f".format(java.util.Locale.US, f))
/** 12500000 → «۱۲٬۵۰۰٬۰۰۰». */
fun tomans(n: Long) = PersianText.toPersianDigits("%,d".format(java.util.Locale.US, n)).replace(',', '٬')

/** «۵٬۰۰۰٬۰۰۰ تومان», or «توافقی» when the price is left to agree (Divar posts without one). */
fun price(n: Long) = if (n > 0) "${tomans(n)} تومان" else "توافقی"

@Composable
private fun Title(text: String, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        trailing?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun Bar(label: String, score: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(0.36f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth((score / 5f).coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(AppTheme.rating.forRating(score)))
        }
        Text(fa1(score), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Dot(color: Color, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = Space.sm).size(8.dp).background(color, CircleShape))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Who is hiring and who else bid: the employer's score from freelancers who worked with them
 * (Ponisha shows it publicly), their reviews, and the competing bids with their ratings and times.
 */
@Composable
fun EmployerTab(project: ProjectInfo?, loading: Boolean, listState: LazyListState) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val employer by produceState<Pair<EmployerProfile?, Boolean>>(null to (project?.employerUrl != null), project?.employerUrl) {
        value = project?.employerUrl?.let { runCatching { c.freelance.employer(it) }.getOrNull() } to false
    }
    LazyColumn(state = listState, contentPadding = PaddingValues(Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.cardGap), modifier = Modifier.fillMaxSize()) {
        if (project == null) {
            item { if (loading) Text("در حال خواندن پروژه…", Modifier.padding(Space.lg)) else EmptyState(Icons.Outlined.Person, "پروژه خوانده نشد", "صفحه را تازه کنید.") }
            return@LazyColumn
        }
        item(key = "employer") {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    val (e, busy) = employer
                    Title("کارفرما", e?.lastActive?.let { "آخرین فعالیت $it" })
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                        com.careear.analyzer.ui.common.CompanyLogo(project.employerPhoto, e?.name ?: project.employer, size = 48.dp)
                        Text(
                            e?.score?.let(::fa1) ?: "–", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                            color = e?.score?.let { AppTheme.rating.forRating(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(e?.name ?: project.employer ?: "نامشخص", style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    busy -> "در حال خواندن نمایهٔ کارفرما…"
                                    e == null && project.employerNote != null -> project.employerNote
                                    e == null -> "این سایت نمایهٔ عمومی کارفرما ندارد"
                                    e.reviewCount == 0 -> "هنوز فریلنسر به او امتیاز نداده"
                                    else -> "از ${fa(e.reviewCount)} نظر فریلنسرها"
                                },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    e?.criteria?.forEach { (l, v) -> Bar(l, v) }
                    val facts = listOfNotNull(e?.projects, e?.finished?.let { "${fa(it)} پروژهٔ پایان‌یافته" }, e?.inProgress?.let { "${fa(it)} در حال انجام" }, e?.memberSince?.let { "عضو از $it" })
                    if (facts.isNotEmpty()) Text(PersianText.toPersianDigits(facts.joinToString(" · ")), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (e != null && e.reviewCount == 0 && (e.finished ?: 0) == 0) Dot(ChartColors.mid, "کارفرمای تازه است؛ سابقهٔ پرداخت معلوم نیست. مرحله‌بندی پرداخت را در پیشنهاد بخواهید.")
                }
            }
        }
        val reviews = employer.first?.reviews.orEmpty()
        if (reviews.isNotEmpty()) {
            item(key = "reviewsTitle") { Title("نظر فریلنسرها دربارهٔ کارفرما", fa(reviews.size)) }
            items(reviews, key = { "r" + it.by + it.date }) { r ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        Text(r.text, style = MaterialTheme.typography.bodyMedium)
                        Text(listOfNotNull(r.by, r.project, r.date).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        val comp = project.competitors
        item(key = "competitors") {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Title("رقبا", project.bids?.let { "${fa(it)} پیشنهاد" })
                    if (comp.isEmpty()) Text(
                        if (project.bids != null) "فهرست پیشنهادها فقط برای اعضای سایت نمایش داده می‌شود." else "هنوز پیشنهادی ثبت نشده؛ زود بفرستید.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) else {
                        val days = comp.mapNotNull { it.days }.sorted()
                        val rated = comp.mapNotNull { it.rating }
                        if (days.isNotEmpty()) Dot(ChartColors.info, "زمان تحویل: ${fa(days.first())} تا ${fa(days.last())} روز؛ میانه ${fa(days[days.size / 2])} روز")
                        if (rated.isNotEmpty()) Dot(ChartColors.info, "${fa(rated.size)} نفر امتیاز دارند؛ میانگین ★ ${fa1(rated.average().toFloat())}")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        comp.take(15).forEach { x -> CompetitorRow(x) }
                    }
                }
            }
        }
    }
}

/**
 * «متن پیشنهاد»: a bid written for this project from the résumé — fit, price and time against the
 * budget and the other bids, the message itself (editable), and what to ask — then sent from here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BidTab(job: JobPosting, detail: JobDetail?, listState: LazyListState, generate: Boolean, onGenerated: () -> Unit, onSend: () -> Unit) {
    val context = LocalContext.current
    val c = (context.applicationContext as CareearApp).container
    val all by c.freelance.bids.all.collectAsStateWithLifecycle()
    val record = all.firstOrNull { it.key == "${job.siteId}:${job.id}" }
    // The freelance résumé (or the one picked for this project).
    val picked = com.careear.analyzer.ui.resume.rememberPickedResume(job)
    val resume = picked?.resume
    val ai by c.aiSettings.config.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var askAgain by remember { mutableStateOf(false) }
    val canWrite = resume?.text?.isNotBlank() == true && ai.hasKey && ai.consented
    val write: () -> Unit = {
        if (detail != null && canWrite && !busy) {
            busy = true; error = null
            scope.launch {
                runCatching {
                    val employer = detail.project?.employerUrl?.let { runCatching { c.freelance.employer(it) }.getOrNull() }
                    c.freelance.writeBid(
                        FreelanceRepository.ProfileText(resume!!.text, com.careear.analyzer.data.knowledge.KnowledgePrompt.resumeLine(picked, com.careear.analyzer.data.profiles.ProfileCategory.forSite(job.siteId))),
                        job, detail, employer,
                    )
                }.onFailure { error = it.message ?: "پیشنهاد ساخته نشد" }
                busy = false
            }
        }
    }
    LaunchedEffect(generate, detail != null) { if (generate && detail != null) { onGenerated(); if (record == null) write() else askAgain = true } }

    LazyColumn(state = listState, contentPadding = PaddingValues(Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.cardGap), modifier = Modifier.fillMaxSize()) {
        if (resume != null && !busy) item { com.careear.analyzer.ui.resume.ResumePickerChip(job) }
        when {
            busy -> item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Space.xl).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.cardGap)) {
                        CircularProgressIndicator()
                        Text("در حال نوشتن پیشنهاد از روی رزومه، بودجه و پیشنهادهای رقبا…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            record == null -> item {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    EmptyState(
                        Icons.Outlined.AutoAwesome, "پیشنهاد مخصوص همین پروژه",
                        when {
                            resume?.text.isNullOrBlank() -> "اول رزومه‌تان را در «حساب کاربری» اضافه کنید؛ پیشنهاد از روی سوابق واقعی شما نوشته می‌شود."
                            !ai.hasKey || !ai.consented -> "برای نوشتن پیشنهاد، کلید هوش مصنوعی را در «حساب کاربری» وارد کنید."
                            else -> "قیمت و زمان تحویل در برابر بودجه و رقبا، متن پیشنهاد با سوابق مرتبط شما، و سؤال‌هایی که بهتر است از کارفرما بپرسید."
                        },
                    )
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    Button(onClick = write, enabled = canWrite && detail != null, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("نوشتن پیشنهاد", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
            }
            else -> {
                item(key = "assess") { Assessment(record, detail?.project) }
                item(key = "edit") { BidEditor(record, onCopy = { copy(context, record.draft.text) }, onAgain = { askAgain = true }, onSend = onSend) }
                if (record.draft.questions.isNotEmpty()) item(key = "q") {
                    AppCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Title("بپرسید")
                            record.draft.questions.forEach { Dot(ChartColors.info, it) }
                        }
                    }
                }
                item(key = "status") { StatusRow(record) }
                error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
            }
        }
    }
    if (askAgain) AlertDialog(
        onDismissRequest = { askAgain = false },
        title = { Text("پیشنهاد دوباره نوشته شود؟") },
        text = { Text("یک درخواست تازه به هوش مصنوعی می‌رود و توکن مصرف می‌کند؛ ویرایش‌های شما جای خود را به متن تازه می‌دهند.") },
        confirmButton = { TextButton(onClick = { askAgain = false; write() }) { Text("دوباره بنویس", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
        dismissButton = { TextButton(onClick = { askAgain = false }) { Text("انصراف", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Assessment(r: BidRecord, project: ProjectInfo?) {
    val d = r.draft
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                com.careear.analyzer.ui.analysis.ScoreRing(d.fit, 56.dp, 6.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text("تطابق با رزومهٔ شما", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(project?.budget?.let { "بودجه: $it" }, project?.timeLeft?.let { "مهلت: $it" }).joinToString(" · ").ifBlank { "پروژه" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            d.strengths.forEach { Dot(ChartColors.good, it) }
            d.risks.forEach { Dot(ChartColors.mid, it) }
        }
    }
}

@Composable
private fun BidEditor(r: BidRecord, onCopy: () -> Unit, onAgain: () -> Unit, onSend: () -> Unit) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val scope = rememberCoroutineScope()
    var amount by remember(r.key, r.draft.amount) { mutableStateOf(if (r.draft.amount > 0) r.draft.amount.toString() else "") }
    var days by remember(r.key, r.draft.days) { mutableStateOf(r.draft.days.toString()) }
    var text by remember(r.key, r.draft.text) { mutableStateOf(r.draft.text) }
    val save: () -> Unit = {
        scope.launch {
            c.freelance.bids.update(r.key) {
                it.copy(draft = it.draft.copy(amount = PersianText.toLatinDigits(amount).filter(Char::isDigit).toLongOrNull() ?: 0, days = PersianText.toLatinDigits(days).filter(Char::isDigit).toIntOrNull() ?: it.draft.days, text = text))
            }
        }
    }
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Title("متن پیشنهاد")
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                com.careear.analyzer.ui.common.AppTextField(
                    amount, { amount = it.filter { ch -> ch.isDigit() }; save() }, label = { Text("مبلغ (تومان)") }, singleLine = true,
                    supportingText = { Text(amount.toLongOrNull()?.takeIf { it > 0 }?.let { tomans(it) } ?: "خالی یعنی توافقی") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1.6f),
                )
                com.careear.analyzer.ui.common.AppTextField(
                    days, { days = it.filter { ch -> ch.isDigit() }; save() }, label = { Text("روز") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                )
            }
            if (r.draft.priceNote.isNotBlank()) Text(r.draft.priceNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            com.careear.analyzer.ui.common.AppTextField(text, { text = it; save() }, label = { Text("متن پیشنهاد") }, minLines = 6, modifier = Modifier.fillMaxWidth())
            // Sending is the bottom bar's one primary action; here only the two helpers, each half the width.
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("کپی متن", maxLines = 1, softWrap = false)
                }
                OutlinedButton(onClick = onAgain, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("نوشتن از نو", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusRow(r: BidRecord) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val scope = rememberCoroutineScope()
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Title("وضعیت", r.sentAt?.let { "ارسال ${PersianText.formatJalali(it)}" })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                BidStatus.entries.forEach { s ->
                    androidx.compose.material3.FilterChip(
                        selected = r.status == s,
                        onClick = { scope.launch { c.freelance.bids.update(r.key) { it.copy(status = s, sentAt = if (s != BidStatus.Draft) it.sentAt ?: System.currentTimeMillis() else it.sentAt) } } },
                        label = { Text(s.label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    )
                }
            }
            Text("وضعیت پروژه در پس‌زمینه بررسی می‌شود و اگر بسته شد یا مهلتش رو به پایان بود خبر می‌دهیم.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One competing bid: photo, name, rating and delivery time; opens the freelancer's profile. */
@Composable
private fun CompetitorRow(x: com.careear.analyzer.data.freelance.Competitor) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
            .then(if (x.profileUrl != null) Modifier.clickable(onClickLabel = "دیدن نمایهٔ ${x.name}") { com.careear.analyzer.ui.openInCustomTab(context, x.profileUrl) } else Modifier)
            .padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md),
    ) {
        com.careear.analyzer.ui.common.CompanyLogo(x.photo, x.name, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(x.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                x.rating?.let { "★ ${fa1(it)}" + (x.ratingCount?.let { n -> " از ${fa(n)} نظر" } ?: "") } ?: "هنوز امتیازی ندارد",
                style = MaterialTheme.typography.labelSmall,
                color = x.rating?.let { AppTheme.rating.forRating(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        x.days?.let {
            Column(horizontalAlignment = Alignment.End) {
                Text("${fa(it)} روز", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                x.ago?.let { a -> Text(PersianText.toPersianDigits(a), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
            }
        }
    }
}

private fun copy(context: android.content.Context, text: String) {
    context.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(android.content.ClipData.newPlainText("پیشنهاد", text))
    android.widget.Toast.makeText(context, "متن پیشنهاد کپی شد", android.widget.Toast.LENGTH_SHORT).show()
}

/**
 * Sends the bid on the site itself, inside the app: the project page opens signed in (the app's
 * WebViews share one cookie store), the site's bid form is opened and filled where it can be
 * found, and the text is on the clipboard for anything that wasn't. The user checks it and
 * presses the site's own send button; the app never sends anything by itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SendBidDialog(site: JobSite, record: BidRecord, onSent: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    LaunchedEffect(Unit) { copy(context, record.draft.text) }
    val divar = site.id == com.careear.analyzer.data.JobSites.DIVAR.id
    DisposableEffect(Unit) { onDispose { if (divar) keepSignIn(site); CookieManager.getInstance().flush(); webView?.destroy() } }
    val fill = remember(record) { if (divar) divarChatScript(record) else fillScript(record) }
    // A full-screen page in the app's own window: inside a dialog window some sites' pages (Divar's
    // chat) were never drawn, and the system bars lost their colours.
    androidx.activity.compose.BackHandler(onBack = onClose)
    com.careear.analyzer.ui.common.HideHelp()
    Surface(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("ارسال پیشنهاد در ${site.name}", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "بستن") } },
                    actions = { Button(onClick = onSent, modifier = Modifier.padding(end = Space.sm)) { Text("فرستادم", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) } },
                )
            },
        ) { padding ->
            // The site's own message box sits at the bottom of its page: keep it above the keyboard and
            // the gesture bar (this window draws edge to edge).
            Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().navigationBarsPadding().fillMaxSize()) {
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (divar)
                            "چت آگهی خودش باز می‌شود و متن پیشنهاد در جعبهٔ پیام نوشته می‌شود (کپی هم شده)؛ فقط دکمهٔ ارسالِ دیوار را بزنید و بعد «فرستادم». " +
                                "بار اول با شماره‌تان وارد دیوار شوید؛ دفعه‌های بعد وارد می‌مانید."
                        else "اگر وارد ${site.name} نیستید، اول همین‌جا وارد شوید. فرم پیشنهاد تا جای ممکن پر می‌شود و متن هم کپی شده؛ " +
                            "مبلغ ${price(record.draft.amount)}، ${fa(record.draft.days)} روز. بعد از زدن دکمهٔ ارسالِ خود سایت، «فرستادم» را بزنید.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.sm),
                    )
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            // MATCH_PARENT, not AndroidView's default WRAP_CONTENT: with a wrap-content
                            // height the WebView sets 100vh to 0 and vh-built pages (Divar's chat) vanish.
                            layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { loading = true }
                                override fun onReceivedError(view: WebView, req: android.webkit.WebResourceRequest, err: android.webkit.WebResourceError) {
                                    if (req.isForMainFrame) android.util.Log.w("SendBid", "error ${err.errorCode} ${err.description} ${req.url}")
                                }
                                override fun onPageFinished(view: WebView, url: String?) {
                                    loading = false
                                    if (divar) keepSignIn(site)
                                    view.evaluateJavascript(fill, null)
                                }
                            }
                            // Load only once laid out: a page loaded while the WebView is still 0×0 gets
                            // 100vh = 0 for good, and Divar's chat (built on vh) is then never drawn.
                            loadWhenLaidOut(record.job.url)
                            webView = this
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Keeps the user signed in to [site] across app restarts: a sign-in cookie set without an expiry
 * lives only as long as the WebView, so it is written back with one (30 days). Only cookies whose
 * names say they carry the sign-in are touched.
 */
internal fun keepSignIn(site: JobSite) {
    val manager = CookieManager.getInstance()
    val url = "https://${site.host}"
    manager.getCookie(url)?.split(";")?.map { it.trim() }
        ?.filter { c -> Regex("^(token|.*auth.*|.*session.*)$", RegexOption.IGNORE_CASE).matches(c.substringBefore("=")) && c.substringAfter("=").isNotBlank() }
        ?.forEach { c -> manager.setCookie(url, "$c; Max-Age=2592000; Path=/; Domain=.${site.host}; Secure") }
    manager.flush()
}

/**
 * Divar: opens the ad's chat and writes the bid into its message box. It never presses send; if
 * the user isn't signed in, Divar's own sign-in comes first and the chat opens after it.
 */
private fun divarChatScript(r: BidRecord): String {
    fun js(s: String) = kotlinx.serialization.json.JsonPrimitive(s).toString()
    return """
        (function () {
          if (window.__careearChat) return; window.__careearChat = true;
          var text = ${js(r.draft.text)}, clicked = false, tries = 0;
          function box() {
            var t = [].slice.call(document.querySelectorAll('textarea, [contenteditable="true"]')).filter(function (e) {
              return e.offsetParent !== null && !/جستجو/.test(e.getAttribute('placeholder') || '');
            });
            return t[t.length - 1];
          }
          function fill(e) {
            e.focus();
            if (e.tagName === 'TEXTAREA') {
              if (e.value) return true;
              Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, 'value').set.call(e, text);
              e.dispatchEvent(new Event('input', { bubbles: true }));
            } else {
              if ((e.innerText || '').trim()) return true;
              document.execCommand('insertText', false, text);
            }
            return true;
          }
          var timer = setInterval(function () {
            if (++tries > 90) { clearInterval(timer); return; }
            var e = /\/chat/.test(location.pathname) ? box() : null;
            if (e && fill(e)) { clearInterval(timer); return; }
            if (!clicked) {
              var b = document.querySelector('.start-chat-button, [class*="start-chat"]') ||
                [].slice.call(document.querySelectorAll('button')).filter(function (x) { return (x.innerText || '').trim() === 'چت'; })[0];
              if (b) { clicked = true; b.click(); }
            }
          }, 1000);
        })()
    """.trimIndent()
}

/** Opens the page's bid form and fills price, days and text where fields by those names exist. */
private fun fillScript(r: BidRecord): String {
    fun js(s: String) = kotlinx.serialization.json.JsonPrimitive(s).toString()
    return """
        (function () {
          var text = ${js(r.draft.text)}, amount = ${js(r.draft.amount.toString())}, days = ${js(r.draft.days.toString())};
          function set(el, v) {
            var proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
            Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, v);
            el.dispatchEvent(new Event('input', { bubbles: true })); el.dispatchEvent(new Event('change', { bubbles: true }));
          }
          function label(el) { return ((el.name || '') + ' ' + (el.placeholder || '') + ' ' + (el.getAttribute('aria-label') || '') + ' ' + ((el.closest('label, div') || {}).innerText || '').slice(0, 80)); }
          function tryFill() {
            var done = false;
            document.querySelectorAll('textarea').forEach(function (t) { if (!t.value) { set(t, text); done = true; } });
            document.querySelectorAll('input').forEach(function (i) {
              if (i.type === 'hidden' || i.type === 'password' || i.value) return;
              var l = label(i);
              if (/مبلغ|قیمت|price|amount|بودجه/i.test(l)) { set(i, amount); done = true; }
              else if (/روز|زمان|مدت|day|duration/i.test(l)) { set(i, days); done = true; }
            });
            return done;
          }
          if (tryFill()) return;
          var b = [].slice.call(document.querySelectorAll('button, a')).filter(function (e) { return /ارسال پیشنهاد|ثبت پیشنهاد/.test(e.innerText || ''); })[0];
          if (b) { b.click(); setTimeout(tryFill, 1500); setTimeout(tryFill, 3500); }
        })()
    """.trimIndent()
}
