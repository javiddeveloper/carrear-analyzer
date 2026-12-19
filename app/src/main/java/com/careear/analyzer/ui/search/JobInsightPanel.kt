package com.careear.analyzer.ui.search

import com.careear.analyzer.ui.theme.Space
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.applications.Stage
import com.careear.analyzer.data.company.CompanyHit
import com.careear.analyzer.data.insights.AdSignals
import com.careear.analyzer.data.insights.CompanyInsights
import com.careear.analyzer.data.insights.JobInsight
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.analysis.ChartColors
import com.careear.analyzer.ui.applications.color
import com.careear.analyzer.ui.openInCustomTab
import com.careear.analyzer.data.shelf.key
import com.careear.analyzer.ui.theme.AppTheme
import com.careear.analyzer.ui.theme.forRating

/** Opens a company's page in the app; provided once at the top so every ad card can use it. */
val LocalOpenCompany = staticCompositionLocalOf<(CompanyHit) -> Unit> { {} }

/** Opens the résumés page, from anywhere a missing résumé stops something. */
val LocalOpenResume = staticCompositionLocalOf<() -> Unit> { {} }

/** Opens the AI service page, from anywhere a missing AI key stops something. */
val LocalOpenAi = staticCompositionLocalOf<() -> Unit> { {} }

private fun fa(n: Number) = PersianText.toPersianDigits(n.toString())
private fun fa1(f: Float) = PersianText.toPersianDigits("%.1f".format(java.util.Locale.US, f))
private fun millions(f: Float) = PersianText.toPersianDigits(if (f >= 10 || f % 1f == 0f) f.toInt().toString() else "%.1f".format(java.util.Locale.US, f))

/**
 * The bottom line of an ad card: up to three signals worth seeing before opening the ad (your
 * application, résumé fit, how the employer answers), and the toggle that opens the rest.
 * Only what is already on the phone, so long lists stay fast.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JobInsightStrip(job: JobPosting, expanded: Boolean, onToggle: () -> Unit) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val apps by c.applicationStore.all.collectAsStateWithLifecycle()
    val analyses by c.analysisStore.all.collectAsStateWithLifecycle()
    val local by produceState<JobInsight?>(null, job.key, apps, analyses) { value = c.jobInsights.local(job) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).clip(MaterialTheme.shapes.small)
            .clickable(role = Role.Button, onClickLabel = if (expanded) "بستن جزئیات" else "نمایش جزئیات", onClick = onToggle)
            .padding(start = Space.md, end = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        val l = local
        val badges = buildList {
            l?.application?.let { add(it.stage.label to it.stage.color()) }
            l?.fit?.let { add("تطابق ${fa(it)}٪" to ChartColors.forScore(it)) }
            l?.company?.responseLabel?.let { label -> add(label to responseColor(l.company.responseScore)) }
            if (l?.application == null && (l?.otherApplications?.size ?: 0) > 0) add("${fa(l!!.otherApplications.size)} رزومه به این شرکت" to ChartColors.info)
        }.take(3)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
            if (badges.isEmpty()) Text(
                "پاسخ‌گویی شرکت، حقوق بازار و…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            ) else badges.forEach { (t, col) -> SignalBadge(t, col) }
        }
        Icon(
            Icons.Outlined.ExpandMore, null,
            Modifier.size(24.dp).rotate(rotation),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The expanded part of an ad card: your history with the ad, the employer, and the market. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JobInsightPanel(job: JobPosting, visible: Boolean) {
    AnimatedVisibility(visible, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val context = LocalContext.current
        val c = (context.applicationContext as CareearApp).container
        val openCompany = LocalOpenCompany.current
        val apps by c.applicationStore.all.collectAsStateWithLifecycle()
        val insight by produceState<JobInsight?>(null, job.key, apps) {
            value = c.jobInsights.local(job)
            value = c.jobInsights.full(job)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.md).padding(bottom = Space.md), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            val i = insight
            if (i == null) {
                Text("در حال جمع کردن داده‌ها…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            MineBlock(i)
            EmployerBlock(i.company, i.companyLoading, hasCompany = !job.company.isNullOrBlank())
            i.signals?.let { MarketBlock(it) }
            val company = i.company
            if (company != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                AssistChip(
                    onClick = { openCompany(company.hit) },
                    label = { Text("صفحهٔ شرکت", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Outlined.Apartment, null, Modifier.size(AssistChipDefaults.IconSize)) },
                )
                company.careersUrl?.let { url ->
                    AssistChip(
                        onClick = { openInCustomTab(context, url) },
                        label = { Text("همکاری با ما در سایت شرکت", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(AssistChipDefaults.IconSize)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MineBlock(i: JobInsight) {
    val a = i.application
    if (a == null && i.fit == null && i.otherApplications.isEmpty()) return
    Block("رزومهٔ شما") {
        if (a != null) Line(
            dot = a.stage.color(),
            text = buildString {
                append(a.status.ifBlank { a.stage.label })
                a.appliedAt?.let { append(" · ارسال $it") }
                if (a.seenAt != null) append(" · کارفرما دید ${a.seenAt}")
                else if (a.stage == Stage.Sent) append(" · هنوز دیده نشده")
            },
        )
        i.fit?.let { Line(ChartColors.forScore(it), "تطابق با رزومه ${fa(it)}٪ (از تحلیل)") }
        if (i.otherApplications.isNotEmpty()) Line(
            ChartColors.info,
            "${fa(i.otherApplications.size)} رزومهٔ دیگر به این شرکت: " +
                i.otherApplications.take(2).joinToString("، ") { "${it.title} (${it.stage.label})" },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmployerBlock(c: CompanyInsights?, loading: Boolean, hasCompany: Boolean) {
    if (!hasCompany) return
    Block("کارفرما", trailing = c?.rank?.let { "رتبهٔ ${fa(it)} جاب‌ویژن" }) {
        when {
            loading && c == null -> Text("در حال خواندن نمایهٔ شرکت در جاب‌ویژن…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            c == null -> Text("این شرکت در جاب‌ویژن پیدا نشد؛ امتیاز پاسخ‌گویی برایش نیست.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Meter("جواب به رزومه", c.responseScore, Modifier.weight(1f), color = responseColor(c.responseScore))
                    Meter("پیگیری مصاحبه", c.interviewScore, Modifier.weight(1f))
                    Meter(if (c.reviewCount > 0) "کارکنان (${fa(c.reviewCount)})" else "کارکنان", c.reviewScore, Modifier.weight(1f))
                }
                val facts = listOfNotNull(
                    c.founded?.let { y -> "تأسیس ${fa(y)}" + (c.age()?.let { " (${fa(it)} سال)" } ?: "") },
                    c.size?.let { "${PersianText.toPersianDigits(it)}" },
                    c.ownership ?: if (c.governmental) "دولتی" else null,
                    c.industry,
                )
                if (facts.isNotEmpty()) Text(
                    facts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (c.rejectFeedbackScore != null && c.rejectFeedbackScore < 2.5f)
                    Line(ChartColors.mid, "به ردشده‌ها معمولاً خبر نمی‌دهد")
                c.age()?.takeIf { it < 2 }?.let { Line(ChartColors.mid, "شرکت تازه‌تأسیس است") }
            }
        }
    }
}

@Composable
private fun MarketBlock(s: AdSignals) {
    val lines = buildList<Pair<Color, String>> {
        s.salary?.let { (lo, hi) ->
            val range = if (lo == hi) millions(lo) else "${millions(lo)} تا ${millions(hi)}"
            val vs = s.salaryVsMarket
            add(
                (if (vs == null) ChartColors.neutral else if (vs >= 10) ChartColors.good else if (vs <= -10) ChartColors.bad else ChartColors.info) to
                    "حقوق $range میلیون" + (vs?.let { v ->
                        " · " + when {
                            v >= 5 -> "${fa(v)}٪ بالاتر از"
                            v <= -5 -> "${fa(-v)}٪ پایین‌تر از"
                            else -> "هم‌اندازهٔ"
                        } + " میانهٔ ${fa(s.marketCount)} آگهی مشابه"
                    } ?: ""),
            )
        } ?: s.marketMedian?.let { add(ChartColors.info to "حقوق نیامده؛ میانهٔ ${fa(s.marketCount)} آگهی مشابه ${millions(it)} میلیون") }
        s.daysOpen?.let { d ->
            add((if (d > 30) ChartColors.mid else ChartColors.neutral) to if (d <= 1) "همین امروز منتشر شده" else "${fa(d)} روز است باز است")
        }
        if (s.reposts >= 1) add(
            (if (s.reposts >= 2) ChartColors.mid else ChartColors.neutral) to
                "این عنوان را ${fa(s.reposts + 1)} بار آگهی کرده" + if (s.reposts >= 2) "؛ شاید جابه‌جایی نیرو زیاد است" else "",
        )
        if (s.companyAds90 >= 5) add(ChartColors.info to "${fa(s.companyAds90)} آگهی از این شرکت در ۹۰ روز گذشته")
    }
    if (lines.isEmpty()) return
    Block("بازار", trailing = "از آگهی‌هایی که دیده‌اید") { lines.forEach { (col, t) -> Line(col, t) } }
}

@Composable
private fun Block(title: String, trailing: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            trailing?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
        }
        content()
    }
}

@Composable
private fun Line(dot: Color, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        Box(Modifier.padding(top = Space.sm).size(8.dp).background(dot, CircleShape))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

/** A score out of 5 as a number over a short bar; «–» when there aren't enough answers. */
@Composable
private fun Meter(label: String, score: Float?, modifier: Modifier = Modifier, color: Color? = null) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.small, modifier = modifier) {
        Column(Modifier.padding(horizontal = Space.sm, vertical = Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                score?.let { fa1(it) } ?: "–",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                color = score?.let { color ?: AppTheme.rating.forRating(it) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                if (score != null) Box(Modifier.fillMaxWidth((score / 5f).coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(color ?: AppTheme.rating.forRating(score)))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SignalBadge(text: String, tone: Color) {
    Row(
        Modifier.clip(CircleShape).background(tone.copy(alpha = 0.14f)).padding(horizontal = Space.sm, vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Box(Modifier.size(6.dp).background(tone, CircleShape))
        Text(text, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, color = MaterialTheme.colorScheme.onSurface)
    }
}

internal fun responseColor(score: Float?): Color = when {
    score == null -> ChartColors.neutral
    score >= 4.2f -> ChartColors.good
    score >= 3.4f -> ChartColors.info
    score >= 2.5f -> ChartColors.mid
    else -> ChartColors.bad
}

/**
 * The employer in full, for the company page, the ad's company tab and the analysis:
 * how it answers applicants, what employees score it on, who it is, and where to check it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EmployerCard(
    c: CompanyInsights?,
    loading: Boolean,
    companyName: String,
    modifier: Modifier = Modifier,
    onOpenCompany: ((CompanyHit) -> Unit)? = null,
) {
    val context = LocalContext.current
    com.careear.analyzer.ui.common.AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("اعتبار و پاسخ‌گویی", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                c?.rank?.let { Text("رتبهٔ ${fa(it)} در جاب‌ویژن", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            when {
                c == null && loading -> Text("در حال خواندن نمایهٔ شرکت در جاب‌ویژن…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                c == null -> Text("این شرکت در جاب‌ویژن پیدا نشد؛ امتیاز پاسخ‌گویی و مشخصاتش در دسترس نیست.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Meter("جواب به رزومه", c.responseScore, Modifier.weight(1f), color = responseColor(c.responseScore))
                        Meter(if (c.interviewCount > 0) "مصاحبه (${fa(c.interviewCount)})" else "پیگیری مصاحبه", c.interviewScore, Modifier.weight(1f))
                        Meter("خبر به ردشده‌ها", c.rejectFeedbackScore, Modifier.weight(1f))
                    }
                    c.responseLabel?.let { Line(responseColor(c.responseScore), "$it: ${responseHint(c.responseScore!!)}") }
                    val parts = listOf(
                        "حقوق و مزایا" to c.pay, "تعادل کار و زندگی" to c.balance, "فرهنگ سازمانی" to c.culture,
                        "فرصت پیشرفت" to c.growth, "یادگیری" to c.learning, "مدیریت ارشد" to c.management,
                    ).filter { it.second != null }
                    if (parts.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text(
                            "نظر کارکنان" + if (c.reviewCount > 0) " (${fa(c.reviewCount)} نفر، ★ ${c.reviewScore?.let(::fa1) ?: "–"})" else "",
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium,
                        )
                        parts.forEach { (label, v) -> ScoreBar(label, v!!) }
                    }
                    val facts = listOfNotNull(
                        c.founded?.let { "تأسیس" to (fa(it) + (c.age()?.let { a -> " · ${fa(a)} سال" } ?: "")) },
                        c.size?.let { "اندازه" to PersianText.toPersianDigits(it) },
                        (c.ownership ?: if (c.governmental) "دولتی" else null)?.let { "مالکیت" to it },
                        c.industry?.let { "صنعت" to it },
                        c.city?.let { "شهر" to it },
                        ("آگهی‌ها" to "${fa(c.activeJobs)} باز از ${fa(c.totalJobs)}").takeIf { c.totalJobs > 0 },
                    )
                    if (facts.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        facts.forEach { (k, v) ->
                            Row {
                                Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = Space.sm).fillMaxWidth(0.28f))
                                Text(v, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            // Official registers open in a sheet inside the app, read from their own APIs.
            var records by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<com.careear.analyzer.data.records.RecordKind?>(null) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                if (c != null && onOpenCompany != null) AssistChip(
                    onClick = { onOpenCompany(c.hit) }, label = { Text("صفحهٔ شرکت", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Outlined.Apartment, null, Modifier.size(AssistChipDefaults.IconSize)) },
                )
                c?.careersUrl?.let { url ->
                    AssistChip(onClick = { openInCustomTab(context, url) }, label = { Text("همکاری با ما", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Outlined.Work, null, Modifier.size(AssistChipDefaults.IconSize)) })
                }
                c?.website?.takeIf { c.careersUrl == null }?.let { url ->
                    AssistChip(onClick = { openInCustomTab(context, url) }, label = { Text("سایت شرکت", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(AssistChipDefaults.IconSize)) })
                }
                AssistChip(onClick = { records = com.careear.analyzer.data.records.RecordKind.Gazette }, label = { Text("روزنامهٔ رسمی", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Outlined.Gavel, null, Modifier.size(AssistChipDefaults.IconSize)) })
                AssistChip(onClick = { records = com.careear.analyzer.data.records.RecordKind.Codal }, label = { Text("کدال", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Outlined.AccountBalance, null, Modifier.size(AssistChipDefaults.IconSize)) })
            }
            records?.let { k -> com.careear.analyzer.ui.records.RecordsSheet(k, companyName, onDismiss = { records = null }) }
        }
    }
}

private fun responseHint(score: Float) = when {
    score >= 4.2f -> "وضعیت بیشتر رزومه‌ها را زود عوض می‌کند"
    score >= 3.4f -> "بیشتر رزومه‌ها را بررسی می‌کند"
    score >= 2.5f -> "خیلی از رزومه‌ها بی‌جواب می‌مانند"
    else -> "بیشتر رزومه‌ها بی‌جواب می‌مانند"
}

@Composable
private fun ScoreBar(label: String, score: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(0.34f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth((score / 5f).coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(AppTheme.rating.forRating(score)))
        }
        Text(fa1(score), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Insights of a company by name, loading once. */
@Composable
internal fun rememberCompanyInsights(name: String?): Pair<CompanyInsights?, Boolean> {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val state by produceState<Pair<CompanyInsights?, Boolean>>(null to !name.isNullOrBlank(), name) {
        value = (name?.takeIf { it.isNotBlank() }?.let { runCatching { c.insights.forCompanyName(it) }.getOrNull() }) to false
    }
    return state
}

@Composable
internal fun rememberCompanyInsights(hit: CompanyHit): Pair<CompanyInsights?, Boolean> {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val state by produceState<Pair<CompanyInsights?, Boolean>>(null to true, hit) {
        value = runCatching { c.insights.forHit(hit) }.getOrNull() to false
    }
    return state
}
