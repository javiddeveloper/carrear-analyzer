package com.careear.analyzer.data.insights

import com.careear.analyzer.data.cache.JsonCache
import com.careear.analyzer.data.company.CompanyHit
import com.careear.analyzer.data.company.CompanyRepository
import com.careear.analyzer.data.reviews.HttpClient
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import org.json.JSONObject

/**
 * What can be known about an employer before applying, from Jobvision's public company profile
 * (no login): how it treats applications, what its employees score, who it is, and where it
 * posts jobs on its own site. Scores are out of 5; null when Jobvision has too few answers.
 */
@Serializable
data class CompanyInsights(
    val hit: CompanyHit,
    /** «سرعت پاسخ به رزومه»: how fast applications change status. */
    val responseScore: Float? = null,
    /** How well interviews are followed up. */
    val interviewScore: Float? = null,
    /** Whether rejected applicants hear back. */
    val rejectFeedbackScore: Float? = null,
    val reviewScore: Float? = null,
    val reviewCount: Int = 0,
    val interviewCount: Int = 0,
    val totalScore: Float? = null,
    /** Place among Jobvision's ranked employers. */
    val rank: Int? = null,
    val pay: Float? = null,
    val balance: Float? = null,
    val culture: Float? = null,
    val growth: Float? = null,
    val management: Float? = null,
    val learning: Float? = null,
    /** Solar year, as Jobvision gives it (e.g. 1396). */
    val founded: Int? = null,
    val size: String? = null,
    val industry: String? = null,
    val ownership: String? = null,
    val governmental: Boolean = false,
    val city: String? = null,
    val website: String? = null,
    /** «همکاری با ما» page on the company's own site, when one was found. */
    val careersUrl: String? = null,
    val activeJobs: Int = 0,
    /** Every ad it ever posted on Jobvision. */
    val totalJobs: Int = 0,
    val fetchedAt: Long = 0,
) {
    /** Years since founding (Jobvision years are solar). */
    fun age(nowSolarYear: Int = PersianText.currentSolarYear()): Int? = founded?.let { nowSolarYear - it }?.takeIf { it in 0..150 }

    /** One word for the response score, the number people care most about. */
    val responseLabel: String?
        get() = responseScore?.let {
            when {
                it >= 4.2f -> "پاسخ‌گو"
                it >= 3.4f -> "معمولاً جواب می‌دهد"
                it >= 2.5f -> "کم‌پاسخ"
                else -> "اغلب بی‌جواب"
            }
        }
}

/** Company insights by name or by company, cached for a few days (they change slowly). */
class InsightsRepository(
    private val http: HttpClient,
    private val cache: JsonCache,
    private val companies: CompanyRepository,
) {
    private val memory = mutableMapOf<String, CompanyInsights?>()
    private val locks = mutableMapOf<String, Mutex>()
    private val lock = Mutex()

    /** For an ad's company as the ad writes it; null when Jobvision doesn't know it. */
    suspend fun forCompanyName(name: String): CompanyInsights? {
        val key = "insights:name:" + PersianText.normalizeName(name)
        return once(key) {
            val hit = companies.forAd(name, "")
            if (hit.siteId == CompanyRepository.NAME_ONLY) null else load(hit)
        }
    }

    suspend fun forHit(hit: CompanyHit): CompanyInsights? =
        if (hit.siteId == CompanyRepository.NAME_ONLY) null else once("insights:id:${hit.id}") { load(hit) }

    /** Already known, without going to the network. */
    fun peek(name: String): CompanyInsights? = memory["insights:name:" + PersianText.normalizeName(name)]

    private suspend fun once(key: String, fetch: suspend () -> CompanyInsights?): CompanyInsights? {
        memory[key]?.let { return it }
        if (key in memory) return null
        val m = lock.withLock { locks.getOrPut(key) { Mutex() } }
        return m.withLock {
            if (key in memory) return memory[key]
            cache.get(key, CompanyInsights.serializer())?.let { c ->
                if (System.currentTimeMillis() - c.savedAt < TTL) { memory[key] = c.value; return c.value }
            }
            val fresh = runCatching { fetch() }.getOrElse { e ->
                // Offline: an old copy beats nothing.
                cache.get(key, CompanyInsights.serializer())?.value ?: throw e
            }
            memory[key] = fresh
            fresh?.let { cache.put(key, CompanyInsights.serializer(), it) }
            fresh
        }
    }

    private suspend fun load(hit: CompanyHit): CompanyInsights {
        val d = JSONObject(http.get("${CompanyRepository.API}/v1/Company/Details?companyId=${hit.id}")).optJSONObject("data")
            ?: return CompanyInsights(hit, fetchedAt = System.currentTimeMillis())
        val s = d.optJSONObject("companyScore")
        fun score(k: String) = s?.optDouble(k)?.takeIf { !it.isNaN() && it > 0 }?.toFloat()
        fun fa(o: JSONObject?) = o?.optString("titleFa")?.takeIf { it.isNotBlank() && it != "null" }
        val website = d.optString("websiteAddress").trim().takeIf { it.isNotBlank() && it != "null" }
        return CompanyInsights(
            hit = hit,
            responseScore = score("scoreOfApplicationChangeStatus"),
            interviewScore = score("scoreOfInterviewsFeedback"),
            rejectFeedbackScore = score("scoreOfFeedbackOnRejectedApplications"),
            reviewScore = score("scoreOfCompanyReview"),
            reviewCount = s?.optInt("countOfCompanyReview") ?: 0,
            interviewCount = s?.optInt("countOfInterviewFeedback") ?: d.optInt("interviewFeedbackCount"),
            totalScore = score("totalScore") ?: hit.score,
            rank = s?.optInt("rank")?.takeIf { it > 0 },
            pay = score("scoreOfCompensationAndBenefits"),
            balance = score("scoreOfWorkLifeBalance"),
            culture = score("scoreOfCultureAndValues"),
            growth = score("scoreOfCareerOpportunities"),
            management = score("scoreOfSeniorManagement"),
            learning = score("scoreOfProgressAndLearning"),
            founded = d.optInt("establishmentYear").takeIf { it in 1200..1500 },
            size = fa(d.optJSONObject("companySize")),
            industry = d.optJSONArray("industries")?.optJSONObject(0)?.let(::fa),
            ownership = fa(d.optJSONObject("companyOwnership")),
            governmental = d.optBoolean("isGovernmentalCompany"),
            city = d.optString("cityFa").takeIf { it.isNotBlank() && it != "null" },
            website = website?.let(CareersFinder::normalizeSite),
            careersUrl = website?.let { runCatching { CareersFinder(http).find(it) }.getOrNull() },
            activeJobs = d.optInt("activeJobPostCount"),
            totalJobs = d.optInt("jobPostCount"),
            fetchedAt = System.currentTimeMillis(),
        )
    }

    companion object {
        const val TTL = 3 * 24 * 60 * 60 * 1000L
    }
}

/**
 * Finds the «همکاری با ما» page on a company's own site: a link on its home page named like one,
 * else a common address that answers.
 */
class CareersFinder(private val http: HttpClient) {
    suspend fun find(site: String): String? {
        val base = normalizeSite(site)
        val home = runCatching { http.get(base) }.getOrNull() ?: return null
        LINK.findAll(home).map { it.groupValues[1] to TAG.replace(it.groupValues[2], " ") }
            .firstOrNull { (href, text) -> WORDS.containsMatchIn(text) || HREF.containsMatchIn(href) }
            ?.let { (href, _) -> return absolute(base, href) }
        for (path in PATHS) {
            val url = base.trimEnd('/') + path
            if (runCatching { http.get(url) }.getOrNull()?.let { WORDS.containsMatchIn(it) } == true) return url
        }
        return null
    }

    companion object {
        private val LINK = Regex("""<a\s[^>]*href=["']([^"'#]+)["'][^>]*>(.*?)</a>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        private val TAG = Regex("<[^>]+>")
        private val WORDS = Regex("""همکاری\s*با\s*ما|فرصت\s*(‌|\s)?های\s*شغلی|فرصت‌های\s*شغلی|استخدام|careers?\b|join\s+us|jobs\b""", RegexOption.IGNORE_CASE)
        private val HREF = Regex("""/(careers?|jobs|join-?us|hamkari|estekhdam|recruitment)(/|$|\?)""", RegexOption.IGNORE_CASE)
        private val PATHS = listOf("/careers", "/career", "/jobs", "/join-us", "/hamkari", "/fa/careers")

        fun normalizeSite(site: String): String {
            val s = site.trim().removeSuffix("/")
            return if (s.startsWith("http")) s else "https://$s"
        }

        private fun absolute(base: String, href: String): String = when {
            href.startsWith("http") -> href
            href.startsWith("//") -> "https:$href"
            href.startsWith("/") -> base.trimEnd('/') + href
            else -> base.trimEnd('/') + "/" + href
        }
    }
}
