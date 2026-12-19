package com.careear.analyzer.data.salary

import android.content.Context
import com.careear.analyzer.data.cache.JsonCache
import com.careear.analyzer.data.reviews.HttpClient
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** A JobVision position/category that can be synced for current-year market salaries. */
@Serializable
data class SalaryPosition(
    val id: String,
    val titleFa: String,
    val titleEn: String = "",
    /** Keyword sent to JobVision's live job search when syncing salaries. */
    val keyword: String,
    /** JobVision category id when filtering by category instead of (or alongside) keyword. */
    val categoryId: Int? = null,
    val isSoftwareChild: Boolean = false,
) {
    val displayTitle: String get() = titleFa.ifBlank { titleEn }

    fun matchesQuery(query: String): Boolean {
        val q = PersianText.normalizeName(query)
        if (q.isEmpty()) return true
        return PersianText.normalizeName(titleFa).contains(q) ||
            PersianText.normalizeName(titleEn).contains(q) ||
            PersianText.normalizeName(keyword).contains(q)
    }
}

/** Seniority filter used when computing JobVision's live salary range. */
enum class SeniorityFilter(val id: String, val label: String, val keywords: List<String>) {
    All("all", "همه سطوح", emptyList()),
    Junior("junior", "کارآموز / جونیور", listOf("کارآموز", "کارمند", "intern", "junior")),
    Mid("mid", "کارشناس (میدلول)", listOf("کارشناس")),
    Senior("senior", "کارشناس ارشد (سنیور)", listOf("ارشد", "senior")),
    Lead("lead", "مدیر / سرپرست", listOf("مدیر", "سرپرست", "lead", "manager")),
    ;

    fun matches(rawSeniority: String?): Boolean {
        if (this == All) return true
        val s = rawSeniority?.trim()?.lowercase().orEmpty()
        if (s.isEmpty()) return false
        return when (this) {
            Mid -> s.contains("کارشناس") && !s.contains("ارشد")
            else -> keywords.any { s.contains(it) }
        }
    }
}

/**
 * Current-year salary benchmark in million tomans per month: either synced live from JobVision's
 * active job ads or entered manually by the user.
 */
@Serializable
data class SalaryBenchmark(
    val positionTitle: String,
    val year: Int,
    val minMillion: Int,
    val p25Million: Int,
    val medianMillion: Int,
    val p75Million: Int,
    val maxMillion: Int,
    val sampleCount: Int,
    val seniority: String = SeniorityFilter.All.label,
    val isManual: Boolean = false,
    val syncedAt: Long = System.currentTimeMillis(),
) {
    /** Practical suggested monthly range (million tomans): interquartile range when enough samples exist. */
    val suggestedMin: Int get() = if (!isManual && sampleCount >= 4 && p25Million in minMillion..p75Million) p25Million else minMillion
    val suggestedMax: Int get() = if (!isManual && sampleCount >= 4 && p75Million >= suggestedMin) p75Million else maxMillion

    fun toAnalysisJson(): JsonObject = buildJsonObject {
        put("source", JsonPrimitive(if (isManual) "user_manual" else "jobvision_live_$year"))
        put("position", JsonPrimitive(positionTitle))
        put("solarYear", JsonPrimitive(year))
        put("minMillionToman", JsonPrimitive(minMillion))
        put("suggestedMinMillionToman", JsonPrimitive(suggestedMin))
        put("medianMillionToman", JsonPrimitive(medianMillion))
        put("suggestedMaxMillionToman", JsonPrimitive(suggestedMax))
        put("maxMillionToman", JsonPrimitive(maxMillion))
        if (!isManual) {
            put("sampleAdsCount", JsonPrimitive(sampleCount))
            put("seniorityFilter", JsonPrimitive(seniority))
        }
    }
}

/**
 * Reads JobVision's official position catalog (public SalaryInsight BaseData API) and computes
 * live current-year salary ranges from JobVision's public job listings (`JobPost/List`).
 */
class JobvisionSalaryClient(
    private val http: HttpClient,
    private val cache: JsonCache,
) {
    /** Official JobVision positions (software specializations first, then all categories); cached 7 days. */
    suspend fun positions(): List<SalaryPosition> {
        cache.get(POSITIONS_CACHE_KEY, ListSerializer(SalaryPosition.serializer()))
            ?.takeIf { System.currentTimeMillis() - it.savedAt < POSITIONS_TTL_MS && it.value.isNotEmpty() }
            ?.let { return it.value }

        val fetched = runCatching { fetchPositionsRemote() }.getOrNull().orEmpty()
        val result = fetched.ifEmpty { FALLBACK_POSITIONS }
        if (fetched.isNotEmpty()) {
            runCatching { cache.put(POSITIONS_CACHE_KEY, ListSerializer(SalaryPosition.serializer()), result) }
        }
        return result
    }

    private suspend fun fetchPositionsRemote(): List<SalaryPosition> {
        val out = mutableListOf<SalaryPosition>()
        // 1. Software specializations (Android, Java, Python, React, Go, iOS, Flutter, ...)
        val childrenRes = runCatching {
            JSONObject(http.get("$SALARY_API/v1.0/BaseData/GetJobCategoryChildren?jobCategoryId=$SOFTWARE_CAT_ID"))
        }.getOrNull()
        val children = childrenRes?.optJSONArray("data")
        if (children != null) {
            for (i in 0 until children.length()) {
                val c = children.getJSONObject(i)
                val id = c.optInt("id")
                val fa = c.optString("titleFa").trim()
                val en = c.optString("titleEn").trim()
                val kw = shortKeywordForChild(id, fa.ifBlank { en })
                if (fa.isNotBlank() || en.isNotBlank()) {
                    out += SalaryPosition(
                        id = "sw:$id",
                        titleFa = friendlySoftwareTitle(id, fa.ifBlank { en }),
                        titleEn = en,
                        keyword = kw,
                        categoryId = SOFTWARE_CAT_ID,
                        isSoftwareChild = true,
                    )
                }
            }
        }
        // 2. All 77 general JobVision categories
        val catsRes = runCatching {
            JSONObject(http.get("$SALARY_API/v1.0/BaseData/GetJobCategories"))
        }.getOrNull()
        val cats = catsRes?.optJSONArray("data")
        if (cats != null) {
            for (i in 0 until cats.length()) {
                val c = cats.getJSONObject(i)
                val id = c.optInt("id")
                val fa = c.optString("titleFa").trim()
                val en = c.optString("titleEn").trim()
                if (fa.isNotBlank()) {
                    out += SalaryPosition(
                        id = "cat:$id",
                        titleFa = fa,
                        titleEn = en,
                        keyword = fa.substringBefore(" - ").substringBefore(" / ").substringBefore("/").trim(),
                        categoryId = id,
                        isSoftwareChild = false,
                    )
                }
            }
        }
        return out
    }

    /**
     * Fetches current-year live salaries for [position] from JobVision's active job listings.
     * Returns null if JobVision has no ads with declared salary for this position.
     */
    suspend fun fetchBenchmark(
        position: SalaryPosition,
        seniority: SeniorityFilter = SeniorityFilter.All,
    ): SalaryBenchmark? {
        // JobVision's keyword search is fuzzy (an "Android" search also returns Unity, Flutter and even
        // courier ads) and it ignores category ids, so only ads whose title names the position count.
        val title = titleMatcher(position)
        val samples = mutableListOf<AdSalarySample>()
        for (page in 1..MAX_PAGES) {
            val body = JSONObject().apply {
                put("keyword", position.keyword)
                if (position.isSoftwareChild) put("jobCategoryUrlTitle", "developer")
                put("pageSize", 30)
                put("requestedPage", page)
                put("sortBy", 0)
            }
            val raw = runCatching { http.postJson("$JOB_API/v1/JobPost/List", body.toString()) }.getOrNull() ?: break
            val pageSamples = parseJobPostSalaries(raw)
            samples += pageSamples.samples.filter { title.containsMatchIn(it.title) }
            if (pageSamples.totalReturned < 30) break
        }
        return computeBenchmark(
            samples = samples,
            positionTitle = position.displayTitle,
            seniority = seniority,
            year = PersianText.currentSolarYear(),
        )
    }

    /** Tries to auto-match a JobVision position from the ad title or candidate's target role. */
    suspend fun autoMatchAndFetch(jobTitle: String, targetRole: String): SalaryBenchmark? {
        val all = positions()
        val match = matchPosition(all, jobTitle, targetRole) ?: return null
        val seniority = detectSeniority("$jobTitle $targetRole")
        return fetchBenchmark(match, seniority)
    }

    companion object {
        private const val SALARY_API = "https://candidateapi.jobvision.ir/api/SalaryInsight"
        private const val JOB_API = "https://candidateapi.jobvision.ir/api"
        private const val SOFTWARE_CAT_ID = 30
        private const val POSITIONS_CACHE_KEY = "jobvision:salary_positions:v2"
        private const val MAX_PAGES = 5
        private const val POSITIONS_TTL_MS = 7L * 24 * 3600_000L

        internal data class AdSalarySample(val min: Float, val max: Float, val seniority: String?, val title: String = "") {
            val mid: Float get() = (min + max) / 2f
        }

        internal data class ParsedPage(val totalReturned: Int, val samples: List<AdSalarySample>)

        internal fun parseJobPostSalaries(rawJson: String): ParsedPage {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return ParsedPage(0, emptyList())
            val posts = root.optJSONObject("data")?.optJSONArray("jobPosts") ?: return ParsedPage(0, emptyList())
            val out = mutableListOf<AdSalarySample>()
            for (i in 0 until posts.length()) {
                val p = posts.optJSONObject(i) ?: continue
                val sal = p.optJSONObject("salary") ?: continue
                val mn = sal.optDouble("min", 0.0).toFloat()
                val mx = sal.optDouble("max", 0.0).toFloat()
                val low = when {
                    mn > 0f && mx > 0f -> minOf(mn, mx)
                    mn > 0f -> mn
                    mx > 0f -> mx
                    else -> 0f
                }
                val high = when {
                    mn > 0f && mx > 0f -> maxOf(mn, mx)
                    mx > 0f -> mx
                    mn > 0f -> mn
                    else -> 0f
                }
                if (low in 5f..600f && high in low..800f) {
                    val sen = p.optJSONObject("seniorityLevel")?.optString("titleFa")?.takeIf { it.isNotBlank() }
                    out += AdSalarySample(low, high, sen, p.optString("title"))
                }
            }
            return ParsedPage(posts.length(), out)
        }

        internal fun computeBenchmark(
            samples: List<AdSalarySample>,
            positionTitle: String,
            seniority: SeniorityFilter,
            year: Int,
        ): SalaryBenchmark? {
            if (samples.isEmpty()) return null
            val filtered = if (seniority == SeniorityFilter.All) samples else samples.filter { seniority.matches(it.seniority) }
            val used = if (filtered.size >= 3) filtered else samples
            val usedSeniority = if (filtered.size >= 3) seniority.label else SeniorityFilter.All.label

            val mids = used.map { it.mid }.sorted()
            val mins = used.map { it.min }.sorted()
            val maxs = used.map { it.max }.sorted()

            fun pct(sorted: List<Float>, p: Float): Int {
                val idx = ((sorted.size - 1) * p).roundToInt().coerceIn(0, sorted.lastIndex)
                return sorted[idx].roundToInt()
            }

            val minM = mins.first().roundToInt()
            val maxM = maxs.last().roundToInt()
            val medM = pct(mids, 0.50f)
            val p25M = pct(mids, 0.25f).coerceIn(minM, medM)
            val p75M = pct(mids, 0.75f).coerceIn(medM, maxM)

            return SalaryBenchmark(
                positionTitle = positionTitle,
                year = year,
                minMillion = minM,
                p25Million = p25M,
                medianMillion = medM,
                p75Million = p75M,
                maxMillion = maxM,
                sampleCount = used.size,
                seniority = usedSeniority,
                isManual = false,
            )
        }

        internal fun detectSeniority(text: String): SeniorityFilter {
            val s = text.lowercase()
            return when {
                s.contains("مدیر") || s.contains("lead") || s.contains("manager") || s.contains("سرپرست") -> SeniorityFilter.Lead
                s.contains("ارشد") || s.contains("senior") || s.contains("سنیور") -> SeniorityFilter.Senior
                s.contains("کارآموز") || s.contains("intern") || s.contains("junior") || s.contains("جونیور") -> SeniorityFilter.Junior
                s.contains("mid") || s.contains("مید") || s.contains("کارشناس") -> SeniorityFilter.Mid
                else -> SeniorityFilter.All
            }
        }

        /** Maps common Persian/English job titles to a JobVision position. */
        internal fun matchPosition(positions: List<SalaryPosition>, jobTitle: String, targetRole: String): SalaryPosition? {
            val combined = "${jobTitle.lowercase()} ${targetRole.lowercase()}"
            val hints = listOf(
                listOf("android", "اندروید", "kotlin", "کاتلین") to "android",
                listOf("ios", "آی‌او‌اس", "swift", "سوئیفت") to "ios",
                listOf("flutter", "فلاتر", "react native", "ری‌اکت نیتیو", "xamarin") to "flutter",
                listOf("java", "جاوا", "spring") to "java",
                listOf("python", "پایتون", "django", "جنگو", "fastapi") to "python",
                listOf("c#", ".net", "دات نت", "دات‌نت", "asp.net") to "c#",
                listOf("php", "laravel", "لاراول") to "php",
                listOf("node", "نود", "nestjs", "express") to "node",
                listOf("golang", " go ", "گولنگ") to "go",
                listOf("react", "ری‌اکت", "ری اکت", "next.js", "nextjs") to "react",
                listOf("angular", "انگولار") to "angular",
                listOf("vue", "ویو", "nuxt") to "vue",
                listOf("c++", "embedded", "نهفته") to "c/c++",
                listOf("devops", "دواپس", "sre", "شبکه", "لینوکس") to "devops",
                listOf("qa", "تست نرم", "تستر", "tester", "automation test") to "تست نرم افزار",
                listOf("ui/ux", "ux", "ui ", "طراح رابط", "تجربه کاربری") to "ui",
                listOf("محصول", "product manager", "product owner") to "محصول",
                listOf("داده", "data", "machine learning", "یادگیری ماشین", "هوش مصنوعی") to "داده",
                listOf("حسابدار", "مالی", "accounting") to "حسابدار",
                listOf("دیجیتال مارکتینگ", "سئو", "seo", "محتوا") to "دیجیتال مارکتینگ",
                listOf("فروش", "بازاریابی", "sales") to "فروش",
            )
            for ((needles, target) in hints) {
                if (needles.any { combined.contains(it) }) {
                    val found = positions.firstOrNull {
                        it.keyword.lowercase().contains(target) ||
                            it.titleFa.lowercase().contains(target) ||
                            it.titleEn.lowercase().contains(target)
                    }
                    if (found != null) return found
                }
            }
            return null
        }

        /** What an ad's title must contain to count for [position]. */
        internal fun titleMatcher(position: SalaryPosition): Regex {
            val id = position.id.removePrefix("sw:").toIntOrNull()
            val pattern = if (position.isSoftwareChild) SOFTWARE_TITLE[id] else null
            if (pattern != null) return Regex(pattern, RegexOption.IGNORE_CASE)
            val words = (position.titleFa.substringBefore(" - ").split(' ', '/', '،', '(', ')') +
                position.titleEn.substringBefore(" - ").split(' ', '/', ',', '(', ')'))
                .map { it.trim() }
                .filter { it.length >= 3 && it.lowercase() !in GENERIC_WORDS }
            val terms = words.ifEmpty { listOf(position.keyword) }.filter { it.isNotBlank() }
            return Regex(terms.joinToString("|") { Regex.escape(it) }, RegexOption.IGNORE_CASE)
        }

        private val SOFTWARE_TITLE = mapOf(
            33 to "android|اندروید",
            45 to "\\bios\\b|آی ?او ?اس|swift",
            40 to "flutter|فلاتر|react native|xamarin|ionic|کراس",
            31 to "java(?!\\s?script)|جاوا(?!\\s?اسکریپت)|spring",
            30 to "python|پایتون|django|جنگو",
            28 to "\\.net|c#|دات ?نت|asp",
            29 to "php|laravel|لاراول|پی ?اچ ?پی",
            37 to "node|نود",
            44 to "\\bgo\\b|golang|گولنگ",
            32 to "react(?! native)|ری ?اکت",
            38 to "angular|انگولار",
            39 to "vue|nuxt",
            34 to "front|فرانت|javascript|جاوا ?اسکریپت|html|css",
            35 to "c\\+\\+|\\bqt\\b|سی ?پلاس",
            36 to "database|\\bsql|oracle|پایگاه داده|دیتابیس|\\bdba\\b",
            42 to "wordpress|وردپرس|\\bcms\\b",
            43 to "windows|ویندوز|wpf|winform",
            49 to "blockchain|بلاکچین|solidity",
            50 to "ruby|rails",
        )

        private val GENERIC_WORDS = setOf(
            "مدیریت", "کارشناس", "مهندسی", "خدمات", "طراحی", "مدیر", "سطوح", "and", "the", "manager", "engineering",
        )

        private fun shortKeywordForChild(id: Int, raw: String): String = when (id) {
            28 -> "C# .NET"
            29 -> "PHP"
            30 -> "Python"
            31 -> "Java"
            32 -> "React"
            33 -> "Android"
            34 -> "Front-end"
            35 -> "C++"
            36 -> "Database"
            37 -> "NodeJS"
            38 -> "Angular"
            39 -> "Vue"
            40 -> "Flutter"
            42 -> "Wordpress"
            43 -> "Windows"
            44 -> "Golang"
            45 -> "iOS"
            49 -> "Blockchain"
            50 -> "Ruby"
            else -> raw.substringBefore("(").trim()
        }

        private fun friendlySoftwareTitle(id: Int, raw: String): String = when (id) {
            33 -> "برنامه‌نویسی اندروید (Android)"
            45 -> "برنامه‌نویسی آی‌او‌اس (iOS)"
            40 -> "موبایل کراس‌پلتفرم (Flutter / React Native)"
            31 -> "برنامه‌نویسی جاوا (Java)"
            30 -> "برنامه‌نویسی پایتون (Python / Django)"
            28 -> "برنامه‌نویسی سی‌شارپ (C# / .NET)"
            29 -> "برنامه‌نویسی پی‌اچ‌پی (PHP / Laravel)"
            37 -> "برنامه‌نویسی نودجی‌اس (Node.js)"
            44 -> "برنامه‌نویسی گو (Go / Golang)"
            32 -> "فرانت‌اند ری‌اکت (React)"
            38 -> "فرانت‌اند انگولار (Angular)"
            39 -> "فرانت‌اند ویو (Vue.js)"
            34 -> "فرانت‌اند (HTML / CSS / JavaScript)"
            35 -> "برنامه‌نویسی C / C++"
            36 -> "پایگاه داده (SQL / Database)"
            else -> raw
        }

        val FALLBACK_POSITIONS = listOf(
            SalaryPosition("sw:33", "برنامه‌نویسی اندروید (Android)", "Android", "Android", SOFTWARE_CAT_ID, true),
            SalaryPosition("sw:31", "برنامه‌نویسی جاوا (Java)", "Java", "Java", SOFTWARE_CAT_ID, true),
            SalaryPosition("sw:30", "برنامه‌نویسی پایتون (Python / Django)", "Python", "Python", SOFTWARE_CAT_ID, true),
            SalaryPosition("sw:28", "برنامه‌نویسی سی‌شارپ (C# / .NET)", "C#/.NET", "C# .NET", SOFTWARE_CAT_ID, true),
            SalaryPosition("sw:32", "فرانت‌اند ری‌اکت (React)", "React", "React", SOFTWARE_CAT_ID, true),
            SalaryPosition("sw:40", "موبایل کراس‌پلتفرم (Flutter / React Native)", "Flutter", "Flutter", SOFTWARE_CAT_ID, true),
            SalaryPosition("sw:45", "برنامه‌نویسی آی‌او‌اس (iOS)", "iOS", "iOS", SOFTWARE_CAT_ID, true),
            SalaryPosition("sw:37", "برنامه‌نویسی نودجی‌اس (Node.js)", "NodeJS", "NodeJS", SOFTWARE_CAT_ID, true),
            SalaryPosition("sw:44", "برنامه‌نویسی گو (Go / Golang)", "Go", "Golang", SOFTWARE_CAT_ID, true),
            SalaryPosition("sw:29", "برنامه‌نویسی پی‌اچ‌پی (PHP / Laravel)", "PHP", "PHP", SOFTWARE_CAT_ID, true),
            SalaryPosition("cat:29", "شبکه / DevOps / پشتیبانی", "DevOps", "DevOps", 29, false),
            SalaryPosition("cat:261", "تست نرم‌افزار (QA)", "Software Quality Assurance", "تست نرم افزار", 261, false),
            SalaryPosition("cat:176", "دیجیتال مارکتینگ و سئو", "Digital Marketing / SEO", "دیجیتال مارکتینگ", 176, false),
        )
    }
}

/**
 * Persists user-synced (JobVision) and manually-entered salary benchmarks per analysis and per role,
 * so the analysis screen updates immediately and future analyses reuse them.
 */
class SalaryBenchmarkStore(context: Context) {
    private val prefs = context.getSharedPreferences("salary_benchmarks", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val mapSer = MapSerializer(String.serializer(), SalaryBenchmark.serializer())

    private val _byKey = MutableStateFlow(load(KEY_BY_AD))
    val byKey: StateFlow<Map<String, SalaryBenchmark>> = _byKey.asStateFlow()

    private val _byRole = MutableStateFlow(load(KEY_BY_ROLE))
    val byRole: StateFlow<Map<String, SalaryBenchmark>> = _byRole.asStateFlow()

    /** Best stored benchmark for this analysis: ad-specific first, else role-specific. */
    fun resolve(jobKey: String, targetRole: String): SalaryBenchmark? =
        _byKey.value[jobKey] ?: roleKey(targetRole)?.let { _byRole.value[it] }

    fun save(jobKey: String, targetRole: String, benchmark: SalaryBenchmark) {
        val nextAd = _byKey.value + (jobKey to benchmark)
        _byKey.value = nextAd
        saveMap(KEY_BY_AD, nextAd)
        roleKey(targetRole)?.let { rk ->
            val nextRole = _byRole.value + (rk to benchmark)
            _byRole.value = nextRole
            saveMap(KEY_BY_ROLE, nextRole)
        }
    }

    fun saveManual(jobKey: String, targetRole: String, minMillion: Int, maxMillion: Int, label: String) {
        val low = minOf(minMillion, maxMillion).coerceAtLeast(1)
        val high = maxOf(minMillion, maxMillion).coerceAtLeast(low)
        val mid = (low + high) / 2
        save(
            jobKey = jobKey,
            targetRole = targetRole,
            benchmark = SalaryBenchmark(
                positionTitle = label.ifBlank { targetRole.ifBlank { "بازهٔ دستی" } },
                year = PersianText.currentSolarYear(),
                minMillion = low,
                p25Million = low,
                medianMillion = mid,
                p75Million = high,
                maxMillion = high,
                sampleCount = 0,
                seniority = "",
                isManual = true,
            ),
        )
    }

    private fun roleKey(role: String): String? = PersianText.normalizeName(role).takeIf { it.length >= 2 }

    private fun load(key: String): Map<String, SalaryBenchmark> =
        prefs.getString(key, null)?.let { runCatching { json.decodeFromString(mapSer, it) }.getOrNull() } ?: emptyMap()

    private fun saveMap(key: String, map: Map<String, SalaryBenchmark>) {
        prefs.edit().putString(key, json.encodeToString(mapSer, map)).apply()
    }

    private companion object {
        const val KEY_BY_AD = "by_ad_v1"
        const val KEY_BY_ROLE = "by_role_v1"
    }
}
