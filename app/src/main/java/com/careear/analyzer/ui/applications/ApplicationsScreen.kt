package com.careear.analyzer.ui.applications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.applications.SiteResult
import com.careear.analyzer.data.applications.Stage
import com.careear.analyzer.data.applications.TrackedApplication
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.AppViewModels
import com.careear.analyzer.ui.analysis.ChartColors
import com.careear.analyzer.ui.analysis.DonutWithLegend
import com.careear.analyzer.ui.analysis.Slice
import com.careear.analyzer.ui.analysis.fa
import com.careear.analyzer.ui.common.AppIcons
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.ui.common.EmptyState
import com.careear.analyzer.ui.common.VerificationOverlay
import com.careear.analyzer.ui.openInCustomTab
import com.careear.analyzer.ui.profile.AccountsViewModel
import com.careear.analyzer.ui.profile.SiteLoginDialog

private val contentDir = TextDirection.Content

fun Stage.color(): Color = when (this) {
    Stage.Sent -> ChartColors.neutral
    Stage.Seen -> ChartColors.info
    Stage.Interview -> ChartColors.good
    Stage.Hired -> Color(0xFF1B5E20)
    Stage.Rejected -> ChartColors.bad
    Stage.Closed -> Color(0xFF616161)
}

/** Applications tab: every résumé sent on a signed-in site, with its status and what changed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplicationsScreen(
    /** Opens the ad in the app's own ad screen. */
    onOpenJob: (com.careear.analyzer.data.model.JobPosting) -> Unit,
    vm: ApplicationsViewModel = viewModel(factory = AppViewModels.Factory),
    accountsVm: AccountsViewModel = viewModel(factory = AppViewModels.Factory),
) {
    val context = LocalContext.current
    val all by vm.all.collectAsStateWithLifecycle()
    val sites by vm.sites.collectAsStateWithLifecycle()
    val problems by vm.problems.collectAsStateWithLifecycle()
    val checkedAt by vm.checkedAt.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val loggingIn by accountsVm.loggingIn.collectAsStateWithLifecycle()
    val jobs = (context.applicationContext as CareearApp).container.jobRepository
    val verifying by jobs.sitesNeedingVerification.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf<Stage?>(null) }
    val signedIn = sites.filter { it.second }.map { it.first.id }.toSet()
    val shown = all.filter { it.siteId in signedIn }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("درخواست‌ها", fontWeight = FontWeight.Bold) },
            actions = {
                if (refreshing) CircularProgressIndicator(Modifier.padding(end = 16.dp).size(22.dp), strokeWidth = 2.dp)
                else if (signedIn.isNotEmpty()) IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, "بررسی دوباره") }
            },
        )
    }) { padding ->
        if (signedIn.isEmpty()) {
            EmptyState(
                icon = AppIcons.Resume,
                title = "وارد سایت‌ها شوید",
                body = "وقتی داخل اپ وارد جابینجا یا جاب‌ویژن شوید، وضعیت رزومه‌هایی که فرستاده‌اید این‌جا می‌آید و اگر شرکتی رزومه را ببیند یا دعوت به مصاحبه کند، اعلان می‌گیرید.",
                actionLabel = "ورود به ${sites.firstOrNull()?.first?.name ?: "سایت"}",
                onAction = { sites.firstOrNull()?.first?.let(accountsVm::startLogin) },
                modifier = Modifier.padding(padding).fillMaxSize(),
            )
        } else LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(sites.filter { !it.second }, key = { "login:" + it.first.id }) { (site, _) ->
                Banner("وضعیت رزومه‌های ${site.name} هم این‌جا می‌آید.", "ورود به ${site.name}") { accountsVm.startLogin(site) }
            }
            items(problems.entries.toList(), key = { "problem:" + it.key }) { (siteId, result) ->
                val site = JobSites.all.first { it.id == siteId }
                if (result is SiteResult.NeedsLogin) Banner("نشست ${site.name} تمام شده؛ دوباره وارد شوید.", "ورود دوباره") { accountsVm.startLogin(site) }
                else Banner("${site.name}: ${(result as? SiteResult.Failed)?.message.orEmpty()}", "تلاش دوباره", vm::refresh)
            }
            if (shown.isNotEmpty()) item(key = "summary") { Summary(shown, checkedAt) }
            if (shown.isNotEmpty()) item(key = "filters") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("همه (${fa(shown.size)})") })
                    Stage.entries.forEach { s ->
                        val n = shown.count { it.stage == s }
                        if (n > 0) FilterChip(selected = filter == s, onClick = { filter = if (filter == s) null else s }, label = { Text("${s.label} (${fa(n)})") })
                    }
                }
            }
            if (shown.isEmpty() && refreshing) item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { Text("در حال خواندن درخواست‌ها…") }
            }
            items(shown.filter { filter == null || it.stage == filter }, key = { it.key }) { a ->
                ApplicationCard(a) { a.toJob()?.let(onOpenJob) ?: a.url?.let { openInCustomTab(context, it) } }
            }
        }
    }

    loggingIn?.let { site -> SiteLoginDialog(site, onDone = { accountsVm.finishLogin(); vm.refresh() }, onCancel = accountsVm::cancelLogin) }
    verifying.firstOrNull { it in signedIn }?.let { id ->
        VerificationOverlay(JobSites.all.first { it.id == id }, onCancel = {})
    }
}

@Composable
private fun Banner(text: String, action: String, onAction: () -> Unit) = Card(
    Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
) {
    Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun Summary(items: List<TrackedApplication>, checkedAt: Map<String, Long>) = OutlinedCard(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("وضعیت رزومه‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        DonutWithLegend(
            Stage.entries.map { s -> Slice(s.label, items.count { it.stage == s }, s.color()) }.filter { it.value > 0 },
            centerValue = fa(items.size),
            centerLabel = "درخواست",
        )
        checkedAt.values.minOrNull()?.let {
            Text(
                "آخرین بررسی: ${PersianText.formatJalali(it)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ApplicationCard(a: TrackedApplication, onClick: () -> Unit) {
    val isNew = a.history.size > 1 && System.currentTimeMillis() - a.changedAt < DAY
    OutlinedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            CompanyLogo(a.logoUrl, a.company, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(a.title, style = MaterialTheme.typography.titleSmall.copy(textDirection = contentDir), maxLines = 2)
                Text(a.company, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SiteChip(a.siteId)
                    a.appliedAt?.let {
                        Text("ارسال: ${PersianText.toPersianDigits(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                a.seenAt?.let {
                    Text("دیده شد: ${PersianText.toPersianDigits(it)}", style = MaterialTheme.typography.labelSmall, color = ChartColors.info)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(a.status.ifBlank { a.stage.label }, a.stage.color())
                    if (isNew) StatusChip("تازه", MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

/** Each site in its own color, so a long list can be scanned by site. */
private fun siteColor(siteId: String): Color = when (siteId) {
    "jobinja" -> Color(0xFF00897B)
    "jobvision" -> Color(0xFF3949AB)
    "e-estekhdam" -> Color(0xFFE65100)
    "karboom" -> Color(0xFF6A1B9A)
    "irantalent" -> Color(0xFFC62828)
    else -> Color(0xFF546E7A)
}

@Composable
private fun SiteChip(siteId: String) {
    val name = JobSites.all.firstOrNull { it.id == siteId }?.name ?: siteId
    val color = siteColor(siteId)
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(50)).background(color))
        Text(name, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatusChip(text: String, color: Color) = Text(
    text,
    color = color,
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.Bold,
    modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 3.dp),
)

private const val DAY = 24 * 60 * 60 * 1000L
