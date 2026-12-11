package com.careear.analyzer.ui.analysis

import androidx.compose.foundation.background
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.data.model.overallScore
import com.careear.analyzer.data.model.companyScore
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.data.model.JobAnalysis
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.SavedAnalysis
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.ai.AiConsentDialog
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.ui.common.EmptyState

private val contentDir = TextDirection.Content

/** Analyses tab: every ad the user analysed, newest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysesScreen(onOpen: (JobPosting) -> Unit, vm: AnalysesViewModel = viewModel(factory = AppViewModels.Factory)) {
    val all by vm.all.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text("تحلیل‌ها", fontWeight = FontWeight.Bold) }) }) { padding ->
        if (all.isEmpty()) EmptyState(
            icon = AppIcons.Analytics,
            title = "هنوز تحلیلی نکرده‌اید",
            body = "در صفحهٔ هر آگهی دکمهٔ «تحلیل» را بزنید تا تطابق رزومه‌تان با آن آگهی و تجربهٔ کارکنان آن شرکت بررسی شود.",
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) else LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(all, key = { it.key }) { a -> AnalysisRow(a) { onOpen(a.job) } }
        }
    }
}

@Composable
private fun AnalysisRow(a: SavedAnalysis, onClick: () -> Unit) = OutlinedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
    val b = a.analysis.breakdown
    val parts = b?.let {
        listOf(
            Slice("مهارت", it.skills, PartColors.skills),
            Slice("تجربه", it.experience, PartColors.experience),
            Slice("سطح", it.seniority, PartColors.seniority),
            Slice("حوزه", it.domain, PartColors.domain),
        ) + listOfNotNull(a.analysis.companyScore?.let { c -> Slice("شرکت", c, PartColors.company) })
    }
    val overall = a.analysis.overallScore
    // In RTL: logo at the start (right), details, then the chart at the end (left).
    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        CompanyLogo(a.job.logoUrl, a.job.company, size = 44.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(a.job.title, style = MaterialTheme.typography.titleSmall.copy(textDirection = contentDir), maxLines = 2)
            a.job.company?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(
                "برای «\u2068${a.targetRole}\u2069» · ${PersianText.formatJalali(a.createdAt)}",
                style = MaterialTheme.typography.labelSmall.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Rtl),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            parts?.let { PartsLegend(it) }
        }
        if (parts != null) SegmentRing(parts, 64.dp, 7.dp) {
            Text("${fa(overall)}٪", color = ChartColors.forScore(overall), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        } else ScoreRing(overall, 64.dp, 7.dp)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
/** «● مهارت ۸۰  ● تجربه ۶۰ …» in the parts' colors. */
@Composable
private fun PartsLegend(parts: List<Slice>) = androidx.compose.foundation.layout.FlowRow(
    Modifier.padding(top = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    parts.forEach { p ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(7.dp).background(p.color, androidx.compose.foundation.shape.CircleShape))
            Text("${p.label} ${fa(p.value)}", style = MaterialTheme.typography.labelSmall, color = p.color, fontWeight = FontWeight.Bold)
        }
    }
}

/** One ad's analysis: run it, or show the saved report. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobAnalysisScreen(
    onBack: () -> Unit,
    onOpenResume: () -> Unit,
    onOpenAiSettings: () -> Unit,
    vm: JobAnalysisViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val saved by vm.saved.collectAsStateWithLifecycle()
    val step by vm.step.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val resume by vm.resume.collectAsStateWithLifecycle()
    val ai by vm.aiConfig.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    var askConsent by remember { mutableStateOf(false) }
    var askRerun by remember { mutableStateOf(false) }
    val start = { if (ai.consented) vm.run() else askConsent = true }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("تحلیل آگهی", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "بازگشت") } },
            actions = {
                if (saved != null && step == null && resume?.profile != null) IconButton(onClick = { askRerun = true }) { Icon(Icons.Filled.Refresh, "تحلیل دوباره") }
            },
        )
    }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column {
                Text(vm.job.title, style = MaterialTheme.typography.titleMedium.copy(textDirection = contentDir))
                vm.job.company?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            val s = step
            when {
                s != null -> Progress(s, progress)
                resume == null -> Need("برای تحلیل، اول رزومه‌تان را اضافه کنید.", "رزومهٔ من", onOpenResume)
                resume?.profile == null -> Need("از روی رزومه هنوز پروفایل ساخته نشده.", "ساخت پروفایل", onOpenResume)
                !ai.hasKey -> Need("کلید سرویس هوش مصنوعی وارد نشده.", "تنظیمات هوش مصنوعی", onOpenAiSettings)
                saved == null -> Need(
                    "تطابق رزومه با این آگهی و تجربهٔ کارکنان این شرکت برای «${resume?.profile?.targetRole.orEmpty()}» بررسی می‌شود.",
                    "شروع تحلیل", start,
                )
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            saved?.let { if (s == null) Report(it) }
        }
    }

    if (askRerun) AlertDialog(
        onDismissRequest = { askRerun = false },
        title = { Text("تحلیل دوباره؟") },
        text = { Text("این تحلیل روی گوشی ذخیره است. تحلیل دوباره یک درخواست تازه به هوش مصنوعی می‌فرستد و دوباره توکن مصرف می‌کند؛ برای وقتی خوب است که رزومه یا پروفایل را عوض کرده‌اید.") },
        confirmButton = { TextButton(onClick = { askRerun = false; start() }) { Text("تحلیل دوباره") } },
        dismissButton = { TextButton(onClick = { askRerun = false }) { Text("انصراف") } },
    )

    if (askConsent) AiConsentDialog(ai.host, onAgree = { askConsent = false; vm.agreeToAi(); vm.run() }, onDismiss = { askConsent = false })
}

@Composable
private fun Need(text: String, action: String, onAction: () -> Unit) = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text)
        Button(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun Progress(step: AnalysisStep, received: Int?) = Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    CircularProgressIndicator()
    Spacer(Modifier.height(12.dp))
    Text(
        when (step) {
            AnalysisStep.ReadingAd -> "در حال خواندن آگهی…"
            AnalysisStep.ReadingReviews -> "در حال خواندن تجربهٔ کارکنان…"
            AnalysisStep.Thinking -> received?.takeIf { it > 0 }?.let { "در حال دریافت تحلیل… ${fa(it)} نویسه" }
                ?: "در انتظار پاسخ هوش مصنوعی…"
        },
    )
}

@Composable
private fun Report(saved: SavedAnalysis) {
    val a = saved.analysis
    val c = a.company
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ScoreRing(a.overallScore, 112.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("امتیاز کلی", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    a.companyScore?.let { cs ->
                        Text(
                            "تطابق رزومه ${fa(a.score)}٪ · اعتبار شرکت ${fa(cs)}٪ از روی تجربه‌های کارکنان",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (cs < 40) ChartColors.bad else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(a.verdict, style = MaterialTheme.typography.bodyLarge.copy(textDirection = contentDir))
                    Text(
                        "برای «\u2068${saved.targetRole}\u2069» · ${PersianText.formatJalali(saved.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        a.breakdown?.let { b ->
            Panel("ریز امتیاز") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Aspect("مهارت‌ها", b.skills)
                    Aspect("سابقه", b.experience)
                    Aspect("سطح", b.seniority)
                    Aspect("حوزهٔ کاری", b.domain)
                    a.companyScore?.let { Aspect("شرکت", it) }
                }
            }
        }

        if (a.requirements.isNotEmpty()) Panel("نیازمندی‌های آگهی") {
            val met = a.requirements.count { it.status.equals("met", true) }
            val partial = a.requirements.count { it.status.equals("partial", true) }
            val missing = a.requirements.size - met - partial
            DonutWithLegend(
                listOf(
                    Slice("دارید", met, ChartColors.good),
                    Slice("تا حدی", partial, ChartColors.mid),
                    Slice("ندارید", missing, ChartColors.bad),
                ),
                centerValue = "${fa(met)} از ${fa(a.requirements.size)}",
                centerLabel = "برآورده",
            )
            Divider()
            a.requirements.forEach { RequirementRow(it) }
        }

        if (a.strengths.isNotEmpty() || a.gaps.isNotEmpty()) Panel("نقاط قوت و کمبودها") {
            DonutWithLegend(
                listOf(Slice("نقطهٔ قوت", a.strengths.size, ChartColors.good), Slice("کمبود", a.gaps.size, ChartColors.bad)),
                centerValue = fa(a.strengths.size + a.gaps.size),
                centerLabel = "مورد",
            )
            Divider()
            BulletList("نقاط قوت", a.strengths, ChartColors.good)
            BulletList("کمبودها", a.gaps, ChartColors.bad)
        }

        if (a.resumeTips.isNotEmpty()) Panel("پیشنهاد برای رزومه") { BulletList(null, a.resumeTips, ChartColors.info) }

        Panel("دربارهٔ شرکت") {
            if (c.totalReviews == 0) {
                Text("تجربه‌ای از کارکنان این شرکت پیدا نشد.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val sentiment = c.sentiment?.takeIf { it.total > 0 }
                if (sentiment != null) DonutWithLegend(
                    listOf(
                        Slice("مثبت", sentiment.positive, ChartColors.good),
                        Slice("بینابین", sentiment.neutral, ChartColors.neutral),
                        Slice("منفی", sentiment.negative, ChartColors.bad),
                    ),
                    centerValue = fa(sentiment.total),
                    centerLabel = "تجربه",
                )
                DonutWithLegend(
                    listOf(
                        Slice("دربارهٔ «${saved.targetRole}»", c.relevantReviews, ChartColors.info),
                        Slice("بخش‌های دیگر", c.totalReviews - c.relevantReviews, ChartColors.neutral),
                    ),
                    centerValue = fa(c.totalReviews),
                    centerLabel = "خوانده‌شده",
                )
                Divider()
            }
            // With no reviews the model only restates that none were found.
            if (c.totalReviews > 0) Para(null, c.summary)
            Para("برای «${saved.targetRole}»", c.forTargetRole)
            Para("حقوق", c.salary)
            Para("مصاحبه", c.interview)
        }

        if (c.redFlags.isNotEmpty()) Panel("هشدارها") { BulletList(null, c.redFlags, ChartColors.bad) }
        if (saved.reviews.isNotEmpty()) Panel("تجربه‌هایی که خوانده شد") {
            saved.reviews.forEachIndexed { i, r ->
                if (i > 0) Divider()
                ReviewRefRow(r)
            }
        }
        if (a.interviewQuestions.isNotEmpty()) Panel("سؤال‌های احتمالی مصاحبه") { BulletList(null, a.interviewQuestions, ChartColors.info) }

        if (saved.promptTokens + saved.completionTokens > 0) Text(
            "ذخیره‌شده روی گوشی؛ باز کردن دوباره هزینه ندارد. مصرف: ${fa(saved.promptTokens)} توکن ورودی + ${fa(saved.completionTokens)} توکن خروجی",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "این تحلیل را مدل هوش مصنوعی از روی رزومه، آگهی و تجربه‌های کارکنان نوشته و ممکن است خطا داشته باشد.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One review the analysis read: where it's from, its gist, and a link to it. */
@Composable
private fun ReviewRefRow(r: com.careear.analyzer.data.model.ReviewRef) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val source = when (r.sourceId) { "tajrobewiki" -> "ویکی‌تجربه"; "tajrobe-github" -> "تجربه‌های کاری"; else -> r.sourceId }
    Column(
        Modifier.fillMaxWidth().clickable(enabled = r.url != null) { r.url?.let { com.careear.analyzer.ui.openInCustomTab(context, it) } },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                source, color = ChartColors.info, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(ChartColors.info.copy(alpha = 0.12f), androidx.compose.foundation.shape.RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
            r.rating?.let {
                val color = if (it >= 4) ChartColors.good else if (it >= 3) ChartColors.mid else ChartColors.bad
                Text("★ ${fa(it.toInt())}", color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            if (r.aboutTarget) Text("مرتبط با نقش شما", color = ChartColors.good, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.weight(1f))
            r.dateText?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        (r.title ?: r.position)?.let { Text(it, style = MaterialTheme.typography.titleSmall.copy(textDirection = contentDir), maxLines = 1) }
        Text(r.snippet, style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
        if (r.url != null) Text("دیدن در $source ←", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Panel(title: String? = null, content: @Composable () -> Unit) = OutlinedCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        title?.let { Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        content()
    }
}

@Composable
private fun Aspect(label: String, score: Int) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    ScoreRing(score, 64.dp, 7.dp)
    Spacer(Modifier.height(6.dp))
    Text(label, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun BulletList(title: String?, items: List<String>, color: Color) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        title?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = color) }
        items.forEach {
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 8.dp, end = 10.dp).size(6.dp).background(color, CircleShape))
                Text(it, style = MaterialTheme.typography.bodyMedium.copy(textDirection = contentDir))
            }
        }
    }
}

@Composable
private fun Para(label: String?, text: String) {
    if (text.isBlank()) return
    Column {
        label?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
        Text(text, style = MaterialTheme.typography.bodyMedium.copy(textDirection = contentDir))
    }
}

@Composable
private fun RequirementRow(r: JobAnalysis.Requirement) {
    val (mark, color) = when (r.status.lowercase()) {
        "met" -> "✓" to MaterialTheme.colorScheme.primary
        "partial" -> "~" to Color(0xFFB26A00)
        else -> "✗" to MaterialTheme.colorScheme.error
    }
    Row(verticalAlignment = Alignment.Top) {
        Text(mark, color = color, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 10.dp, top = 1.dp))
        Column {
            Text(r.item, style = MaterialTheme.typography.bodyMedium.copy(textDirection = contentDir), fontWeight = FontWeight.Medium)
            if (r.evidence.isNotBlank()) Text(
                r.evidence,
                style = MaterialTheme.typography.bodySmall.copy(textDirection = contentDir),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun fa(n: Int) = PersianText.toPersianDigits(n.toString())
