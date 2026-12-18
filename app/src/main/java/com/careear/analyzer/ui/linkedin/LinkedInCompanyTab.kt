package com.careear.analyzer.ui.linkedin

import androidx.compose.foundation.layout.offset
import com.careear.analyzer.ui.theme.Space
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.linkedin.HeadcountPoint
import com.careear.analyzer.data.linkedin.LinkedInCompany
import com.careear.analyzer.data.linkedin.LinkedInInsights
import com.careear.analyzer.data.linkedin.LinkedInLoginRequired
import com.careear.analyzer.data.linkedin.LinkedInPerson
import com.careear.analyzer.data.linkedin.LinkedInSession
import com.careear.analyzer.data.linkedin.PeopleQuery
import com.careear.analyzer.data.util.PersianText
import com.careear.analyzer.ui.common.AppCard
import com.careear.analyzer.ui.common.CompanyLogo
import com.careear.analyzer.ui.common.SectionHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The people the tab looks for, in the order the user wants them. */
enum class PeopleKind(val title: String, val note: String) {
    SameNow("هم‌پوزیشن‌های فعلی", "الان در همین شرکت روی همین نقش کار می‌کنند؛ بهترین کسانی که دربارهٔ تیم و کار بپرسید."),
    SameBefore("هم‌پوزیشن‌های قبلی", "قبلاً در همین شرکت روی همین نقش بوده‌اند؛ بی‌پرده‌تر از تجربه‌شان می‌گویند."),
    Hr("منابع انسانی و جذب", "برای ارتباط مستقیم دربارهٔ همین موقعیت."),
    Custom("جستجوی دلخواه", "با کلیدواژه، شرکت قبلی و نزدیکی ارتباط خودتان بگردید."),
}

private data class Section(
    val people: List<LinkedInPerson> = emptyList(),
    val page: Int = 0,
    val hasNext: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
)

private enum class Scope(val label: String) { Now("الان این‌جاست"), Before("قبلاً این‌جا بوده"), Any("فرقی ندارد") }

/**
 * Keeps a company tab's loaded lists, insights and filters across back-stack navigation (e.g.
 * opening a person's profile and pressing Back) so the LazyColumn renders the exact same items on
 * frame 0 and preserves its scroll offset.
 */
private data class LinkedInTabSnapshot(
    val insights: LinkedInInsights? = null,
    val role: String = "",
    val searchedRole: String? = null,
    val sections: Map<PeopleKind, Section> = emptyMap(),
    val keywords: String = "",
    val where: Scope = Scope.Now,
    val network: Set<String> = emptySet(),
    val pastCompany: LinkedInCompany? = null,
)

private object LinkedInTabMemory {
    private val map = object : LinkedHashMap<String, LinkedInTabSnapshot>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LinkedInTabSnapshot>?): Boolean = size > 12
    }

    fun get(key: String): LinkedInTabSnapshot? = map[key]
    fun put(key: String, snap: LinkedInTabSnapshot) { map[key] = snap }
}

/**
 * The company on LinkedIn, for an ad: people in the same role now and before, its HR people, a
 * search of the user's own, then the company's hiring trend, about page and who works there. Read
 * with the user's own LinkedIn account, page by page, only while this tab is open; LinkedIn's
 * English is shown in Persian.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkedInCompanyTab(company: LinkedInCompany, jobTitle: String, listState: LazyListState, onChangeCompany: () -> Unit) {
    val c = (LocalContext.current.applicationContext as CareearApp).container
    val li = c.linkedIn
    val context = LocalContext.current
    val openPerson = LocalOpenLinkedInPerson.current
    val scope = rememberCoroutineScope()

    val tabKey = "${company.url}|$jobTitle"
    val restored = remember(tabKey) { LinkedInTabMemory.get(tabKey) }

    var signedIn by remember { mutableStateOf(li.isSignedIn()) }
    var login by remember { mutableStateOf(false) }
    var insights by remember(tabKey) { mutableStateOf(restored?.insights) }
    var insightsBusy by remember(tabKey) { mutableStateOf(false) }
    var insightsError by remember(tabKey) { mutableStateOf<String?>(null) }
    var role by remember(tabKey) { mutableStateOf(restored?.role ?: LinkedInSession.roleWords(jobTitle)) }
    var searchedRole by remember(tabKey) { mutableStateOf(restored?.searchedRole) }
    val sections = remember(tabKey) {
        mutableStateMapOf<PeopleKind, Section>().apply {
            restored?.sections?.forEach { (k, v) -> put(k, v.copy(loading = false)) }
        }
    }
    var running by remember { mutableStateOf<Job?>(null) }
    val busy = sections.values.any { it.loading } || insightsBusy

    // The user's own search.
    var keywords by remember(tabKey) { mutableStateOf(restored?.keywords ?: "") }
    var where by remember(tabKey) { mutableStateOf(restored?.where ?: Scope.Now) }
    var network by remember(tabKey) { mutableStateOf(restored?.network ?: emptySet()) }
    var pastQuery by remember(tabKey) { mutableStateOf("") }
    var pastCompany by remember(tabKey) { mutableStateOf(restored?.pastCompany) }
    val pastFound = remember(tabKey) { mutableStateListOf<LinkedInCompany>() }
    var pastBusy by remember { mutableStateOf(false) }

    LinkedInTabMemory.put(
        tabKey,
        LinkedInTabSnapshot(
            insights = insights,
            role = role,
            searchedRole = searchedRole,
            sections = sections.toMap(),
            keywords = keywords,
            where = where,
            network = network,
            pastCompany = pastCompany,
        ),
    )

    fun queryFor(kind: PeopleKind, ids: List<String>, pastIds: List<String>): PeopleQuery = when (kind) {
        PeopleKind.SameNow -> PeopleQuery(currentIds = ids, keywords = role)
        PeopleKind.SameBefore -> PeopleQuery(pastIds = ids, keywords = LinkedInSession.anyRoleWord(role))
        PeopleKind.Hr -> PeopleQuery(currentIds = ids, keywords = LinkedInSession.HR_KEYWORDS)
        PeopleKind.Custom -> PeopleQuery(
            currentIds = if (where == Scope.Now) ids else emptyList(),
            pastIds = (if (where == Scope.Before) ids else emptyList()) + pastIds,
            keywords = keywords, network = network.toList(),
        )
    }

    /** Reads [kind]'s next page (or its first, with [fresh]). */
    suspend fun load(kind: PeopleKind, fresh: Boolean) {
        val before = sections[kind] ?: Section()
        val page = if (fresh) 1 else before.page + 1
        sections[kind] = (if (fresh) Section() else before).copy(loading = true, error = null)
        try {
            val ids = li.idsOf(company)
            val pastIds = if (kind == PeopleKind.Custom) pastCompany?.let { li.idsOf(it) }.orEmpty() else emptyList()
            // «Past colleagues» keep only those whose past role at this company matches the title; LinkedIn
            // itself matches the words anywhere, so a thin page reads on (up to four pages) for enough of them.
            val names = listOfNotNull(insights?.name, company.name.takeIf { it.isNotBlank() })
            var p = page
            var res = li.searchPeople(queryFor(kind, ids, pastIds), p)
            var found = if (kind == PeopleKind.SameBefore) res.people.filter { LinkedInSession.heldRole(it.match, role, names, it.headline) } else res.people
            while (kind == PeopleKind.SameBefore && found.size < 5 && res.hasNext && p < page + 3) {
                p++
                res = li.searchPeople(queryFor(kind, ids, pastIds), p)
                found = found + res.people.filter { LinkedInSession.heldRole(it.match, role, names, it.headline) }
            }
            val now = sections[kind] ?: Section()
            val merged = now.people + found.filter { n -> now.people.none { it.url == n.url } }
            sections[kind] = now.copy(
                people = merged, page = p, hasNext = res.hasNext, loading = false,
                error = if (merged.isEmpty()) "کسی پیدا نشد." + if (kind == PeopleKind.SameNow || kind == PeopleKind.SameBefore) " عنوان شغلی را کوتاه‌تر یا انگلیسی بنویسید." else "" else null,
            )
        } catch (e: CancellationException) {
            sections[kind] = (sections[kind] ?: Section()).copy(loading = false); throw e
        } catch (e: LinkedInLoginRequired) {
            signedIn = false; sections[kind] = (sections[kind] ?: Section()).copy(loading = false, error = e.message)
        } catch (e: Exception) {
            sections[kind] = (sections[kind] ?: Section()).copy(loading = false, error = e.message ?: "خواندن لینکدین ناموفق بود")
        }
    }

    suspend fun loadInsights() {
        insightsBusy = true; insightsError = null
        try { insights = li.insights(company) } catch (e: CancellationException) { throw e } catch (e: LinkedInLoginRequired) { signedIn = false } catch (e: Exception) {
            if (insights == null) insightsError = e.message ?: "اطلاعات شرکت خوانده نشد"
        } finally { insightsBusy = false }
    }

    fun start(block: suspend () -> Unit) {
        running?.cancel()
        running = scope.launch { block() }
    }

    // Opening the tab: the saved company page first, then the people in the user's order, then the company.
    LaunchedEffect(company.url, signedIn) {
        if (insights == null) insights = li.cachedInsights(company)
        if (!signedIn) return@LaunchedEffect
        if (Regex("[\\u0600-\\u06FF]").containsMatchIn(role)) role = LinkedInSession.roleWords(c.translator.toEnglish(role))
        if (searchedRole == null) {
            searchedRole = role
            start {
                if (role.isNotBlank()) { load(PeopleKind.SameNow, true); load(PeopleKind.SameBefore, true) }
                load(PeopleKind.Hr, true)
                val stale = insights?.let { System.currentTimeMillis() - it.readAt > 3 * 24 * 3600_000L } ?: true
                if (stale) loadInsights()
            }
        }
    }


    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(Space.cardGap),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "head") { HeaderCard(company, insights, onChange = onChangeCompany, onOpen = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(company.url))) }) }

        if (!signedIn) item(key = "login") {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    SectionHeader("ورود به لینکدین")
                    Text("برای دیدن افراد این شرکت و آمار آن، یک بار داخل اپ وارد لینکدین شوید. فقط وقتی این تب باز است خوانده می‌شود.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { login = true }) { Text("ورود به لینکدین") }
                }
            }
        }

        if (signedIn) item(key = "role") {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    com.careear.analyzer.ui.common.AppTextField(
                        value = role, onValueChange = { role = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        label = { Text("عنوان شغلی هم‌پوزیشن‌ها") },
                        placeholder = { Text("مثلاً Android Developer") },
                        supportingText = { Text("لینکدین همهٔ کلمه‌ها را با هم می‌خواهد؛ دو سه کلمهٔ انگلیسی بهتر جواب می‌دهد.") },
                        enabled = !busy,
                        onSearch = {
                            if (role != searchedRole) {
                                searchedRole = role
                                start { load(PeopleKind.SameNow, true); load(PeopleKind.SameBefore, true) }
                            }
                        },
                        searchLabel = "جستجوی هم‌پوزیشن‌ها",
                    )
                }
            }
        }

        if (signedIn) listOf(PeopleKind.SameNow, PeopleKind.SameBefore, PeopleKind.Hr).forEach { kind ->
            item(key = "people:$kind") {
                PeopleCard(kind, sections[kind], { p -> openPerson(p, com.careear.analyzer.data.linkedin.ConnectContext(jobTitle, insights?.name ?: company.name, kind.name)) },
                    onMore = { start { load(kind, false) } },
                    onRetry = { start { load(kind, true) } })
            }
        }

        if (signedIn) item(key = "custom") {
            val tr = rememberFaSection("li.people.Custom", sections[PeopleKind.Custom]?.people.orEmpty().flatMap { listOf(it.headline, it.place) })
            val fa = tr.fa
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    SectionTitle(PeopleKind.Custom.title, tr)
                    Text(PeopleKind.Custom.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    com.careear.analyzer.ui.common.AppTextField(
                        value = keywords, onValueChange = { keywords = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        label = { Text("کلیدواژه (عنوان، مهارت، نام)") },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                    )
                    Text("نسبت با ${insights?.name ?: company.name.ifBlank { "این شرکت" }}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Scope.entries.forEach { s ->
                            val off = s == Scope.Before && pastCompany != null
                            FilterChip(selected = where == s, enabled = !off, onClick = { where = s }, label = { Text(s.label) })
                        }
                    }
                    val pc = pastCompany
                    if (pc != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                        CompanyLogo(pc.logo, pc.name, size = 32.dp)
                        Text(pc.name, style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content), modifier = Modifier.weight(1f))
                        TextButton(onClick = { pastCompany = null }) { Text("حذف") }
                    } else {
                        com.careear.analyzer.ui.common.AppTextField(
                            value = pastQuery, onValueChange = { pastQuery = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            label = { Text("شرکت قبلی‌شان") },
                            placeholder = { Text("نام شرکت، مثلاً Snapp") },
                            enabled = !pastBusy,
                            onSearch = {
                                pastBusy = true
                                scope.launch {
                                    pastFound.clear()
                                    runCatching { li.findCompanies(pastQuery) }.onSuccess { pastFound += it.take(6) }
                                    pastBusy = false
                                }
                            },
                            searchLabel = "پیدا کردن شرکت",
                        )
                        if (pastBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        pastFound.forEach { co ->
                            Row(
                                Modifier.fillMaxWidth().clickable { pastCompany = co; pastFound.clear(); if (where == Scope.Before) where = Scope.Any }.padding(vertical = Space.sm),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md),
                            ) {
                                CompanyLogo(co.logo, co.name, size = 32.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(co.name, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
                                    co.industry?.let { Text(it, style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                }
                            }
                        }
                    }
                    Text("نزدیکی به شما", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        listOf("F" to "درجهٔ ۱", "S" to "درجهٔ ۲", "O" to "درجهٔ ۳ و بیشتر").forEach { (k, label) ->
                            FilterChip(selected = k in network, onClick = { network = if (k in network) network - k else network + k }, label = { Text(label) })
                        }
                    }
                    Button(enabled = !busy && (keywords.isNotBlank() || where != Scope.Any || pastCompany != null), onClick = { start { load(PeopleKind.Custom, true) } },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("جستجوی افراد") }
                    sections[PeopleKind.Custom]?.let { Column(Modifier.faFade(tr), verticalArrangement = Arrangement.spacedBy(Space.sm)) { PeopleList(it, fa, { p -> openPerson(p, com.careear.analyzer.data.linkedin.ConnectContext(jobTitle, insights?.name ?: company.name, PeopleKind.Custom.name)) }, onMore = { start { load(PeopleKind.Custom, false) } }) } }
                }
            }
        }

        insights?.let { ins ->
            if (ins.headcount.size >= 2 || ins.growth != null) item(key = "trend") { TrendCard(ins) }
            item(key = "about") { AboutCard(ins) }
            if (ins.facets.isNotEmpty()) item(key = "facets") { FacetsCard(ins) }
        }
        if (insightsBusy && insights == null) item(key = "insights-loading") { Loading("در حال خواندن صفحهٔ شرکت در لینکدین…") }
        insightsError?.let { e -> item(key = "insights-error") {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Text(e, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = { start { loadInsights() } }) { Text("دوباره") }
                }
            }
        } }
    }

    if (login) com.careear.analyzer.ui.profile.TrackingLoginDialog(
        site = JobSites.LINKEDIN, title = "ورود به لینکدین", note = com.careear.analyzer.ui.detail.LINKEDIN_LOGIN_NOTE,
        onDone = { login = false; signedIn = li.isSignedIn(); li.signedInChanged() },
        onCancel = { login = false },
    )
    LinkedInVerification(busy) { running?.cancel() }
}

@Composable
private fun Loading(text: String) {
    Row(Modifier.padding(vertical = Space.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HeaderCard(company: LinkedInCompany, ins: LinkedInInsights?, onChange: () -> Unit, onOpen: () -> Unit) {
    val tr = rememberFaSection("li.company.header", listOf(ins?.tagline, ins?.industry ?: company.industry))
    val fa = tr.fa
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                CompanyLogo(ins?.logo ?: company.logo, ins?.name ?: company.name, size = 56.dp)
                Column(Modifier.weight(1f)) {
                    Text(ins?.name ?: company.name.ifBlank { company.url.substringAfter("/company/").trim('/') },
                        style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content), fontWeight = FontWeight.Bold)
                    ins?.tagline?.let { Text(fa(it) ?: it, modifier = Modifier.faFade(tr), style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                TranslateButton(tr, Modifier.offset(x = 14.dp, y = (-10).dp).size(48.dp))
            }
            val facts = listOfNotNull(
                (ins?.industry ?: company.industry)?.let { fa(it) },
                LiFa.followers(ins?.followers ?: company.followers),
                LiFa.employees(ins?.employees)?.let { "$it (به گفتهٔ شرکت)" },
            )
            if (facts.isNotEmpty()) Text(joinMixed(facts), modifier = Modifier.faFade(tr), style = MaterialTheme.typography.labelMedium.copy(textDirection = lineDirection(facts.joinToString())), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                OutlinedButton(onClick = onOpen) { Text("صفحه در لینکدین") }
                TextButton(onClick = onChange) { Text("شرکت دیگری است؟") }
            }
        }
    }
}

@Composable
private fun PeopleCard(kind: PeopleKind, s: Section?, openPerson: (LinkedInPerson) -> Unit, onMore: () -> Unit, onRetry: () -> Unit) {
    val tr = rememberFaSection("li.people.${kind.name}", s?.people.orEmpty().flatMap { listOf(it.headline, it.place) })
    val fa = tr.fa
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            SectionTitle(kind.title, tr)
            Text(kind.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when {
                s == null -> Loading("در صف خواندن…")
                else -> Column(Modifier.faFade(tr), verticalArrangement = Arrangement.spacedBy(Space.sm)) { PeopleList(s, fa, openPerson, onMore, onRetry) }
            }
        }
    }
}

@Composable
private fun PeopleList(s: Section, fa: (String?) -> String?, openPerson: (LinkedInPerson) -> Unit, onMore: () -> Unit, onRetry: (() -> Unit)? = null) {
    s.people.forEachIndexed { i, p ->
        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        PersonRow(p, fa) { openPerson(p) }
    }
    if (s.loading) Loading("در حال خواندن لینکدین…")
    s.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (s.people.isEmpty() && it.startsWith("کسی")) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error) }
    if (!s.loading && s.error != null && !s.error.startsWith("کسی") && onRetry != null) OutlinedButton(onClick = onRetry) { Text("دوباره") }
    if (!s.loading && s.hasNext && s.people.isNotEmpty()) OutlinedButton(onClick = onMore) { Text("افراد بیشتر") }
}

@Composable
private fun TrendCard(ins: LinkedInInsights) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            SectionHeader("روند استخدام")
            val last = ins.headcount.lastOrNull()
            Row(horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                ins.growth?.let { g ->
                    Column {
                        Text(PersianText.toPersianDigits(g.replace("%", "٪")), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                            color = if (g.startsWith("-")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        Text("رشد کارکنان", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                last?.let { p ->
                    Column {
                        Text(PersianText.toPersianDigits(p.count.toString()), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("نفر در ${LiFa.month(p.month)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (ins.headcount.size >= 2) HeadcountChart(ins.headcount)
            if (ins.recentHirePeople.isNotEmpty() || !ins.recentHires.isNullOrBlank()) {
                RecentHiresBlock(
                    insights = ins,
                    company = LinkedInCompany(ins.name, ins.url, ins.industry, ins.followers, ins.logo),
                    jobTitle = null,
                    onOpenLinkedInTab = null,
                )
            }
            Text("از نمودار تعداد کارکنان در صفحهٔ لینکدین شرکت.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Clickable recently-hired people shown on the ad's first tab (and inside the company's LinkedIn tab).
 * Only rendered when the company actually has recent hires on LinkedIn; tapping a person opens
 * their LinkedIn profile directly (or resolves them by name at the company if only a name was present).
 */
@Composable
fun RecentHiresAdCard(
    insights: LinkedInInsights,
    company: LinkedInCompany?,
    jobTitle: String?,
    onOpenLinkedInTab: () -> Unit,
) {
    if (insights.recentHirePeople.isEmpty() && insights.recentHires.isNullOrBlank()) return
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            RecentHiresBlock(insights, company, jobTitle, onOpenLinkedInTab)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecentHiresBlock(
    insights: LinkedInInsights,
    company: LinkedInCompany?,
    jobTitle: String?,
    onOpenLinkedInTab: (() -> Unit)?,
) {
    val openPerson = LocalOpenLinkedInPerson.current
    val context = LocalContext.current
    val li = (context.applicationContext as CareearApp).container.linkedIn
    val scope = rememberCoroutineScope()
    var resolving by remember { mutableStateOf<String?>(null) }

    fun openHire(person: LinkedInPerson) {
        val ctx = com.careear.analyzer.data.linkedin.ConnectContext(jobTitle, insights.name, null)
        if (person.url.startsWith("https://")) {
            openPerson(person, ctx)
            return
        }
        val co = company ?: LinkedInCompany(insights.name, insights.url, insights.industry, insights.followers, insights.logo)
        val qName = person.name.trim()
        if (qName.isEmpty() || !li.isSignedIn()) {
            onOpenLinkedInTab?.invoke()
            return
        }
        resolving = qName
        scope.launch {
            try {
                val found = li.findPersonAt(co, qName)
                if (found != null) openPerson(found, ctx)
                else onOpenLinkedInTab?.invoke()
            } catch (_: Exception) {
                onOpenLinkedInTab?.invoke()
            } finally {
                resolving = null
            }
        }
    }

    // Build displayable list: prefer scraped people; fall back to parsing first name from "Saloni and 2 others".
    val people = remember(insights.recentHirePeople, insights.recentHires, insights.recentHirePhotos) {
        if (insights.recentHirePeople.isNotEmpty()) insights.recentHirePeople
        else {
            val firstName = insights.recentHires?.substringBefore(" and ")?.trim().orEmpty()
            val photos = insights.recentHirePhotos.take(5)
            when {
                photos.isNotEmpty() -> photos.mapIndexed { idx, ph ->
                    LinkedInPerson(name = if (idx == 0) firstName else "", headline = null, place = null, url = "", photo = ph, degree = null)
                }
                firstName.isNotEmpty() -> listOf(LinkedInPerson(firstName, null, null, "", null, null))
                else -> emptyList()
            }
        }
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text("افراد تازه‌استخدام‌شده", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (resolving != null) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        }
    }

    insights.recentHires?.let { r ->
        val m = Regex("""^(.+?) and (\d+) others?$""").find(r)
        val summary = m?.let { "${it.groupValues[1]} و ${PersianText.toPersianDigits(it.groupValues[2])} نفر دیگر" } ?: r
        Text(summary, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (people.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            people.take(6).forEach { person ->
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(enabled = resolving == null) { openHire(person) }
                        .padding(start = Space.xs, end = if (person.name.isNotBlank()) Space.md else Space.xs, top = Space.xs, bottom = Space.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.sm),
                ) {
                    PersonPhoto(person.photo, person.name, 32.dp)
                    if (person.name.isNotBlank()) {
                        Text(
                            person.name,
                            style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Content),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** Headcount month by month, as a line with its area, the lowest and highest count at the side. */
@Composable
private fun HeadcountChart(points: List<HeadcountPoint>) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    val min = points.minOf { it.count }
    val max = points.maxOf { it.count }
    val desc = "تعداد کارکنان از ${LiFa.month(points.first().month)} با ${points.first().count} نفر تا ${LiFa.month(points.last().month)} با ${points.last().count} نفر"
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
    Column(Modifier.fillMaxWidth().semantics { contentDescription = desc }) {
        Row(Modifier.fillMaxWidth().height(140.dp)) {
            Column(Modifier.fillMaxHeight().padding(end = Space.sm), verticalArrangement = Arrangement.SpaceBetween) {
                Text(PersianText.toPersianDigits(max.toString()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(PersianText.toPersianDigits(min.toString()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Time runs left to right, as on LinkedIn, also in a right-to-left screen.
            Box(Modifier.weight(1f).fillMaxHeight()) {
                Canvas(Modifier.fillMaxSize()) {
                    val span = (max - min).coerceAtLeast(1)
                    fun at(i: Int) = Offset(
                        x = size.width * i / (points.size - 1),
                        y = size.height * (1f - (points[i].count - min).toFloat() / span) * 0.9f + size.height * 0.05f,
                    )
                    listOf(0.05f, 0.5f, 0.95f).forEach { f -> drawLine(grid, Offset(0f, size.height * f), Offset(size.width, size.height * f), strokeWidth = 1f) }
                    val path = Path().apply { points.indices.forEach { i -> val o = at(i); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
                    val area = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
                    drawPath(area, line.copy(alpha = 0.12f))
                    drawPath(path, line, style = Stroke(width = 2.5.dp.toPx()))
                    points.indices.forEach { i -> drawCircle(line, radius = 2.5.dp.toPx(), center = at(i)) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 28.dp)) {
            Text(LiFa.month(points.first().month), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Left)
            Text(LiFa.month(points.last().month), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    }
}

@Composable
private fun AboutCard(ins: LinkedInInsights) {
    var all by remember { mutableStateOf(false) }
    val tr = rememberFaSection("li.company.about", listOf(ins.overview, ins.industry) + ins.locations)
    val fa = tr.fa
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            SectionTitle("دربارهٔ شرکت", tr)
            ins.overview?.let { o ->
                Text(fa(o) ?: o, modifier = Modifier.faFade(tr), style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                    maxLines = if (all) Int.MAX_VALUE else 6, overflow = TextOverflow.Ellipsis)
                if (o.length > 300) TextButton(onClick = { all = !all }) { Text(if (all) "کمتر" else "همهٔ متن") }
            }
            listOfNotNull(
                ins.website?.let { "وب‌سایت" to it },
                ins.industry?.let { "صنعت" to (fa(it) ?: it) },
                ins.employees?.let { "اندازه" to (LiFa.employees(it) ?: it) },
                ins.members?.let { "در لینکدین" to (LiFa.members(it) ?: it) },
                ins.founded?.let { "سال تأسیس" to PersianText.shamsi(it) },
                ins.verified?.let { "صفحهٔ تأییدشده" to (LiFa.dates(it) ?: it) },
                ins.locations.takeIf { it.isNotEmpty() }?.let { "دفترها" to joinMixed(it.map { l -> fa(l) ?: l }) },
            ).forEach { (k, v) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(96.dp))
                    Text(v, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content), modifier = Modifier.weight(1f).faFade(tr))
                }
            }
        }
    }
}

private val FACET_TITLES = mapOf(
    "Where they live" to "محل زندگی", "Where they studied" to "محل تحصیل", "What they do" to "حوزهٔ کاری",
    "What they are skilled at" to "مهارت‌ها", "What they studied" to "رشتهٔ تحصیلی", "How you are connected" to "نسبتشان با شما",
)

@Composable
private fun FacetsCard(ins: LinkedInInsights) {
    val tr = rememberFaSection("li.company.facets", ins.facets.filter { it.title != "How you are connected" }.flatMap { f -> f.items.map { it.label } })
    val fa = tr.fa
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            SectionTitle("کارکنان در یک نگاه", tr)
            ins.facets.forEach { f ->
                Text(FACET_TITLES[f.title] ?: f.title, style = MaterialTheme.typography.titleSmall)
                val top = f.items.maxOf { it.count }.coerceAtLeast(1)
                f.items.forEach { item ->
                    val label = if (f.title == "How you are connected") LiFa.degree(item.label) ?: item.label else fa(item.label) ?: item.label
                    Column(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            Text(label, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content), modifier = Modifier.weight(1f).faFade(tr), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(PersianText.toPersianDigits(item.count.toString()), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(Modifier.fillMaxWidth().height(6.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(3.dp))) {
                            Box(Modifier.fillMaxWidth(item.count.toFloat() / top).fillMaxHeight().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp)))
                        }
                    }
                }
            }
            ins.members?.let { Text("از ${LiFa.members(it)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
