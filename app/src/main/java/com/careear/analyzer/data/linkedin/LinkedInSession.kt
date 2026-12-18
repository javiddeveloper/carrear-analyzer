package com.careear.analyzer.data.linkedin

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.cache.JsonCache
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.remote.WebPageLoader
import com.careear.analyzer.data.util.PersianText
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

@Serializable
data class LinkedInCompany(val name: String, val url: String, val industry: String? = null, val followers: String? = null, val logo: String? = null)

@Serializable
data class LinkedInPerson(
    val name: String, val headline: String?, val place: String?, val url: String, val photo: String?, val degree: String?,
    /** «Current: … at voize» / «Past: …»: why the search found them. */
    val match: String? = null,
)

data class PeoplePage(val people: List<LinkedInPerson>, val hasNext: Boolean)

/** The user's LinkedIn account isn't signed in in the app's WebViews. */
class LinkedInLoginRequired : IOException("برای این بخش باید یک بار داخل اپ وارد لینکدین شوید.")

/**
 * What LinkedIn shows only to a signed-in account: people at a company (now or before) and
 * hiring posts. Read with the user's own session in the app's WebView, one page at a time and only
 * when the user asks; never from the background check.
 */
class LinkedInSession(context: Context, private val loader: WebPageLoader, private val cache: JsonCache) {
    private val site = JobSites.LINKEDIN
    private val prefs = context.getSharedPreferences("linkedin", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    /** Whether LinkedIn's session cookie is in the app's cookie store. */
    fun isSignedIn(): Boolean =
        CookieManager.getInstance().getCookie("https://www.linkedin.com")?.split(';')?.any { it.trim().startsWith("li_at=") } == true

    var postsOn: Boolean
        get() = prefs.getBoolean(KEY_POSTS, true)
        set(v) { prefs.edit().putBoolean(KEY_POSTS, v).apply() }

    // ---- companies ------------------------------------------------------------------------------

    /** The LinkedIn page the user picked for a company name (Persian names rarely find it by themselves). */
    fun chosenCompany(name: String): LinkedInCompany? =
        prefs.getString(KEY_COMPANY + norm(name), null)?.let { runCatching { json.decodeFromString(LinkedInCompany.serializer(), it) }.getOrNull() }

    private val _changes = kotlinx.coroutines.flow.MutableStateFlow(0)
    /** Bumped when a company is picked or cleared, or the account signs in, so screens look again. */
    val changes: kotlinx.coroutines.flow.StateFlow<Int> = _changes

    fun choose(name: String, company: LinkedInCompany?) {
        val e = prefs.edit()
        if (company == null) e.remove(KEY_COMPANY + norm(name)) else e.putString(KEY_COMPANY + norm(name), json.encodeToString(LinkedInCompany.serializer(), company))
        e.remove(KEY_MISS + norm(name)).remove(KEY_MANUAL + norm(name))
        e.apply()
        _changes.value++
    }

    fun signedInChanged() { _changes.value++ }

    /** The user said the page found for [name] is wrong: don't pick one by itself again; they choose. */
    fun forget(name: String) {
        prefs.edit().putBoolean(KEY_MANUAL + norm(name), true).apply()
        _changes.value++
    }

    fun isManual(name: String) = prefs.getBoolean(KEY_MANUAL + norm(name), false)

    suspend fun findCompanies(query: String, interactive: Boolean = true): List<LinkedInCompany> {
        val o = run("https://www.linkedin.com/search/results/companies/?keywords=${Uri.encode(query.trim())}", COMPANIES_SCRIPT, interactive)
        return o.items().mapNotNull { j ->
            val url = j.optString("url").takeIf { it.startsWith("https://") } ?: return@mapNotNull null
            LinkedInCompany(j.optString("name").trim(), url, j.str("industry"), j.str("followers"), j.str("logo"))
        }
    }

    /** The company's ids (its page and the pages LinkedIn groups with it), as its «employees» link has them. */
    private suspend fun companyIds(company: LinkedInCompany): List<String> {
        prefs.getString(KEY_IDS + company.url, null)?.let { return it.split(',') }
        val o = run(company.url, IDS_SCRIPT)
        val ids = (o.optJSONArray("ids") ?: JSONArray()).let { a -> (0 until a.length()).map { a.optString(it) } }.filter { it.all(Char::isDigit) && it.isNotEmpty() }
        if (ids.isEmpty()) throw IOException("شناسهٔ شرکت در صفحهٔ لینکدین پیدا نشد.")
        prefs.edit().putString(KEY_IDS + company.url, ids.joinToString(",")).apply()
        return ids
    }

    /** The company's ids (its page and the pages LinkedIn groups with it), for people searches. */
    suspend fun idsOf(company: LinkedInCompany): List<String> = companyIds(company)

    // ---- finding the company for an ad -----------------------------------------------------------

    /** Synchronous lookup for a company already chosen/found for [name], so Back navigation never flashes null. */
    fun cachedFor(name: String?, companyPage: String?): LinkedInCompany? {
        val key = name.orEmpty()
        chosenCompany(key)?.let { return it }
        if (isManual(key)) return null
        return companyPage?.takeIf { "linkedin.com/company/" in it }?.let { LinkedInCompany(key, it.trimEnd('/') + "/") }
    }

    /**
     * The company's LinkedIn page for an ad, found by itself: the page the user picked before, else
     * a company search by the name of its website (or its Latin name) whose first result matches it
     * closely. Null when nothing matches well enough; each name is looked up once.
     */
    suspend fun findFor(name: String?, website: String?, companyPage: String?): LinkedInCompany? {
        val key = name.orEmpty()
        chosenCompany(key)?.let { return it }
        if (isManual(key)) return null
        companyPage?.takeIf { "linkedin.com/company/" in it }?.let { return LinkedInCompany(name.orEmpty(), it.trimEnd('/') + "/") }
        if (!isSignedIn()) return null
        val q = guessQuery(name, website)
        if (q.isBlank() || PERSIAN.containsMatchIn(q)) return null
        if (prefs.getBoolean(KEY_MISS + norm(key), false)) return null
        // Looked up only because an ad was opened: a security check here is skipped, not shown.
        val found = try { findCompanies(q, interactive = false) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { return null }
        val wanted = squash(q)
        val hit = found.firstOrNull { squash(it.name) == wanted || squash(it.url.substringAfter("/company/").trim('/')) == wanted }
            ?: found.firstOrNull { squash(it.name).startsWith(wanted) && wanted.length >= 4 }
        if (hit == null) { prefs.edit().putBoolean(KEY_MISS + norm(key), true).apply(); return null }
        choose(key, hit)
        return hit
    }

    // ---- company insights ------------------------------------------------------------------------

    /** Saved insights, if read before. */
    suspend fun cachedInsights(company: LinkedInCompany): LinkedInInsights? =
        cache.get("li:insights:${company.url}", LinkedInInsights.serializer())?.value

    /** Home (headcount chart, growth, recent hires), About (overview, facts, locations) and People (who works there). */
    suspend fun insights(company: LinkedInCompany): LinkedInInsights {
        val base = company.url.trimEnd('/')
        val home = run("$base/", HOME_SCRIPT)
        val about = runCatching { run("$base/about/", ABOUT_SCRIPT) }.getOrNull()
        val people = runCatching { run("$base/people/", FACETS_SCRIPT) }.getOrNull()
        fun JSONObject?.s(k: String) = this?.optString(k)?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
        val facts = about?.optJSONObject("facts")
        val chart = home.optJSONArray("headcount") ?: JSONArray()
        val ins = LinkedInInsights(
            name = home.s("name") ?: company.name, url = company.url,
            logo = home.s("logo") ?: company.logo, tagline = home.s("tagline"),
            industry = facts.s("Industry") ?: home.s("industry"), place = home.s("place"),
            followers = home.s("followers"), employees = facts.s("Company size") ?: home.s("employees"),
            members = about.s("members"), overview = about.s("overview"),
            website = facts.s("Website"), founded = facts.s("Founded"), verified = facts.s("Verified page"),
            locations = about?.optJSONArray("locations")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty().filter { it.isNotBlank() },
            headcount = (0 until chart.length()).map { chart.getJSONArray(it) }.map { HeadcountPoint(it.optString(0), it.optInt(1)) },
            growth = home.s("growth"), recentHires = home.s("recentHires"),
            recentHirePhotos = home.optJSONArray("recentPhotos")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
            recentHirePeople = home.optJSONArray("recentPeople")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val j = a.optJSONObject(i) ?: return@mapNotNull null
                    val n = j.optString("name").trim()
                    val u = j.optString("url").trim()
                    val ph = j.s("photo")
                    if (n.isEmpty() && u.isEmpty()) return@mapNotNull null
                    LinkedInPerson(name = n.ifEmpty { u.substringAfter("/in/").trimEnd('/') }, headline = j.s("headline"), place = null, url = u, photo = ph, degree = null)
                }
            }.orEmpty(),
            facets = people?.optJSONArray("facets")?.let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }.map { f ->
                    val items = f.optJSONArray("items") ?: JSONArray()
                    PeopleFacet(f.optString("title"), (0 until items.length()).map { items.getJSONObject(it) }.map { FacetItem(it.optString("label"), it.optInt("count")) })
                }.filter { it.items.isNotEmpty() }
            }.orEmpty(),
        )
        cache.put("li:insights:${company.url}", LinkedInInsights.serializer(), ins)
        return ins
    }

    // ---- people search ---------------------------------------------------------------------------

    /** Searches read in the last half hour, so coming back from a profile doesn't read LinkedIn again. */
    private val peopleMemo = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, PeoplePage>>()

    suspend fun searchPeople(q: PeopleQuery, page: Int): PeoplePage {
        val params = buildList {
            if (q.currentIds.isNotEmpty()) add("currentCompany=" + Uri.encode(JSONArray(q.currentIds).toString()))
            if (q.pastIds.isNotEmpty()) add("pastCompany=" + Uri.encode(JSONArray(q.pastIds).toString()))
            if (q.keywords.isNotBlank()) add("keywords=" + Uri.encode(q.keywords.trim()))
            if (q.network.isNotEmpty()) add("network=" + Uri.encode(JSONArray(q.network).toString()))
            add("origin=FACETED_SEARCH"); add("page=$page")
        }
        val url = "https://www.linkedin.com/search/results/people/?" + params.joinToString("&")
        peopleMemo[url]?.takeIf { System.currentTimeMillis() - it.first < MEMO_MS }?.let { return it.second }
        val o = run(url, PEOPLE_SCRIPT)
        val people = o.items().mapNotNull { j ->
            val u = j.optString("url").takeIf { it.startsWith("https://") } ?: return@mapNotNull null
            LinkedInPerson(j.optString("name").trim(), j.str("headline"), j.str("place"), u, j.str("photo"), j.str("degree"), j.str("match"))
        }
        return PeoplePage(people, o.optBoolean("hasNext") && people.isNotEmpty()).also { peopleMemo[url] = System.currentTimeMillis() to it }
    }

    // ---- profiles --------------------------------------------------------------------------------

    suspend fun cachedProfile(url: String): LinkedInProfile? = cache.get("li:profile:${profileBase(url)}", LinkedInProfile.serializer())?.value

    /** A person's profile page, then its experience and education pages. */
    suspend fun profile(url: String, photo: String? = null): LinkedInProfile {
        val base = profileBase(url)
        val top = run("$base/", PROFILE_SCRIPT)
        val exp = runCatching { run("$base/details/experience/", DETAILS_SCRIPT) }.getOrNull()
        val edu = runCatching { run("$base/details/education/", DETAILS_SCRIPT) }.getOrNull()
        fun JSONObject.s(k: String) = optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }
        val p = LinkedInProfile(
            url = "$base/", name = top.s("name") ?: base.substringAfter("/in/"),
            headline = top.s("headline"), degree = top.s("degree"), place = top.s("place"), company = top.s("company"),
            followers = top.s("followers"), connections = top.s("connections"), pronouns = top.s("pronouns"),
            about = top.s("about"), hiring = top.s("hiring"), photo = top.s("photo"),
            experience = exp?.let { e -> withLogos(parseExperience(e.optJSONArray("lines")), e.optJSONObject("logos")) }.orEmpty(),
            education = edu?.let { parseEducation(it.optJSONArray("lines")) }.orEmpty(),
            withLogos = true,
        )
        cache.put("li:profile:$base", LinkedInProfile.serializer(), p)
        return p
    }

    /** The signed-in user's own profile with their skills, for a résumé read from LinkedIn. */
    suspend fun myProfile(): LinkedInProfile {
        val me = run("https://www.linkedin.com/in/me/", ME_SCRIPT).optString("url")
        require(me.contains("/in/") && !me.contains("/in/me")) { "صفحهٔ پروفایل شما در لینکدین پیدا نشد." }
        val p = profile(me)
        val skills = runCatching { run("${profileBase(me)}/details/skills/", DETAILS_SCRIPT) }.getOrNull()
            ?.optJSONArray("lines")?.let { a -> parseSkills((0 until a.length()).map { a.optString(it) }) }.orEmpty()
        return p.copy(skills = skills)
    }

    private val commentsMemo = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<LinkedInComment>>>()

    /** The comments [url]'s person left lately, newest first (LinkedIn's first screen of them). */
    suspend fun comments(url: String): List<LinkedInComment> {
        val base = profileBase(url)
        commentsMemo[base]?.takeIf { System.currentTimeMillis() - it.first < MEMO_MS }?.let { return it.second }
        val o = run("$base/recent-activity/comments/", COMMENTS_SCRIPT)
        val list = o.items().mapNotNull { j ->
            val text = j.optString("text").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            LinkedInComment(j.optString("author").trim(), j.str("post"), j.str("postUrl"), text, j.str("ago"))
        }
        commentsMemo[base] = System.currentTimeMillis() to list
        return list
    }

    /** LinkedIn's own invite page for [profile]: «Add a note» or «Send without a note», tapped by the user. */
    fun inviteUrl(profile: LinkedInProfile) = "https://www.linkedin.com/preload/search-custom-invite/?vanityName=" + Uri.encode(profile.vanity)

    // ---- people ---------------------------------------------------------------------------------

    /** Resolves a person by name at [company] (used when a Recent hires entry only had a name/avatar). */
    suspend fun findPersonAt(company: LinkedInCompany, name: String): LinkedInPerson? {
        val q = name.trim().takeIf { it.isNotEmpty() } ?: return null
        val ids = companyIds(company)
        return searchPeople(PeopleQuery(currentIds = ids, keywords = q), 1).people.firstOrNull()
    }

    /** People who work at [company] now, or ([past]) used to. */
    suspend fun people(company: LinkedInCompany, past: Boolean, page: Int): PeoplePage {
        val ids = companyIds(company)
        val facet = Uri.encode(JSONArray(ids).toString())
        val url = "https://www.linkedin.com/search/results/people/?${if (past) "pastCompany" else "currentCompany"}=$facet&origin=FACETED_SEARCH&page=$page"
        val o = run(url, PEOPLE_SCRIPT)
        val people = o.items().mapNotNull { j ->
            val url2 = j.optString("url").takeIf { it.startsWith("https://") } ?: return@mapNotNull null
            LinkedInPerson(j.optString("name").trim(), j.str("headline"), j.str("place"), url2, j.str("photo"), j.str("degree"))
        }
        return PeoplePage(people, o.optBoolean("hasNext") && people.isNotEmpty())
    }

    // ---- hiring posts ---------------------------------------------------------------------------

    /**
     * Recent hiring posts for [query]: the search adds a hiring word, and only posts that hire
     * (not «open to work») and contain every word of the query are kept. Each post's text is
     * cached as its ad detail, since a post has no page of its own to read later.
     */
    suspend fun hiringPosts(query: String): List<JobPosting> {
        if (!postsOn || !isSignedIn()) return emptyList()
        val q = query.trim()
        val keywords = if (PERSIAN.containsMatchIn(q)) "استخدام $q" else "hiring $q"
        // Not interactive: a security check here would hold the whole tab; the people card (a button
        // the user pressed) is where one gets shown.
        val o = runCatching { run("https://www.linkedin.com/search/results/content/?keywords=${Uri.encode(keywords)}&sortBy=%22date_posted%22", POSTS_SCRIPT, interactive = false) }
            .getOrElse { if (it is LinkedInLoginRequired || it is com.careear.analyzer.data.remote.ChallengeRequiredException) return emptyList() else throw it }
        val now = System.currentTimeMillis()
        val posts = o.items().mapNotNull { j -> toPost(j, q, now) }
        posts.forEach { (job, detail) -> cache.put("detail:${site.id}:${job.id}", JobDetail.serializer(), detail) }
        return posts.map { it.first }
    }

    /** A post's text, saved when the search read it (a post has no page the app can read again). */
    suspend fun postDetail(job: JobPosting): JobDetail =
        cache.get("detail:${site.id}:${job.id}", JobDetail.serializer())?.value ?: JobDetail(
            title = job.title, company = job.company, logoUrl = null, facts = emptyList(),
            sections = listOf(JobDetail.Section("متن پست", "متن این پست دیگر در اپ نیست؛ «دیدن در لینکدین» را بزنید.")),
        )

    private fun toPost(j: JSONObject, query: String, now: Long): Pair<JobPosting, JobDetail>? {
        val text = j.optString("text").trim()
        if (text.length < 40 || !isHiring(text) || !hasWords(text, query)) return null
        val author = j.optString("author").trim().ifEmpty { "لینکدین" }
        val shownAge = ageDays(j.optString("age"))
        // Ids are matched to posts by order; one whose time disagrees with the post's own age isn't its id.
        val activity = j.optString("activity").takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            ?.takeIf { a -> shownAge == null || kotlin.math.abs(((now - (a.toLong() shr 22)) / DAY).toInt() - shownAge) <= 2 }
        val id = "post-" + (activity ?: (author + text.take(120)).hashCode().toUInt().toString())
        val profile = j.str("profile")
        val url = activity?.let { "https://www.linkedin.com/feed/update/urn:li:activity:$it/" } ?: profile ?: "https://www.linkedin.com/"
        val ageDays = activity?.let { ((now - (it.toLong() shr 22)) / DAY).toInt() } ?: shownAge
        val posted = ageDays?.let { PersianText.toPersianDigits(if (it <= 0) "امروز" else if (it == 1) "دیروز" else "$it روز پیش") }
        val title = text.lines().map { clean(it) }.firstOrNull { it.length >= 8 }?.take(90) ?: "پست استخدام"
        val headline = j.str("headline")
        val job = JobPosting(
            siteId = site.id, id = id, title = title, company = author,
            details = listOfNotNull("پست لینکدین", headline?.take(70)),
            postedAgo = posted, url = url,
        )
        val detail = JobDetail(
            title = title, company = author, logoUrl = null,
            facts = listOfNotNull(
                JobDetail.Fact("نوشتهٔ", author),
                headline?.let { JobDetail.Fact("عنوان نویسنده", it) },
                posted?.let { JobDetail.Fact("انتشار", it) },
            ),
            sections = listOf(JobDetail.Section("متن پست", text)),
            about = profile?.takeIf { "/company/" in it }?.let { JobDetail.CompanyAbout(companyPage = it.substringBefore('?')) },
        )
        return job to detail
    }

    // ---- plumbing -------------------------------------------------------------------------------

    private suspend fun run(url: String, script: String, interactive: Boolean = true): JSONObject {
        val o = JSONObject(loader.extract(site, url, script, interactive))
        if (o.optBoolean("login")) throw LinkedInLoginRequired()
        return o
    }

    private fun JSONObject.items(): List<JSONObject> = (optJSONArray("items") ?: JSONArray()).let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
    private fun JSONObject.str(k: String) = optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }

    companion object {
        private const val KEY_POSTS = "posts_on"
        private const val KEY_COMPANY = "company:"
        private const val KEY_IDS = "ids:"
        private const val KEY_MISS = "miss:"
        private const val KEY_MANUAL = "manual:"
        private const val MEMO_MS = 30 * 60 * 1000L

        /** HR, recruiting and talent people, in English and Persian (quoted Persian phrases made LinkedIn find no one). */
        const val HR_KEYWORDS = "recruiter OR talent OR \"human resources\" OR HR OR منابع OR جذب"

        private val ROLE_NOISE = setOf(
            "استخدام", "نیازمند", "دعوت", "به", "همکاری", "با", "از", "در", "یک", "نفر", "فوری", "ارشد", "جونیور", "سنیور", "مسلط", "آشنا",
            "تمام", "وقت", "تمام‌وقت", "پاره", "پاره‌وقت", "دورکاری", "حضوری", "تهران", "کرج", "اصفهان", "مشهد", "شیراز", "تبریز", "قم", "اهواز", "رشت",
            "senior", "junior", "sr", "jr", "mid", "level", "midlevel", "intern", "remote", "hybrid", "onsite", "full", "time", "fulltime", "part",
            "parttime", "hiring", "urgent", "we", "are", "is", "the", "a", "an", "for", "at", "in", "to", "and", "of", "with", "needed", "wanted", "i", "ii", "iii",
        )

        private val ROLE_GENERIC = setOf("developer", "engineer", "engineering", "programmer", "software", "development", "specialist", "expert", "dev", "staff", "team", "member", "consultant")
        private val ROLE_STOP = setOf("senior", "junior", "lead", "head", "chief", "mid", "level", "of", "and", "the", "at", "for", "in", "sr", "jr", "ii", "iii")

        /**
         * Whether a person's search line («Past: Software Engineer at Acme Co - …») shows they held
         * [role] at the company: a word of the role before « at », and one of [companyNames] after it.
         * LinkedIn matches keywords anywhere in a profile, so without this a past employee who only
         * mentioned the word in a description is listed too.
         */
        fun heldRole(match: String?, role: String, companyNames: List<String>, headline: String? = null): Boolean {
            val all = role.lowercase().split(Regex("""[^\p{L}\p{N}+#]+""")).filter { it.length >= 2 && it !in ROLE_STOP }
            // «Android developer»: «android» decides; «developer» alone would take every developer.
            val words = all.filter { it !in ROLE_GENERIC }.ifEmpty { all }
            fun hasRole(text: String) = words.isEmpty() || words.any { w -> Regex("""(^|[^\p{L}])${Regex.escape(w)}""").containsMatchIn(text.lowercase()) }
            val m = match?.trim().orEmpty()
            // No «where found» line: LinkedIn already kept only past employees, so their headline decides.
            if (m.isEmpty()) return headline != null && hasRole(headline)
            if (!m.startsWith("Past:", ignoreCase = true)) return false
            val body = m.substring(5).trim()
            val at = body.indexOf(" at ").takeIf { it > 0 } ?: return false
            val title = body.substring(0, at)
            val org = squash(body.substring(at + 4).substringBefore(" - ").substringBefore(" · "))
            val roleOk = hasRole(title)
            val names = companyNames.flatMap { it.split('|') }.map { squash(it) }.filter { it.length >= 3 }
            val orgOk = names.isEmpty() || names.any { n -> n in org || (org.length >= 3 && org in n) }
            return roleOk && orgOk
        }

        /**
         * The role's words joined with OR («software OR development»): LinkedIn otherwise wants every
         * word together and finds almost no past employee; [heldRole] then keeps the right ones.
         */
        fun anyRoleWord(role: String): String =
            role.lowercase().split(Regex("""[^\p{L}\p{N}+#]+""")).filter { it.length >= 2 && it !in ROLE_STOP }.distinct()
                .joinToString(" OR ").ifBlank { role }

        /** A company page link as the user pasted it («linkedin.com/company/x/about?…», with or without https) → «https://www.linkedin.com/company/x/»; null if it isn't one. */
        fun companyUrl(text: String): String? {
            val m = Regex("""linkedin\.com/company/([^/?#\s]+)""", RegexOption.IGNORE_CASE).find(text.trim()) ?: return null
            return "https://www.linkedin.com/company/${m.groupValues[1]}/"
        }

        /**
         * A job title cut to the words LinkedIn's people search can match: no brackets, city, seniority,
         * «استخدام» or the part after a dash, at most three words. LinkedIn ANDs every keyword, so
         * a whole ad title finds almost no one.
         */
        fun roleWords(title: String): String {
            val main = title.replace(Regex("""\(.*?\)|\[.*?\]|«|»|"|!"""), " ")
                .split(Regex("""\s[-–—|/@:]\s|[،,|:]""")).map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
            return main.split(Regex("\\s+")).map { it.trim('.', '-', '–', '/') }
                .filter { it.isNotEmpty() && it.lowercase() !in ROLE_NOISE && it.length > 1 }
                .take(3).joinToString(" ")
        }
        private fun squash(t: String) = t.lowercase().filter { it.isLetterOrDigit() }
        fun profileBase(url: String) = "https://www.linkedin.com/in/" + url.substringAfter("/in/").trim('/').substringBefore('/').substringBefore('?')
        private const val DAY = 24 * 60 * 60 * 1000L
        private val PERSIAN = Regex("[\\u0600-\\u06FF]")

        /** Signs of a job offer; a post needs two different ones (one «استخدام» alone is often just talk). */
        private val HIRING_SIGNS = listOf(
            """\bhiring\b""", "استخدام",
            """(موقعیت|فرصت)(\u200c?های?)?[_ \u200c]?(شغلی|همکاری|کارآموزی)|open (position|role)|vacanc|internship""",
            "دعوت به همکاری|جذب نیرو|فراخوان جذب|نیازمندیم",
            "رزومه|\\bcv\\b|resume",
            "بپیوندید|join (our|the) team",
            "به دنبال .{0,40}هستیم|(we're|we are) looking for|looking for (a|an) ",
            "\\bapply\\b|ارسال درخواست|حقوق|salary",
            "تمام[\u200c ]?وقت|پاره[\u200c ]?وقت|دورکاری|حضوری|full[- ]time|part[- ]time|remote",
        ).map { Regex(it, RegexOption.IGNORE_CASE) }
        private val SEEKING = Regex(
            """open to work|#opentowork|i'?m (currently )?(seeking|looking for (a |new )?(job|role|opportunit))|actively (seeking|looking)|جویای کار|به دنبال (فرصت|کار) (جدید|شغلی)""",
            RegexOption.IGNORE_CASE,
        )

        /** A post that offers a job, not one asking for one. */
        fun isHiring(text: String) = HIRING_SIGNS.count { it.containsMatchIn(text) } >= 2 && !SEEKING.containsMatchIn(text)

        private fun norm(t: String) = t.replace('ي', 'ی').replace('ك', 'ک').replace('\u200c', ' ').lowercase().trim()

        fun hasWords(text: String, query: String): Boolean {
            val b = norm(text)
            return norm(query).split(Regex("\\s+")).filter { it.isNotBlank() }.all { b.contains(it) }
        }

        /** LinkedIn's short ages: «16m», «3h», «6d», «2w», «1mo», «1y». */
        fun ageDays(age: String): Int? {
            val m = Regex("""^(\d+)(s|m|h|d|w|mo|y)$""").find(age.trim()) ?: return null
            val n = m.groupValues[1].toInt()
            return when (m.groupValues[2]) { "s", "m", "h" -> 0; "d" -> n; "w" -> n * 7; "mo" -> n * 30; else -> n * 365 }
        }

        private fun clean(s: String) = s.replace(Regex("[\\p{So}\\p{Cn}\\uFE0F\\u200D*_~|#]+"), " ").replace(Regex("\\s+"), " ").trim().trim('-', ':', '،', '•')

        /**
         * An English name to look the company up by: its website's name (digikala.com → digikala),
         * else its name when that is already Latin.
         */
        fun guessQuery(name: String?, website: String?): String {
            val host = website?.let { Regex("""^(?:https?://)?(?:www\.)?([^/:?#]+)""").find(it.trim())?.groupValues?.get(1) }
            val fromSite = host?.split('.')?.let { parts -> parts.getOrNull(parts.size - 2)?.takeIf { parts.size >= 2 && it.length > 2 && it !in setOf("co", "com", "org") } ?: parts.firstOrNull() }
            return fromSite ?: name?.trim().orEmpty()
        }

        /** Signed out (login wall) or a security check; every script starts with it. */
        private const val GATE = """
          var path = window.location.pathname;
          if (/^\/(login|uas|authwall|signup)/.test(path)) return JSON.stringify({ challenge: false, login: true });
          if (/^\/checkpoint/.test(path)) return JSON.stringify({ challenge: true });
          function lines(el) { return el.innerText.split('\n').map(function (s) { return s.replace(/[\u200b\u200e\u200f\ufeff]/g, '').trim(); }).filter(Boolean); }
          function photoOf(img) {
            if (!img) return '';
            var u = [img.currentSrc, img.src, img.getAttribute('data-delayed-url'), (img.getAttribute('srcset') || '').split(' ')[0]].filter(function (x) { return x && /^https/.test(x); })[0];
            if (!u || /ghost-person|static\.licdn\.com\/aero-v1\/sc\/h\//.test(u)) return '';
            return u;
          }
          function top(main) {
            return Array.prototype.filter.call(main.querySelectorAll('[role=listitem], li'), function (li) {
              return !li.parentElement.closest('[role=listitem], li');
            });
          }
        """

        private const val MONTHS = "(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)"
        private val DATE_LINE = Regex("""^($MONTHS )?\d{4}\s*[-–]\s*(Present|($MONTHS )?\d{4})(\s*·.*)?$""")
        private val ME_SCRIPT = """
            (function () {
              $GATE
              var p = location.pathname;
              return JSON.stringify({ challenge: false, pending: !/^\/in\/[^\/]+/.test(p) || /^\/in\/me\/?$/.test(p), url: location.href });
            })()
        """.trimIndent()

        /**
         * A person's comments page: each feed item is someone's post with the person's comment under
         * it. Read as text: the post's author is the first line, the comment follows the last line with
         * the person's own name, after its «· Follow · 4h · headline» lines.
         */
        private val COMMENTS_SCRIPT = """
            (function () {
              $GATE
              var main = document.querySelector('main');
              if (!main) return JSON.stringify({ challenge: false, pending: true });
              // «Activity | Ali Akbari | LinkedIn»: the person's name as LinkedIn writes it over their comments.
              var tp = document.title.split('|').map(function (s) { return s.trim(); });
              var me = tp.length >= 3 ? tp[tp.length - 2] : '';
              var TIME = /^\d+\s*(s|m|h|d|w|mo|yr)$/;
              var END = /^(Show translation|See translation|Load more comments|Load previous replies|\d+ reactions?|\d+ repl(y|ies)|Like|Reply|\d+)$/;
              var POST_END = /^(Like|Comment|Repost|Send|Most relevant|Most recent|Add a comment…?|Load more comments|Load previous comments)$/;
              var POST_SKIP = /^(Follow|Following|Connect|Message|Edited|Show translation|See translation|…\s*more|more|Show less|Visible to anyone.*|Only connections can comment.*|\d[\d,]*( reactions?| comments?| reposts?)?|\d+(st|nd|rd|th)\+?|.+ and \d[\d,]* others?)$/i;
              var items = [];
              var feed = Array.prototype.filter.call(main.querySelectorAll('[role=listitem], li'), function (li) {
                return !li.parentElement.closest('[role=listitem], li') && /Feed post/.test(li.innerText);
              });
              // Expand truncated posts once so the user can read the full post text in the app.
              var clicked = false;
              feed.forEach(function (li) {
                Array.prototype.forEach.call(li.querySelectorAll('button'), function (b) {
                  if (/^…\s*more$/.test(b.innerText.trim()) && !b.dataset.careear) { b.dataset.careear = '1'; b.click(); clicked = true; }
                });
              });
              if (clicked) return JSON.stringify({ challenge: false, pending: true });
              feed.forEach(function (li) {
                var ls = lines(li).filter(function (l) { return l !== '·' && l !== 'Feed post'; });
                var at = -1;
                for (var i = ls.length - 1; i > 0; i--) if (me && ls[i] === me) { at = i; break; }
                if (at < 0) return;
                var j = at + 1;
                while (j < ls.length && (/^(Follow|Connect|Message|Following|Author)\b/.test(ls[j]) || /^(Follow|Invite) /.test(ls[j]))) j++;
                var ago = TIME.test(ls[j] || '') ? ls[j++] : '';
                if (j < ls.length && !END.test(ls[j]) && ls.length - j > 1) j++; // their headline
                var text = [];
                for (; j < ls.length && !END.test(ls[j]); j++) text.push(ls[j]);
                var author = ls[0] || '';
                var t0 = ls.findIndex(function (l) { return TIME.test(l); });
                var postLines = [];
                var postSlice = ls.slice(t0 >= 0 ? t0 + 1 : 1, at);
                for (var k = 0; k < postSlice.length; k++) {
                  var pl = postSlice[k];
                  if (POST_END.test(pl)) break;
                  if (POST_SKIP.test(pl)) continue;
                  postLines.push(pl);
                }
                var post = postLines.join('\n').trim();
                var link = li.querySelector('a[href*="/feed/update/"]');
                items.push({ author: author, post: post, postUrl: link ? link.href.split('?')[0] : '', text: text.join('\n'), ago: ago });
              });
              var none = /hasn.t (posted|commented)|No (comments|activity)|Nothing to see/i.test(main.innerText);
              return JSON.stringify({ challenge: false, pending: !items.length && !none && feed.length === 0, items: items.slice(0, 15) });
            })()
        """.trimIndent()

        /** Skills from the skills page: short lines, without the endorsements, places and headings around them. */
        fun parseSkills(lines: List<String>): List<String> = lines.map { it.trim() }
            .filter { l ->
                l.length in 2..50 && !l.any { it.isDigit() } && " at " !in l && !NOISE.matches(l) &&
                    !Regex("""(?i)endorse|skills?$|^(all|industry knowledge|tools & technologies|interpersonal skills|other skills|languages)$|passed linkedin|assessment|experience(s)? (at|across)""").containsMatchIn(l)
            }.distinct().take(40)

        private val NOISE = Regex("""^(Present|…\s*see more|see more|Show all.*|Skills:.*|.*\+\d+ skills?|Logo|.* logo|About…?|About\.\.\.)$""", RegexOption.IGNORE_CASE)

        /**
         * The experience page's text as positions: each date line («Aug 2025 - Present · 1 yr»)
         * has the title and «company · Full-time» above it, and the place and description below.
         * Under a company with several roles the line above is only the title.
         */
        /** Gives each position its company's logo, matched by the company's name. */
        fun withLogos(items: List<LinkedInExperience>, logos: JSONObject?): List<LinkedInExperience> {
            if (logos == null || logos.length() == 0) return items
            val byName = logos.keys().asSequence().associate { squash(it) to logos.optString(it) }
            return items.map { e -> e.org?.let { byName[squash(it)] }?.let { e.copy(logo = it) } ?: e }
        }

        private val FOOTER = Regex("""^(Accessibility|Talent Solutions|Community Guidelines|Careers|Marketing Solutions|Privacy & Terms|Ad Choices|Advertising|Sales Solutions|Mobile|Small Business|Safety Center|Questions\?|Select language|LinkedIn Corporation ©.*)$""")

        /** The page's text up to LinkedIn's footer links («Accessibility», «Talent Solutions», …). */
        fun cutFooter(lines: List<String>): List<String> {
            val i = lines.indices.firstOrNull { k -> FOOTER.matches(lines[k].trim()) && lines.drop(k).take(6).count { FOOTER.matches(it.trim()) } >= 2 }
            return if (i == null) lines else lines.take(i)
        }

        fun parseExperience(arr: JSONArray?): List<LinkedInExperience> {
            val l = cutFooter(arr?.let { a -> (0 until a.length()).map { a.optString(it).trim() } }.orEmpty()).filter { it.isNotEmpty() && !NOISE.matches(it) }
            val dates = l.indices.filter { DATE_LINE.matches(l[it]) }
            val heads = ArrayList<Int>()
            var groupOrg: String? = null
            val found = dates.map { i ->
                val a1 = l.getOrNull(i - 1).orEmpty()
                val a2 = l.getOrNull(i - 2)
                val prevDate = heads.lastOrNull()?.let { dates[heads.size - 1] } ?: -1
                val free = a2 != null && i - 2 > prevDate
                // A company with several roles: «Company», «Full-time · 6 yrs 5 mos» (or just «12 yrs»), maybe its place, then the first role.
                val group = (i - 2 downTo prevDate + 2).firstOrNull { isDuration(l[it]) }
                val (title, org, start) = when {
                    group != null -> { groupOrg = l[group - 1]; Triple(a1, groupOrg, group - 1) }
                    " · " in a1 -> Triple(a2.orEmpty(), a1.substringBefore(" · "), i - 2)
                    // Two lines since the last role: «title, company» starts a new one; «place, title» is the group's next role.
                    free && a2!!.length < 70 && !a2.endsWith('.') && (i - 2 > prevDate + 1 || !looksPlace(a2)) -> { groupOrg = null; Triple(a2, a1, i - 2) }
                    else -> Triple(a1, groupOrg, i - 1)
                }
                heads += start
                Triple(i, title, org)
            }
            return found.mapIndexed { n, (i, title, org) ->
                val end = heads.getOrNull(n + 1) ?: l.size
                val after = if (i + 1 < end) l.subList(i + 1, end) else emptyList()
                val place = after.firstOrNull()?.takeIf { it.length < 70 && (',' in it || PLACE_HINT.containsMatchIn(it)) }
                val desc = after.drop(if (place != null) 1 else 0).joinToString("\n").take(700).ifBlank { null }
                LinkedInExperience(title, org?.ifBlank { null }, l[i], place, desc)
            }.filter { it.title.isNotBlank() }
        }

        private val DURATION = Regex("""^((Full-time|Part-time|Self-employed|Freelance|Contract|Internship|Apprenticeship|Seasonal|Permanent) · )?(\d+ yrs?)?\s*(\d+ mos?)?$""", RegexOption.IGNORE_CASE)
        private fun looksPlace(s: String) = s.length < 70 && (',' in s || PLACE_HINT.containsMatchIn(s))

        private fun isDuration(s: String) = s.any(Char::isDigit) && DURATION.matches(s)
        private val PLACE_HINT = Regex("Remote|Hybrid|On-site|Greater|Area|Iran|Tehran", RegexOption.IGNORE_CASE)

        /** The education page's text: school, degree, years. */
        fun parseEducation(arr: JSONArray?): List<LinkedInEducation> {
            val l = cutFooter(arr?.let { a -> (0 until a.length()).map { a.optString(it).trim() } }.orEmpty()).filter { it.isNotEmpty() && !NOISE.matches(it) }
            val dates = l.indices.filter { DATE_LINE.matches(l[it]) }
            val out = dates.map { i ->
                val a1 = l.getOrNull(i - 1).orEmpty(); val a2 = l.getOrNull(i - 2)
                if (a2 != null && a2.length < 90 && dates.none { it == i - 2 }) LinkedInEducation(a2, a1, l[i]) else LinkedInEducation(a1, null, l[i])
            }
            // Schools listed without years.
            return out.ifEmpty { l.take(6).filter { it.length < 90 }.map { LinkedInEducation(it, null, null) } }
        }

        /** The company's home page: header, the headcount chart (Highcharts' own data), growth and recent hires. */
        private val HOME_SCRIPT = """
            (function () {
              $GATE
              var main = document.querySelector('main');
              var h1 = main && main.querySelector('h1');
              if (!h1) return JSON.stringify({ challenge: false, pending: true });
              var st = window.__careearCo || (window.__careearCo = { tries: 0 });
              st.tries++;
              var t = main.innerText;
              var gated = /hiring trends|Growth trends/.test(t);
              var charts = (window.Highcharts && window.Highcharts.charts || []).filter(function (c) { return c && c.series && c.series.length; });
              // The insights load as they scroll into view: step down the page until the chart is drawn.
              if (!charts.length && st.tries < (gated ? 20 : 12)) {
                window.scrollBy(0, 700);
                Array.prototype.forEach.call(document.querySelectorAll('main, #workspace, .scaffold-layout__main'), function (e) { e.scrollTop += 700; });
                return JSON.stringify({ challenge: false, pending: true });
              }
              var ls = lines(main);
              var name = h1.innerText.trim();
              var i0 = ls.indexOf(name); if (i0 < 0) i0 = 0;
              var head = ls.slice(i0 + 1, i0 + 6);
              var meta = head.filter(function (l) { return /followers|employees/.test(l); })[0] || '';
              var tagline = head[0] && head[0] !== meta && !/works here|Follow/.test(head[0]) ? head[0] : '';
              var followers = (meta.match(/([\d.,]+K?M?)\s+followers/) || [])[0] || '';
              var employees = (meta.match(/[\d,+–-]+\s+employees/) || [])[0] || '';
              var rest = meta.replace(followers, '').replace(employees, '').trim();
              var after = function (label) { var k = ls.indexOf(label); return k >= 0 ? ls[k + 1] || '' : ''; };
              var growth = (t.match(/Growth trends\s+([\d.,]+%)/) || [])[1] || '';
              var hc = [];
              if (charts.length) charts[0].series[0].points.forEach(function (p) { hc.push([new Date(p.x).toISOString().slice(0, 7), p.y]); });
              var logo = main.querySelector('img[alt*="logo"]');
              var recentSec = Array.prototype.filter.call(main.querySelectorAll('section'), function (s) { return /Recent hires/.test(s.innerText); })[0];
              var photos = recentSec ? Array.prototype.map.call(recentSec.querySelectorAll('img'), function (i) { return photoOf(i); }).filter(Boolean) : [];
              var recentPeople = [];
              if (recentSec) {
                var seenP = {};
                function cleanAlt(s) {
                  return (s || '').replace(/^(View|Photo of|Profile photo of)\s+/i, '').replace(/[’']s profile.*$/i, '').replace(/,\s*(graphic|photo).*$/i, '').trim();
                }
                Array.prototype.forEach.call(recentSec.querySelectorAll('a[href*="/in/"]'), function (a) {
                  var u = a.href.split('?')[0];
                  if (seenP[u]) return;
                  seenP[u] = true;
                  var im = a.querySelector('img');
                  var lsA = lines(a);
                  var nm = lsA[0] || cleanAlt(im && im.alt) || cleanAlt(a.getAttribute('aria-label')) || '';
                  recentPeople.push({ name: nm, url: u, photo: photoOf(im), headline: lsA[1] || '' });
                });
                if (!recentPeople.length) {
                  Array.prototype.forEach.call(recentSec.querySelectorAll('img'), function (im) {
                    var ph = photoOf(im);
                    var nm = cleanAlt(im.alt);
                    if ((ph || nm) && !seenP[nm || ph]) {
                      seenP[nm || ph] = true;
                      recentPeople.push({ name: nm, url: '', photo: ph, headline: '' });
                    }
                  });
                }
              }
              return JSON.stringify({ challenge: false, name: name, tagline: tagline, industry: '', place: rest, followers: followers, employees: employees,
                logo: logo ? logo.src : '', growth: growth, recentHires: after('Recent hires'), recentPhotos: photos.slice(0, 5), recentPeople: recentPeople.slice(0, 8), headcount: hc });
            })()
        """.trimIndent()

        /** The about page: overview, the facts list, members and locations. */
        private val ABOUT_SCRIPT = """
            (function () {
              $GATE
              var main = document.querySelector('main');
              if (!main || !main.querySelector('dt')) return JSON.stringify({ challenge: false, pending: true });
              var facts = {};
              main.querySelectorAll('dt').forEach(function (d) {
                var dd = d.nextElementSibling; while (dd && dd.tagName !== 'DD') dd = dd.nextElementSibling;
                if (dd) facts[d.innerText.trim()] = dd.innerText.trim().split('\n')[0].trim();
              });
              var t = main.innerText;
              var ov = '';
              var a = t.indexOf('Overview\n'); var firstDt = main.querySelector('dt').innerText.trim();
              if (a >= 0) { var b = t.indexOf('\n' + firstDt + '\n', a); ov = t.slice(a + 9, b > a ? b : a + 4000).trim(); }
              var members = (t.match(/[\d,]+ associated members/) || [])[0] || '';
              var locs = [];
              var li = t.search(/Locations \(\d+\)/);
              if (li >= 0) t.slice(li).split('\n').slice(1).map(function (s) { return s.trim(); }).forEach(function (s) {
                if (s && !/^(Primary|Headquarters|Get directions.*|Show more.*|Loading map.*)$/.test(s) && locs.length < 12 && s.length < 120) locs.push(s);
              });
              return JSON.stringify({ challenge: false, facts: facts, overview: ov, members: members, locations: locs });
            })()
        """.trimIndent()

        /** The people page's «Where they live», «What they do», …: steps the carousel through all its pages. */
        private val FACETS_SCRIPT = """
            (function () {
              $GATE
              var main = document.querySelector('main');
              if (!main || !/associated members/.test(main.innerText)) return JSON.stringify({ challenge: false, pending: true });
              var st = window.__careearFacets || (window.__careearFacets = { facets: {}, order: [], steps: 0 });
              var TITLES = ['Where they live', 'Where they studied', 'What they do', 'What they are skilled at', 'What they studied', 'How you are connected'];
              var t = main.innerText;
              var a = t.indexOf('associated members'), b = t.indexOf('People you may know');
              var ls = t.slice(a, b > a ? b : undefined).split('\n').map(function (s) { return s.trim(); }).filter(Boolean);
              var cur = null;
              ls.forEach(function (l) {
                if (TITLES.indexOf(l) >= 0) { cur = l; if (!st.facets[l]) { st.facets[l] = []; st.order.push(l); } return; }
                var m = l.match(/^([\d,]+)\s+(.+)$/);
                if (cur && m && st.facets[cur].length < 6 && !st.facets[cur].some(function (x) { return x.label === m[2]; }))
                  st.facets[cur].push({ count: parseInt(m[1].replace(/,/g, ''), 10), label: m[2].replace(/\s*toggle (on|off)\s*/g, '').trim() });
              });
              var pg = t.match(/Page (\d+) of (\d+)/);
              var last = !pg || pg[1] === pg[2];
              if (!last && st.steps < 8) {
                var sec = Array.prototype.filter.call(main.querySelectorAll('section'), function (s) { return /associated members/.test(s.innerText); })[0] || main;
                var next = Array.prototype.filter.call(sec.querySelectorAll('button'), function (x) { return x.innerText.trim() === 'Next' || /Next/.test(x.getAttribute('aria-label') || ''); })[0];
                if (next) { st.steps++; next.click(); return JSON.stringify({ challenge: false, pending: true }); }
              }
              return JSON.stringify({ challenge: false, facets: st.order.map(function (k) { return { title: k, items: st.facets[k] }; }) });
            })()
        """.trimIndent()

        /** A profile's top card and About. */
        private val PROFILE_SCRIPT = """
            (function () {
              $GATE
              var main = document.querySelector('main');
              var h = main && (main.querySelector('h1') || main.querySelector('h2'));
              if (!h || !/connections|followers/.test(main.innerText.slice(0, 3000))) return JSON.stringify({ challenge: false, pending: true });
              var sec = main.querySelector('section') || main;
              var ls = lines(sec).slice(0, 30);
              var name = h.innerText.trim().split('\n')[0];
              var i0 = ls.indexOf(name); var top = ls.slice(i0 + 1);
              var degree = '', pronouns = '', headline = '', company = '', place = '', followers = '', connections = '', hiring = '';
              var k = 0;
              if (top[k] && !/^·/.test(top[k]) && top[k].length < 25 && /\//.test(top[k])) { pronouns = top[k]; k++; }
              if (top[k] && /^·\s*(1st|2nd|3rd)/.test(top[k])) { degree = top[k].replace(/^·\s*/, ''); k++; }
              headline = top[k] || ''; k++;
              var restTop = top.slice(k);
              restTop.forEach(function (l, j) {
                if (!followers && /followers$/.test(l)) followers = l;
                if (/^\d[\d,+]*$/.test(l) && restTop[j + 1] === 'connections') connections = l + ' connections';
                if (/^Hiring:/.test(l)) hiring = l;
              });
              var ci = restTop.indexOf('Contact info');
              var pre = restTop.slice(0, ci >= 0 ? ci : 3).filter(function (l) { return l !== '·'; });
              if (pre.length >= 2) { company = pre[0]; place = pre[1]; } else if (pre.length === 1) place = pre[0];
              var about = '';
              Array.prototype.forEach.call(main.querySelectorAll('section'), function (s) {
                var hh = s.querySelector('h2');
                if (hh && hh.innerText.trim().split('\n')[0] === 'About') about = lines(s).slice(1).filter(function (l) { return !/^(…\s*)?see more$/.test(l) && l !== 'About'; }).join('\n');
              });
              var pl = sec.querySelector('a[aria-label="Profile photo"] img, button[aria-label*="profile photo" i] img, .pv-top-card-profile-picture img');
              var plUrl = photoOf(pl);
              var img = plUrl ? pl : Array.prototype.filter.call(sec.querySelectorAll('img'), function (i) {
                if (i.closest('a[href*="connectionOf"], a[href*="facetConnectionOf"]')) return false;
                var u = photoOf(i);
                if (!u || /company-logo/.test(u) || !/framedphoto|displayphoto/.test(u)) return false;
                var alt = (i.alt || '').trim().toLowerCase();
                return i.width >= 96 || (alt && name && alt.indexOf(name.toLowerCase()) >= 0);
              })[0];
              return JSON.stringify({ challenge: false, name: name, pronouns: pronouns, degree: degree, headline: headline, company: company.split(' · ')[0].replace(/\s*\+\s*\d+ more$/, ''), place: place,
                followers: followers, connections: connections, hiring: hiring, about: about, photo: img ? photoOf(img) : '' });
            })()
        """.trimIndent()

        /** A profile's details page (experience, education): its text lines, up to the footer. */
        private val DETAILS_SCRIPT = """
            (function () {
              $GATE
              var main = document.querySelector('main');
              if (!main) return JSON.stringify({ challenge: false, pending: true });
              var ls = lines(main);
              var end = ls.length;
              for (var i = 1; i < ls.length; i++) if (/^(Questions\?|People you may know|More profiles for you|People also viewed|Who your viewers also viewed|Explore premium profiles|LinkedIn Corporation)/i.test(ls[i])) { end = i; break; }
              var want = (path.match(/details\/(\w+)/) || [])[1] || '';
              if (want && (ls[0] || '').toLowerCase() !== want) return JSON.stringify({ challenge: false, pending: true });
              var body = ls.slice(1, end);
              var ready = body.some(function (l) { return /\d{4}/.test(l); }) || /Nothing to see|No experience|No education/i.test(main.innerText);
              // Company logos, by the company's name in their alt text («Acme logo»); companies without a page have none.
              var logos = {};
              main.querySelectorAll('img').forEach(function (im) {
                var alt = (im.alt || '').trim(), src = im.currentSrc || im.src || '';
                if (/ logo$/i.test(alt) && /licdn\.com/.test(src)) logos[alt.replace(/ logo$/i, '').trim()] = src;
              });
              // Logos are drawn only when they come into view («data-dynamic-icon-loading» until then):
              // bring each into view and read again, a few times at most.
              var st = window.__careearLogos || (window.__careearLogos = { tries: 0, href: '' });
              if (st.href !== location.href) { st.href = location.href; st.tries = 0; }
              st.tries++;
              var loading = main.querySelectorAll('a[href*="/company/"] [data-dynamic-icon-loading]');
              loading.forEach(function (el) { try { el.scrollIntoView({ block: 'center' }); } catch (e) {} });
              var waitLogos = loading.length > 0 && st.tries < 10;
              if (!waitLogos) window.scrollTo(0, 0);
              return JSON.stringify({ challenge: false, pending: !ready || waitLogos, lines: body.slice(0, 400), logos: logos });
            })()
        """.trimIndent()

        private val COMPANIES_SCRIPT = """
            (function () {
              $GATE
              var main = document.querySelector('main');
              if (!main) return JSON.stringify({ challenge: false, pending: true });
              var seen = {}, items = [];
              main.querySelectorAll('a[href*="/company/"]').forEach(function (a) {
                var m = a.href.match(/linkedin\.com\/company\/([^\/?#]+)/);
                var name = a.innerText.trim().split('\n')[0].trim();
                if (!m || !name || seen[m[1]]) return;
                seen[m[1]] = true;
                var box = a.closest('[role=listitem], li') || a.querySelector('[role=listitem], li') || a.parentElement;
                var ls = lines(box).filter(function (l) { return l !== name && !/^(Follow|Following)$/.test(l); });
                var img = box.querySelector('img');
                items.push({ name: name, url: 'https://www.linkedin.com/company/' + m[1] + '/',
                  industry: ls[0] || '', followers: (ls.filter(function (l) { return /followers/.test(l); })[0] || '').split('·').pop().trim(),
                  logo: img ? img.src : '' });
              });
              var done = items.length > 0 || /No results|result/.test(main.innerText.slice(0, 400));
              return JSON.stringify({ challenge: false, pending: !done, items: items.slice(0, 10) });
            })()
        """.trimIndent()

        private val IDS_SCRIPT = """
            (function () {
              $GATE
              var ids = [];
              // The «employees» link lists every page of the company; «N connections work here» only the main one.
              document.querySelectorAll('a[href*="currentCompany="]').forEach(function (a) {
                try { var l = JSON.parse(new URL(a.href).searchParams.get('currentCompany')); if (l.length > ids.length) ids = l; } catch (e) {}
              });
              if (!ids.length) {
                var m = document.documentElement.innerHTML.match(/organizationDashCompaniesByUniversalName[^\]]*?fsd_company:(\d+)/);
                if (m) ids = [m[1]];
              }
              return JSON.stringify({ challenge: false, pending: !ids.length, ids: ids });
            })()
        """.trimIndent()

        private val PEOPLE_SCRIPT = """
            (function () {
              $GATE
              var main = document.querySelector('main');
              if (!main) return JSON.stringify({ challenge: false, pending: true });
              var items = [];
              top(main).forEach(function (li) {
                var named = Array.prototype.filter.call(li.querySelectorAll('a[href*="/in/"]'), function (a) { return a.innerText.trim(); })[0];
                if (!named) return;
                var name = named.innerText.trim().split('\n')[0].replace(/\s*•.*$/, '').trim();
                var degree = (li.innerText.match(/•\s*(1st|2nd|3rd\+?)/) || [])[1] || '';
                var rest = lines(li).filter(function (l) {
                  return l.indexOf(name) !== 0 && !/^•\s*(1st|2nd|3rd)/.test(l) && !/^(Connect|Follow|Message|Pending|View my services)$/.test(l)
                    && !/mutual connection|followers|is a mutual|^·/.test(l);
                });
                var profileUrl = named.href.split('?')[0];
                var img = Array.prototype.filter.call(li.querySelectorAll('img'), function (i) {
                  if (i.closest('a[href*="connectionOf"], a[href*="facetConnectionOf"]')) return false;
                  var u = photoOf(i);
                  if (!u || /company-logo/.test(u)) return false;
                  var a = i.closest('a[href*="/in/"]');
                  if (a && a.href.split('?')[0] === profileUrl) return true;
                  var alt = (i.alt || '').trim().toLowerCase();
                  return alt && name && (alt === name.toLowerCase() || alt.indexOf(name.toLowerCase()) === 0) && (i.width === 0 || i.width >= 40);
                })[0] || null;
                var match = rest.filter(function (l) { return /^(Current|Past):/.test(l); })[0] || '';
                rest = rest.filter(function (l) { return !/^(Current|Past):/.test(l); });
                items.push({ name: name, degree: degree, headline: rest[0] || '', place: rest[1] || '', match: match,
                  url: profileUrl, photo: photoOf(img) });
              });
              var none = /No results found/.test(main.innerText.slice(0, 600));
              var hasNext = !!document.querySelector('[data-testid="pagination-controls-next-button-visible"]');
              // Photos and the «Current:» line fill in a moment after the names: wait for them a little.
              var st = window.__careearPeople || (window.__careearPeople = { tries: 0, href: '' });
              if (st.href !== location.href) { st.href = location.href; st.tries = 0; }
              st.tries++;
              var filled = items.filter(function (p) { return p.photo; }).length >= Math.min(items.length, 3);
              // A keyword search also shows where each word was found («Past: … at …»): wait for those lines too.
              var lined = !/[?&]keywords=/.test(location.search) || items.filter(function (p) { return p.match; }).length >= Math.min(items.length, 3);
              var wait = items.length && (!filled || !lined) && st.tries < 8;
              return JSON.stringify({ challenge: false, pending: (!items.length && !none) || wait, hasNext: hasNext, items: items });
            })()
        """.trimIndent()

        /**
         * Clicks «Load more» a few times, opens each post's «… more», then reads the posts. Post
         * ids come from the page's own state in the order the posts are drawn; posts loaded later
         * have none there and keep their author's page as link.
         */
        private val POSTS_SCRIPT = """
            (function () {
              $GATE
              var main = document.querySelector('main');
              if (!main) return JSON.stringify({ challenge: false, pending: true });
              var st = window.__careearLi || (window.__careearLi = { clicks: 0, last: -1, still: 0 });
              var posts = top(main).filter(function (li) { return /^Feed post/.test(li.innerText.trim()); });
              var none = /No results found/.test(main.innerText.slice(0, 600));
              if (!posts.length && !none) return JSON.stringify({ challenge: false, pending: true });
              Array.prototype.forEach.call(main.querySelectorAll('button'), function (b) {
                if (/^…\s*more$/.test(b.innerText.trim()) && !b.dataset.careear) { b.dataset.careear = '1'; b.click(); }
              });
              var more = Array.prototype.filter.call(main.querySelectorAll('button'), function (b) { return b.innerText.trim() === 'Load more'; })[0];
              if (more && posts.length < 20 && st.clicks < 3) { st.clicks++; more.click(); st.still = 0; return JSON.stringify({ challenge: false, pending: true }); }
              st.still = posts.length === st.last ? st.still + 1 : 0;
              st.last = posts.length;
              if (st.still < 2) return JSON.stringify({ challenge: false, pending: true });
              var acts = [], seen = {};
              (document.documentElement.innerHTML.match(/reactionState-urn:li:activity:\d{15,}/g) || []).forEach(function (s) {
                var id = s.split(':').pop(); if (!seen[id]) { seen[id] = true; acts.push(id); }
              });
              var CONTROL = /^(Feed post|·|Follow|Following|Like|Comment|Repost|Send|Show translation|…\s*more|more|Show less|\d[\d,]*( comments?| reposts?)?|Only connections can comment.*)$/;
              var items = posts.map(function (li, i) {
                var ls = lines(li);
                var author = ls[1] || '';
                var ageAt = -1;
                for (var k = 0; k < ls.length; k++) if (/^\d+(s|m|h|d|w|mo|y)$/.test(ls[k])) { ageAt = k; break; }
                var after = ls.slice(ageAt + 1).filter(function (l) { return !CONTROL.test(l); });
                var link = li.querySelector('a[href*="/in/"], a[href*="/company/"]');
                // A company page's post has no author title: its text starts right after the age.
                var page = !!link && /\/company\//.test(link.href);
                return { author: author, age: ageAt >= 0 ? ls[ageAt] : '', headline: page ? '' : (after[0] || ''),
                  text: (page ? after : after.slice(1)).join('\n'), profile: link ? link.href.split('?')[0] : '', activity: acts[i] || '' };
              });
              return JSON.stringify({ challenge: false, items: items });
            })()
        """.trimIndent()
    }
}
