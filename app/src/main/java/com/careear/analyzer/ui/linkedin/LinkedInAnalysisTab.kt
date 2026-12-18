package com.careear.analyzer.ui.linkedin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.careear.analyzer.CareearApp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.careear.analyzer.data.linkedin.AnalyzedMember
import com.careear.analyzer.data.linkedin.ConnectContext
import com.careear.analyzer.data.linkedin.LinkedInCompany
import com.careear.analyzer.data.linkedin.LinkedInInsights
import com.careear.analyzer.data.linkedin.LinkedInPerson
import com.careear.analyzer.data.linkedin.LinkedInTeamReport
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.analysis.ChartColors
import com.careear.analyzer.ui.analysis.ScoreRing
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.theme.Space

/**
 * Renders the «لینکدین» tab inside the main analysis report ([com.careear.analyzer.ui.analysis.ReportTabs]).
 */
@Composable
fun LinkedInReportTabContent(report: LinkedInTeamReport, jobTitle: String) {
    val context = LocalContext.current
    val li = (context.applicationContext as CareearApp).container.linkedIn
    val openPerson = LocalOpenLinkedInPerson.current
    val company = if (report.companyUrl.isNotBlank()) LinkedInCompany(report.companyName, report.companyUrl) else null
    val insights by produceState<LinkedInInsights?>(null, report.companyUrl) {
        value = company?.let { li.cachedInsights(it) }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        ProfessionalismCard(report)
        if (company != null) {
            GrowthAndHiresCard(report, insights, company, jobTitle)
        } else if (report.growthSummary.isNotBlank() || report.recentHiresSummary.isNotBlank()) {
            GrowthAndHiresCard(report, insights, LinkedInCompany(report.companyName, ""), jobTitle)
        }
        TenureCard(report)
        if (report.cultureSummary.isNotBlank() || report.cultureTraits.isNotEmpty()) {
            CultureCard(report)
        }
        if (report.members.isNotEmpty()) {
            MembersCard(report.members, companyName = report.companyName, jobTitle = jobTitle, onOpenPerson = openPerson)
        }
        if (report.greenFlags.isNotEmpty() || report.redFlags.isNotEmpty()) {
            FlagsCard(report.greenFlags, report.redFlags)
        }
    }
}

/**
 * Renders the dedicated «تحلیل لینکدین» tab items inside [LinkedInCompanyTab]'s LazyColumn.
 */
internal fun LazyListScope.linkedInAnalysisItems(
    company: LinkedInCompany,
    jobTitle: String,
    role: String,
    signedIn: Boolean,
    hasAiKey: Boolean,
    insights: LinkedInInsights?,
    report: LinkedInTeamReport?,
    busy: Boolean,
    progress: String?,
    error: String?,
    onLogin: () -> Unit,
    onRun: () -> Unit,
    onCancel: () -> Unit,
    onOpenPerson: (LinkedInPerson, ConnectContext) -> Unit,
) {
    if (!signedIn) {
        item(key = "li_an_login") {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary)
                        Text("ورود به لینکدین لازم است", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "برای تحلیل روند رشد شرکت، پروفایل هم‌گروهی‌ها و کامنت‌هایشان باید یک بار داخل اپ وارد لینکدین شوید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onLogin, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("ورود به لینکدین")
                    }
                }
            }
        }
        return
    }

    if (busy) {
        item(key = "li_an_busy") {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                            Text("در حال تحلیل لینکدین شرکت…", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                progress ?: "در حال جمع‌آوری اطلاعات از لینکدین…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    OutlinedButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) {
                        Text("لغو")
                    }
                }
            }
        }
    }

    if (error != null) {
        item(key = "li_an_error") {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(enabled = !busy, onClick = onRun) { Text("تلاش دوباره") }
                }
            }
        }
    }

    if (report == null && !busy) {
        item(key = "li_an_start") {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    Text("تحلیل هوشمند تیم و شرکت در لینکدین", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "با بررسی صفحهٔ شرکت، نمودار رشد نیرو، افراد تازه‌استخدام‌شده، سابقه و ماندگاری هم‌گروهی‌های فعلی و قبلی (نقش «${role.ifBlank { jobTitle }}») و کامنت‌هایشان، یک گزارش یک‌جا می‌سازد:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        BulletLine("روند رشد و استخدام شرکت و افراد تازه‌استخدام‌شده", MaterialTheme.colorScheme.primary)
                        BulletLine("میانگین سال‌های سابقهٔ هم‌گروهی‌ها و مدت ماندگاری‌شان در این شرکت", MaterialTheme.colorScheme.primary)
                        BulletLine("روحیات، دغدغه‌ها و فضای تیم از روی کامنت‌ها و فعالیت‌ها", MaterialTheme.colorScheme.primary)
                        BulletLine("ارزیابی سطح حرفه‌ای بودن تیم و نقاط قوت/هشدارها", MaterialTheme.colorScheme.primary)
                    }
                    if (!hasAiKey) {
                        Text(
                            "برای این بخش باید کلید هوش مصنوعی در تنظیمات پروفایل وارد شده باشد.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(
                        enabled = hasAiKey,
                        onClick = onRun,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(Space.sm))
                        Text("شروع تحلیل لینکدین")
                    }
                }
            }
        }
        return
    }

    if (report != null) {
        // 1. Overall & Professionalism card
        item(key = "li_an_prof") { ProfessionalismCard(report) }

        // 2. Growth, hiring & clickable recent hires
        item(key = "li_an_growth") { GrowthAndHiresCard(report, insights, company, jobTitle) }

        // 3. Experience & tenure stats
        item(key = "li_an_tenure") { TenureCard(report) }

        // 4. Culture & mood from comments
        if (report.cultureSummary.isNotBlank() || report.cultureTraits.isNotEmpty()) {
            item(key = "li_an_culture") { CultureCard(report) }
        }

        // 5. Sampled teammates (clickable -> opens LinkedInPersonScreen)
        if (report.members.isNotEmpty()) {
            item(key = "li_an_members") {
                MembersCard(report.members, companyName = report.companyName, jobTitle = jobTitle, onOpenPerson = onOpenPerson)
            }
        }

        // 6. Green & Red flags
        if (report.greenFlags.isNotEmpty() || report.redFlags.isNotEmpty()) {
            item(key = "li_an_flags") { FlagsCard(report.greenFlags, report.redFlags) }
        }

        // Footer: date + rerun button
        item(key = "li_an_footer") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(
                    "ذخیره‌شده در ${PersianText.formatJalali(report.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(enabled = !busy && hasAiKey, onClick = onRun, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Outlined.Refresh, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(Space.xs))
                    Text("تحلیل دوباره")
                }
            }
        }
    }
}

@Composable
private fun ProfessionalismCard(r: LinkedInTeamReport) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
            ScoreRing(r.professionalismScore, 88.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text("سطح حرفه‌ای بودن تیم", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (r.professionalismLevel.isNotBlank()) {
                    Text(r.professionalismLevel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                val sampleLine = buildList {
                    if (r.stats.sampledCurrent > 0) add("${fa(r.stats.sampledCurrent)} هم‌تیمی فعلی")
                    if (r.stats.sampledPast > 0) add("${fa(r.stats.sampledPast)} نفر قبلی")
                    if (r.stats.commentsRead > 0) add("${fa(r.stats.commentsRead)} کامنت")
                }.joinToString(" · ")
                if (sampleLine.isNotEmpty()) {
                    Text("بر اساس $sampleLine", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (r.overallVerdict.isNotBlank()) {
            Text(r.overallVerdict, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
        }
        if (r.professionalismSummary.isNotBlank()) {
            Text(r.professionalismSummary, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (r.professionalismSignals.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                r.professionalismSignals.forEach { BulletLine(it, MaterialTheme.colorScheme.primary) }
            }
        }
    }
}

@Composable
private fun GrowthAndHiresCard(
    r: LinkedInTeamReport,
    insights: LinkedInInsights?,
    company: LinkedInCompany,
    jobTitle: String,
) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text("روند رشد و استخدام", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            val (badgeLabel, badgeColor) = when (r.growthTrend) {
                "growing" -> "در حال رشد" to ChartColors.good
                "shrinking" -> "کاهش نیرو" to ChartColors.bad
                "stable" -> "پایدار" to ChartColors.info
                else -> "نامشخص" to MaterialTheme.colorScheme.outline
            }
            Surface(color = badgeColor.copy(alpha = 0.14f), shape = MaterialTheme.shapes.small) {
                Text(
                    badgeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = badgeColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = Space.sm, vertical = Space.xs),
                )
            }
        }
        if (r.growthSummary.isNotBlank()) {
            Text(r.growthSummary, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
        }
        if (r.recentHiresSummary.isNotBlank()) {
            Text(r.recentHiresSummary, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (insights != null && (insights.recentHirePeople.isNotEmpty() || !insights.recentHires.isNullOrBlank())) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            RecentHiresBlock(insights = insights, company = company, jobTitle = jobTitle, onOpenLinkedInTab = null)
        }
    }
}

@Composable
private fun TenureCard(r: LinkedInTeamReport) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Text("سابقه و ماندگاری هم‌گروهی‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        val hasAnyStat = r.stats.avgExperienceMonths != null || r.stats.avgCurrentTenureMonths != null || r.stats.avgPastTenureMonths != null
        if (hasAnyStat) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                r.stats.avgExperienceMonths?.let { m ->
                    StatBox("میانگین سابقهٔ کل", Career.label(m), Modifier.weight(1f))
                }
                r.stats.avgCurrentTenureMonths?.let { m ->
                    StatBox("حضور در این شرکت", Career.label(m), Modifier.weight(1f))
                }
                r.stats.avgPastTenureMonths?.let { m ->
                    StatBox("ماندگاری قبلی‌ها", Career.label(m), Modifier.weight(1f))
                }
            }
        }
        if (r.tenureSummary.isNotBlank()) {
            Text(r.tenureSummary, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
        }
        if (r.turnoverSignal.isNotBlank()) {
            Text(r.turnoverSignal, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = Space.sm, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.xs),
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CultureCard(r: LinkedInTeamReport) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text("روحیات و فضای تیم (از روی کامنت‌ها)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (r.cultureTraits.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                r.cultureTraits.forEach { trait ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            trait,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = Space.md, vertical = Space.xs),
                        )
                    }
                }
            }
        }
        if (r.cultureSummary.isNotBlank()) {
            Text(r.cultureSummary, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
        }
    }
}

@Composable
private fun MembersCard(
    members: List<AnalyzedMember>,
    companyName: String,
    jobTitle: String,
    onOpenPerson: (LinkedInPerson, ConnectContext) -> Unit,
) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Text("هم‌گروهی‌های بررسی‌شده (${fa(members.size)})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        members.forEachIndexed { idx, m ->
            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = m.url.startsWith("https://")) {
                        onOpenPerson(
                            LinkedInPerson(m.name, m.headline, null, m.url, m.photo, null),
                            ConnectContext(jobTitle, companyName, null),
                        )
                    }
                    .padding(vertical = Space.xs),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
                verticalAlignment = Alignment.Top,
            ) {
                PersonPhoto(m.photo, m.name, 44.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text(
                            m.name,
                            style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            color = if (m.isPast) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                if (m.isPast) "قبلی" else "فعلی",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (m.isPast) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = Space.sm, vertical = 2.dp),
                            )
                        }
                    }
                    val meta = buildList {
                        m.totalExperienceMonths?.let { add("سابقه: ${Career.label(it)}") }
                        m.companyTenureMonths?.let { add("در این شرکت: ${Career.label(it)}") }
                        if (m.commentCount > 0) add("${fa(m.commentCount)} کامنت")
                    }.joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (m.note.isNotBlank()) {
                        Text(m.note, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun FlagsCard(green: List<String>, red: List<String>) = AppCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        if (green.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text("نشانه‌های مثبت", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ChartColors.good)
                green.forEach { BulletLine(it, ChartColors.good) }
            }
        }
        if (green.isNotEmpty() && red.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
        if (red.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text("هشدارها و ریسک‌ها", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ChartColors.bad)
                red.forEach { BulletLine(it, ChartColors.bad) }
            }
        }
    }
}

@Composable
private fun BulletLine(text: String, dotColor: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(text, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), modifier = Modifier.weight(1f))
    }
}

private fun fa(n: Int): String = PersianText.toPersianDigits(n.toString())
