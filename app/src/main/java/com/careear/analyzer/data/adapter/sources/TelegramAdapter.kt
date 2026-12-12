package com.careear.analyzer.data.adapter.sources

import android.net.Uri
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.adapter.DirectSiteAdapter
import com.careear.analyzer.data.adapter.JobSiteAdapter
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPage
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.reviews.HttpClient
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.OffsetDateTime

/**
 * Public Telegram channels, searched through their web preview (`t.me/s/<channel>?q=`, no
 * login). Every chosen channel is searched at once; posts older than [MAX_AGE_DAYS] are left out,
 * since the preview's search also returns years-old posts.
 */
class TelegramAdapter(private val http: HttpClient, private val channels: () -> List<String>) : JobSiteAdapter, DirectSiteAdapter {
    override val site = JobSites.TELEGRAM
    override fun searchUrl(query: String, page: Int) = "https://t.me/s/${channels().firstOrNull().orEmpty()}?q=${Uri.encode(query)}"
    override val extractionScript = "JSON.stringify({challenge:false})"
    override fun adapt(rawJson: String) = JobPage(emptyList(), false)
    override val detailScript = extractionScript
    override fun adaptDetail(rawJson: String, job: JobPosting) = error("direct only")

    private val texts = mutableMapOf<String, Pair<String, Long>>()

    override suspend fun searchDirect(query: String, page: Int): JobPage = coroutineScope {
        val now = System.currentTimeMillis()
        val posts = channels().map { ch ->
            async { runCatching { parse(ch, http.get("https://t.me/s/$ch?q=${Uri.encode(query.trim())}")) }.getOrDefault(emptyList()) }
        }.awaitAll().flatten()
            .filter { now - it.time < MAX_AGE_DAYS * DAY }
            .sortedByDescending { it.time }
        posts.forEach { texts[it.id] = it.text to it.time }
        JobPage(posts.map { it.toJob(now) }, hasNextPage = false)
    }

    override suspend fun detailDirect(job: JobPosting): JobDetail {
        val (text, time) = texts[job.id] ?: run {
            val ch = job.id.substringBefore('/')
            parse(ch, http.get("https://t.me/s/${job.id}")).firstOrNull { it.id == job.id }?.let { it.text to it.time }
        } ?: ("" to 0L)
        return JobDetail(
            title = job.title, company = job.company, logoUrl = null,
            facts = listOfNotNull(
                JobDetail.Fact("کانال", "@" + job.id.substringBefore('/')),
                time.takeIf { it > 0 }?.let { JobDetail.Fact("تاریخ انتشار", PersianText.formatJalali(it)) },
            ),
            sections = if (text.isBlank()) emptyList() else listOf(JobDetail.Section("متن آگهی", text)),
        )
    }

    private data class Post(val channel: String, val id: String, val text: String, val time: Long, val channelTitle: String?) {
        fun toJob(now: Long): JobPosting {
            val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("#") }
            val title = lines.firstOrNull()?.let(::clean)?.take(90) ?: "آگهی تلگرام"
            val city = com.careear.analyzer.data.shelf.JobFacts.city(text)
            val salary = lines.firstOrNull { PersianText.salaryMillions(it) != null && it.length < 80 }
            val days = ((now - time) / DAY).toInt()
            return JobPosting(
                siteId = JobSites.TELEGRAM.id, id = id, title = title,
                company = companyIn(lines),
                details = listOfNotNull("@$channel", city, salary?.let(::clean)),
                postedAgo = PersianText.toPersianDigits(if (days <= 0) "امروز" else "$days روز پیش"),
                url = "https://t.me/$id",
            )
        }
    }

    private fun parse(channel: String, html: String): List<Post> {
        val title = Regex("""<meta property="og:title" content="([^"]*)""").find(html)?.groupValues?.get(1)
        return MESSAGE.findAll(html).mapNotNull { m ->
            val id = m.groupValues[1]
            val block = m.groupValues[2]
            val text = TEXT.find(block)?.groupValues?.get(1)?.let(::html2text) ?: return@mapNotNull null
            val time = TIME.find(block)?.groupValues?.get(1)?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() } ?: return@mapNotNull null
            if (text.length < 20) null else Post(channel, id, text, time, title)
        }.toList()
    }

    companion object {
        const val MAX_AGE_DAYS = 45
        const val DAY = 24 * 60 * 60 * 1000L
        /** Channels with job posts that answered when this was written; the user edits the list. */
        val DEFAULT_CHANNELS = listOf("jobvision", "quera_ir", "karboom_io", "remotejobs_ir")
        private val MESSAGE = Regex("""data-post="([^"]+)"(.*?)(?=data-post="|$)""", RegexOption.DOT_MATCHES_ALL)
        private val TEXT = Regex("""tgme_widget_message_text[^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
        private val TIME = Regex("""<time datetime="([^"]+)"""")
        private val COMPANY = Regex("""(?:شرکت|گروه|استارتاپ|مجموعه(?:ٔ)?)\s+([^\s،,.!؟:]{2,}(?:\s+[^\s،,.!؟:]{2,})?)""")

        fun html2text(s: String): String = s.replace(Regex("<br\\s*/?>"), "\n").replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")
            .lines().joinToString("\n") { it.trim() }.replace(Regex("\n{3,}"), "\n\n").trim()

        /** Drops emoji and markers channels put around a title. */
        fun clean(s: String) = s.replace(Regex("[\\p{So}\\p{Cn}\\uFE0F\\u200D*_~|]+"), " ").replace(Regex("\\s+"), " ").trim().trim('-', ':', '،')

        private fun companyIn(lines: List<String>): String? = lines.take(6).firstNotNullOfOrNull { COMPANY.find(it)?.value?.let(::clean) }
    }
}
