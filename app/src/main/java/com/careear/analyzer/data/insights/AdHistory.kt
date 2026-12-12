package com.careear.analyzer.data.insights

import android.content.Context
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** One ad as the app has seen it over time. */
@Serializable
data class SeenAd(
    val key: String,
    val siteId: String,
    val title: String,
    val company: String? = null,
    val city: String? = null,
    val salaryMin: Float? = null,
    val salaryMax: Float? = null,
    val firstSeen: Long,
    val lastSeen: Long,
    /** Age the site gave the first time it was seen, in days; lets «open for» start before the app saw it. */
    val ageWhenFirstSeen: Int? = null,
)

/** What the history says about one ad. */
data class AdSignals(
    /** Days the ad has been up, by the site's age and how long the app has seen it. */
    val daysOpen: Int?,
    /** Other ads of the same company with the same job title, seen at least a week apart. */
    val reposts: Int,
    /** Distinct ads of this company seen in the last 90 days. */
    val companyAds90: Int,
    /** Middle of the salaries of ads with a similar title, and how many there were. */
    val marketMedian: Float?,
    val marketCount: Int,
    val salary: Pair<Float, Float>?,
) {
    /** This ad's salary against the market, in percent (positive: above). */
    val salaryVsMarket: Int?
        get() {
            val s = salary ?: return null
            val m = marketMedian ?: return null
            return Math.round(((s.first + s.second) / 2 / m - 1) * 100)
        }
}

/**
 * Every ad the app has shown, kept on the phone only: how long ads stay up, which companies post
 * the same job again and again, and what a job title pays — data no site gives directly.
 */
class AdHistoryStore(context: Context) {
    private val file = File(context.filesDir, "ad_history.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private var ads: MutableMap<String, SeenAd>? = null

    private suspend fun all(): MutableMap<String, SeenAd> = ads ?: withContext(Dispatchers.IO) {
        (runCatching { json.decodeFromString<List<SeenAd>>(file.readText()) }.getOrNull() ?: emptyList())
            .associateBy { it.key }.toMutableMap()
    }.also { ads = it }

    /** How many ads are kept. */
    suspend fun size(): Int = lock.withLock { all().size }

    suspend fun clear() = lock.withLock {
        ads = mutableMapOf()
        withContext(Dispatchers.IO) { file.delete() }
    }

    /** Notes ads just shown; cheap enough for every results page. */
    suspend fun record(jobs: List<JobPosting>, now: Long = System.currentTimeMillis()) {
        if (jobs.isEmpty()) return
        lock.withLock {
            val map = all()
            jobs.forEach { j ->
                val key = "${j.siteId}:${j.id}"
                val prev = map[key]
                val text = (j.details + j.title).joinToString(" ")
                val salary = j.details.firstNotNullOfOrNull { PersianText.salaryMillions(it) }
                map[key] = prev?.copy(lastSeen = now, salaryMin = prev.salaryMin ?: salary?.first, salaryMax = prev.salaryMax ?: salary?.second)
                    ?: SeenAd(
                        key = key, siteId = j.siteId, title = j.title, company = j.company,
                        city = com.careear.analyzer.data.shelf.JobFacts.city(text),
                        salaryMin = salary?.first, salaryMax = salary?.second,
                        firstSeen = now, lastSeen = now, ageWhenFirstSeen = PersianText.postedAgeDays(j.postedAgo, now),
                    )
            }
            if (map.size > MAX) map.values.sortedBy { it.lastSeen }.take(map.size - MAX).forEach { map.remove(it.key) }
            withContext(Dispatchers.IO) { file.writeText(json.encodeToString(kotlinx.serialization.builtins.ListSerializer(SeenAd.serializer()), map.values.toList())) }
        }
    }

    suspend fun signals(job: JobPosting, now: Long = System.currentTimeMillis()): AdSignals = lock.withLock {
        val map = all()
        val key = "${job.siteId}:${job.id}"
        val me = map[key]
        val titleKey = titleKey(job.title)
        val companyKey = job.company?.let(PersianText::normalizeName)
        val sameCompany = if (companyKey == null) emptyList() else map.values.filter { it.company?.let(PersianText::normalizeName) == companyKey }
        val reposts = sameCompany.filter { it.key != key && titleKey(it.title) == titleKey }
            .filter { me == null || kotlin.math.abs(it.firstSeen - me.firstSeen) > WEEK }
            .distinctBy { it.firstSeen / WEEK }.size
        val salary = job.details.firstNotNullOfOrNull { PersianText.salaryMillions(it) }
        val words = titleKey.split(' ').filter { it.length > 2 }.toSet()
        val similar = map.values.filter { it.salaryMin != null && it.key != key }
            .filter { s -> val w = titleKey(s.title).split(' ').toSet(); words.isNotEmpty() && w.intersect(words).size * 2 >= words.size }
            .map { (it.salaryMin!! + (it.salaryMax ?: it.salaryMin)) / 2 }
            .sorted()
        val siteAge = PersianText.postedAgeDays(job.postedAgo, now)
        val seenFor = me?.let { ((now - it.firstSeen) / DAY).toInt() + (it.ageWhenFirstSeen ?: 0) }
        AdSignals(
            daysOpen = listOfNotNull(siteAge, seenFor).maxOrNull(),
            reposts = reposts,
            companyAds90 = sameCompany.filter { now - it.lastSeen < 90 * DAY }.distinctBy { it.key }.size,
            marketMedian = similar.takeIf { it.size >= MIN_MARKET }?.let { it[it.size / 2] },
            marketCount = similar.size,
            salary = salary,
        )
    }

    companion object {
        const val MAX = 5000
        const val MIN_MARKET = 3
        const val DAY = 24 * 60 * 60 * 1000L
        const val WEEK = 7 * DAY
        private val NOISE = Regex("""استخدام|نیازمند|دعوت به همکاری|فوری|\(.*?\)|[|،,\-–]""")

        /** A job title without the words and city that vary between reposts of the same job. */
        fun titleKey(title: String): String =
            PersianText.normalizeName(NOISE.replace(title, " ")).split(Regex("\\s+")).filter { it.isNotBlank() }.joinToString(" ")
    }
}
