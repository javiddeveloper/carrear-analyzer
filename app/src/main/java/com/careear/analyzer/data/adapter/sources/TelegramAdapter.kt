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

@kotlinx.serialization.Serializable
data class ChannelInfo(
    val name: String,
    val title: String,
    val photo: String? = null,
    /** As Telegram writes it, e.g. «26.3K». */
    val members: String? = null,
    val lastPost: Long? = null,
    /** Percent of its recent posts that read like job ads. */
    val jobShare: Int? = null,
    val postsPerWeek: Int = 0,
)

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
        val list = channels()
        val results = list.map { ch ->
            async { runCatching { parse(ch, http.get("https://t.me/s/$ch?q=${Uri.encode(query.trim())}")) }.onFailure { android.util.Log.w("Telegram", "$ch: ${it.message}") } }
        }.awaitAll()
        // Every channel failing means Telegram itself isn't reachable (it is filtered in Iran): say so
        // instead of «no ads».
        if (list.isNotEmpty() && results.all { it.isFailure }) throw java.io.IOException("تلگرام در دسترس نیست؛ اگر فیلترشکن خاموش است روشنش کنید و دوباره امتحان کنید.")
        val posts = results.flatMap { it.getOrDefault(emptyList()) }
            .filter { now - it.time < MAX_AGE_DAYS * DAY }
            // Telegram's search also matches the channel's own footer («…با شماره موبایل زیر تماس…»).
            .filter { matches(it.text, query) }
            .sortedByDescending { it.time }
        posts.forEach { texts[it.id] = it.text to it.time }
        JobPage(posts.map { it.toJob(now, query) }, hasNextPage = false)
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
        fun toJob(now: Long, query: String = ""): JobPosting {
            val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("#") }
            val title = pickTitle(lines, query) ?: "آگهی تلگرام"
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

    /** A channel's public card: who it is, how big, how active, and how much of it is job posts. */
    suspend fun info(channel: String): ChannelInfo {
        val html = http.get("https://t.me/s/$channel")
        val title = Regex("""<meta property="og:title" content="([^"]*)""").find(html)?.groupValues?.get(1)?.let(::html2text)
        if (!html.contains("tgme_channel_info") || title == null || title.startsWith("Telegram: Contact")) throw java.io.IOException("not a public channel")
        val posts = parse(channel, html)
        return ChannelInfo(
            name = channel,
            title = title,
            photo = Regex("""<meta property="og:image" content="([^"]*)""").find(html)?.groupValues?.get(1),
            members = Regex("""counter_value">([^<]+)</span> <span class="counter_type">subscribers""").find(html)?.groupValues?.get(1),
            lastPost = posts.maxOfOrNull { it.time },
            jobShare = if (posts.isEmpty()) null else posts.count { JOBBY.containsMatchIn(it.text) } * 100 / posts.size,
            postsPerWeek = posts.filter { System.currentTimeMillis() - it.time < 7 * DAY }.size,
        )
    }

    companion object {
        /** A channel's footer under every post: how to apply, how to join. */
        private val FOOTER = Regex("""تماس حاصل|رزومه خود را|عضو کانال|به کانال|واتس[‌ ]?اپ زیر|شماره[‌ ]?(?:های)? زیر""")
        /** Phrases and handles that name a way to get in touch, not the job. */
        private val CONTACT = Regex("""شماره(?:\s+(?:موبایل|تماس|همراه|تلفن))?|تلفن\s+همراه|موبایل\s*:|https?://\S+|@\w+|[0۰]?[9۹][0-9۰-۹]{9}""")

        private fun norm(t: String) = t.replace('ي', 'ی').replace('ك', 'ک').replace('\u200c', ' ').lowercase()

        /**
         * Whether every word of [query] is in the post itself: its footer lines and contact phrases
         * («شماره موبایل», phone numbers, links) don't count.
         */
        fun matches(text: String, query: String): Boolean {
            val words = norm(query).split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isEmpty()) return true
            val body = text.lines().filterNot { FOOTER.containsMatchIn(it) }.joinToString("\n").replace(CONTACT, " ")
            val b = norm(body)
            return words.all { b.contains(it) }
        }

        private val JOBBY = Regex("""استخدام|همکاری|رزومه|حقوق|موقعیت شغلی|نیازمند|hiring|job""", RegexOption.IGNORE_CASE)
        const val MAX_AGE_DAYS = 45
        const val DAY = 24 * 60 * 60 * 1000L
        /** Channels with job posts that answered when this was written; the user edits the list. */
        /** Channels that post job ads every day (checked 2026-12): the national one and the big provinces. */
        val DEFAULT_CHANNELS = listOf("iranestekhdam_ir", "estekhdam_tehran", "estekhdam_esfahan", "estekhdam_khorasanrazavi", "estekhdam_alborz", "estekhdam_fars")
        /** The first defaults: they stopped posting job ads, so a search found nothing in the last 45 days. */
        val RETIRED_CHANNELS = listOf("jobvision", "quera_ir", "karboom_io", "remotejobs_ir")
        /** Other active province channels, offered in the sources settings. */
        val SUGGESTED_CHANNELS = listOf(
            "estekhdam_khuzestan", "estekhdam_mazandaran", "estekhdam_gilan", "estekhdam_kerman", "estekhdam_markazi",
            "estekhdam_qazvin", "estekhdam_zanjan", "estekhdam_lorestan", "estekhdam_yazd", "estekhdam_semnan",
            "estekhdam_kordestan", "estekhdam_golestan", "estekhdam_ardabil", "estekhdam_booshehr", "estekhdam_ilam",
        )
        private val MESSAGE = Regex("""data-post="([^"]+)"(.*?)(?=data-post="|$)""", RegexOption.DOT_MATCHES_ALL)
        private val TEXT = Regex("""tgme_widget_message_text[^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
        private val TIME = Regex("""<time datetime="([^"]+)"""")
        private val COMPANY = Regex("""(?:شرکت|گروه|استارتاپ|مجموعه(?:ٔ)?)\s+([^\s،,.!؟:]{2,}(?:\s+[^\s،,.!؟:]{2,})?)""")

        fun html2text(s: String): String = s.replace(Regex("<br\\s*/?>"), "\n").replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")
            .lines().joinToString("\n") { it.trim() }.replace(Regex("\n{3,}"), "\n\n").trim()

        /** Drops emoji and markers channels put around a title. */
        fun clean(s: String) = s.replace(Regex("[\\p{So}\\p{Cn}\\uFE0F\\u200D*_~|]+"), " ").replace(Regex("\\s+"), " ").trim().trim('-', ':', '،')

        /**
         * A post's title. Channels often post a digest of several ads under a banner («آگهی های استان : تهران»,
         * «زمان ارسال: …»): the title is then the line that has the searched words, else the first line that
         * isn't banner.
         */
        internal fun pickTitle(lines: List<String>, query: String = ""): String? {
            val cleaned = lines.map(::clean).filter { it.length >= 3 }
            val content = cleaned.filterNot { BANNER.containsMatchIn(it) }
            val words = norm(query).split(Regex("\\s+")).filter { it.isNotBlank() }
            val hit = if (words.isEmpty()) null else content.firstOrNull { line -> norm(line).let { n -> words.all { n.contains(it) } } }
            return (hit ?: content.firstOrNull() ?: cleaned.firstOrNull())?.take(90)
        }

        private val BANNER = Regex("""^(آگهی\s*(‌|\s)?(ها|های)?\s*(استان|شهر|استخدام)|زمان\s*ارسال|کانال|عضو\s*شوید|@|https?://|استخدام\s*(در\s*)?(استان|شهر)?\s*[:：]?\s*\S{0,12}$)""")

        private fun companyIn(lines: List<String>): String? = lines.take(6).firstNotNullOfOrNull { COMPANY.find(it)?.value?.let(::clean) }
    }
}
