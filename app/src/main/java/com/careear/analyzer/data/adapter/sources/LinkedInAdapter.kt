package com.careear.analyzer.data.adapter.sources

import android.net.Uri
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.adapter.DirectSiteAdapter
import com.careear.analyzer.data.adapter.InteractiveSiteAdapter
import com.careear.analyzer.data.adapter.JobSiteAdapter
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPage
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.reviews.HttpClient
import com.careear.analyzer.data.util.PersianText
import org.jsoup.Jsoup
import java.io.IOException
import kotlinx.coroutines.async
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * LinkedIn's public job search (the guest API its jobs page loads, no login). LinkedIn lists no
 * jobs located in Iran, so the default is remote jobs anywhere. [options] are the tab's own filters
 * ([com.careear.analyzer.data.filters.SiteFilterSpecs.LINKEDIN]): place, workplace, time, level,
 * type, and whether to read ads, posts or both. Posts and people need a signed-in account and are
 * read elsewhere, only when the user asks; this adapter is the one the background check may use.
 */
class LinkedInAdapter(
    private val http: HttpClient,
    private val options: () -> Map<String, String> = { emptyMap() },
    /** Hiring posts for a search, read with the user's account; empty when signed out. */
    private val posts: suspend (String) -> List<JobPosting> = { emptyList() },
    private val postDetail: suspend (JobPosting) -> JobDetail = { error("no posts") },
) : JobSiteAdapter, DirectSiteAdapter, InteractiveSiteAdapter {
    override val site = JobSites.LINKEDIN

    override fun searchUrl(query: String, page: Int) = "https://www.linkedin.com/jobs/search/?keywords=${Uri.encode(query.trim())}" + filterParams(options())

    override val extractionScript = "JSON.stringify({challenge:false})"
    override fun adapt(rawJson: String) = JobPage(emptyList(), false)
    override val detailScript = extractionScript
    override fun adaptDetail(rawJson: String, job: JobPosting) = error("direct only")

    /** Job ads only (no login): what the background check reads. */
    override suspend fun searchDirect(query: String, page: Int): JobPage {
        val url = "https://www.linkedin.com/jobs-guest/jobs/api/seeMoreJobPostings/search?keywords=${Uri.encode(query.trim())}" +
            filterParams(options()) + "&sortBy=DD&start=${(page - 1) * PAGE_SIZE}"
        val jobs = parseSearch(fetch(url))
        return JobPage(jobs, hasNextPage = jobs.size >= PAGE_SIZE)
    }

    /** The user's own search: hiring posts (signed in) first on the first page, then the ads. */
    override suspend fun searchInteractive(query: String, page: Int): JobPage {
        // Both at once: the ads take a second, the posts (a page in the WebView) much longer.
        val (ads, found) = kotlinx.coroutines.coroutineScope {
            val postsAsync = async {
                if (page != 1 || options()["content"] == "jobs") emptyList()
                else kotlinx.coroutines.withTimeoutOrNull(POSTS_TIMEOUT_MS) { runCatching { posts(query) }.getOrDefault(emptyList()) }.orEmpty()
            }
            (if (options()["content"] == "posts") Result.success(JobPage(emptyList(), false)) else runCatching { searchDirect(query, page) }) to postsAsync.await()
        }
        val jobs = found + ads.getOrDefault(JobPage(emptyList(), false)).jobs
        if (jobs.isEmpty()) {
            ads.exceptionOrNull()?.let { throw it }
            if (page == 1 && PERSIAN.containsMatchIn(query)) {
                throw IOException("لینکدین با کلیدواژهٔ فارسی معمولاً آگهی پیدا نمی‌کند؛ کلیدواژهٔ انگلیسی بنویسید (مثلاً Android developer). پست‌های استخدام فارسی فقط با ورود به لینکدین می‌آیند.")
            }
        }
        return JobPage(jobs, hasNextPage = ads.getOrNull()?.hasNextPage == true)
    }

    override suspend fun detailDirect(job: JobPosting): JobDetail =
        if (job.id.startsWith("post-")) postDetail(job) else parseDetail(fetch("https://www.linkedin.com/jobs-guest/jobs/api/jobPosting/${job.id}"), job)

    private suspend fun fetch(url: String): String = try {
        http.get(url, mapOf("User-Agent" to BROWSER_UA, "Accept-Language" to "en-US,en;q=0.9"))
    } catch (e: IOException) {
        throw IOException(
            when {
                e.message == "HTTP 429" -> "لینکدین موقتاً جلوی درخواست‌ها را گرفته؛ چند دقیقهٔ دیگر دوباره امتحان کنید."
                e.message?.startsWith("HTTP ") == true -> "لینکدین جواب نداد (${e.message})."
                else -> "لینکدین در دسترس نیست؛ اگر فیلترشکن خاموش است روشنش کنید و دوباره امتحان کنید."
            },
            e,
        )
    }

    companion object {
        /** The search's own filters as URL parameters; everywhere (no place) means remote unless a workplace is picked. */
        fun filterParams(o: Map<String, String>): String {
            val place = o["place"].orEmpty().trim()
            val workplace = o["workplace"] ?: if (place.isEmpty()) "2" else null
            return "&location=" + Uri.encode(place.ifEmpty { "Worldwide" }) +
                listOfNotNull(
                    workplace?.let { "&f_WT=$it" }, o["time"]?.let { "&f_TPR=$it" },
                    o["level"]?.let { "&f_E=$it" }, o["type"]?.let { "&f_JT=$it" },
                ).joinToString("")
        }

        /** Cards per request of the guest API. */
        const val PAGE_SIZE = 10
        private const val POSTS_TIMEOUT_MS = 30_000L
        private const val BROWSER_UA = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"
        private val PERSIAN = Regex("[\\u0600-\\u06FF]")

        /** The guest API's result cards: `<li>` with a `job-search-card`. */
        fun parseSearch(html: String, today: LocalDate = LocalDate.now(ZoneId.systemDefault())): List<JobPosting> =
            Jsoup.parse(html).select("div.job-search-card, div.base-search-card").mapNotNull { card ->
                val id = card.attr("data-entity-urn").substringAfterLast(':').takeIf { it.all(Char::isDigit) && it.isNotEmpty() }
                    ?: return@mapNotNull null
                val title = card.selectFirst(".base-search-card__title")?.text()?.trim().orEmpty().ifEmpty { return@mapNotNull null }
                val company = card.selectFirst(".base-search-card__subtitle")?.text()?.trim()?.ifEmpty { null }
                val place = card.selectFirst(".job-search-card__location")?.text()?.trim()
                val salary = card.selectFirst(".job-search-card__salary-info")?.text()?.trim()
                val time = card.selectFirst("time")
                JobPosting(
                    siteId = JobSites.LINKEDIN.id, id = id, title = title, company = company,
                    details = listOfNotNull(place, salary).filter { it.isNotBlank() },
                    postedAgo = ago(time?.attr("datetime"), today) ?: time?.text()?.trim(),
                    url = "https://www.linkedin.com/jobs/view/$id",
                    logoUrl = card.selectFirst("img")?.let { it.attr("data-delayed-url").ifEmpty { it.attr("src") } }?.takeIf { it.startsWith("http") },
                )
            }.distinctBy { it.id }

        /** An ad's page from `jobs-guest/jobs/api/jobPosting/<id>`. */
        fun parseDetail(html: String, job: JobPosting): JobDetail {
            val doc = Jsoup.parse(html)
            val companyLink = doc.selectFirst("a.topcard__org-name-link")
            val facts = buildList {
                doc.selectFirst(".topcard__flavor--bullet")?.text()?.trim()?.takeIf { it.isNotEmpty() }?.let { add(JobDetail.Fact("محل", it)) }
                doc.selectFirst(".posted-time-ago__text")?.text()?.trim()?.takeIf { it.isNotEmpty() }?.let { add(JobDetail.Fact("انتشار", PersianText.relative(it) ?: it)) }
                doc.selectFirst(".num-applicants__figure, .num-applicants__caption")?.text()?.trim()?.takeIf { it.isNotEmpty() }?.let { add(JobDetail.Fact("متقاضی‌ها", it)) }
                doc.select(".description__job-criteria-item").forEach { item ->
                    val label = item.selectFirst(".description__job-criteria-subheader")?.text()?.trim().orEmpty()
                    val value = item.selectFirst(".description__job-criteria-text")?.text()?.trim().orEmpty()
                    if (value.isNotEmpty()) add(JobDetail.Fact(CRITERIA[label] ?: label, value))
                }
            }
            val body = doc.selectFirst(".show-more-less-html__markup, .description__text")?.let(::blockText).orEmpty()
            return JobDetail(
                title = doc.selectFirst(".topcard__title")?.text()?.trim()?.ifEmpty { null } ?: job.title,
                company = companyLink?.text()?.trim()?.ifEmpty { null } ?: job.company,
                logoUrl = job.logoUrl,
                facts = facts,
                sections = if (body.isBlank()) emptyList() else listOf(JobDetail.Section("متن آگهی", body)),
                about = companyLink?.attr("href")?.let(::companyPage)?.let { JobDetail.CompanyAbout(companyPage = it) },
            )
        }

        /** `https://cn.linkedin.com/company/bytedance?trk=…` → `https://www.linkedin.com/company/bytedance`. */
        fun companyPage(href: String): String? =
            Regex("""linkedin\.com/company/([^/?#]+)""").find(href)?.groupValues?.get(1)?.let { "https://www.linkedin.com/company/$it" }

        private val CRITERIA = mapOf(
            "Seniority level" to "سطح", "Employment type" to "نوع همکاری",
            "Job function" to "حوزه", "Industries" to "صنعت",
        )

        /** Keeps paragraphs and list items on their own lines. */
        private fun blockText(el: org.jsoup.nodes.Element): String {
            el.select("br").append("\\n")
            el.select("p, li, h1, h2, h3, h4, div").prepend("\\n")
            el.select("li").prepend("• ")
            return el.text().replace("\\n", "\n").lines().joinToString("\n") { it.trim() }
                .replace(Regex("\n{3,}"), "\n\n").trim()
        }

        private fun ago(datetime: String?, today: LocalDate): String? {
            val d = datetime?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
            val days = ChronoUnit.DAYS.between(d, today).toInt()
            return PersianText.toPersianDigits(
                when {
                    days <= 0 -> "امروز"
                    days == 1 -> "دیروز"
                    else -> "$days روز پیش"
                },
            )
        }
    }
}
