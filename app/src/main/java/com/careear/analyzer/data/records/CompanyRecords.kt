package com.careear.analyzer.data.records

import android.util.Log
import com.careear.analyzer.data.JobSite
import com.careear.analyzer.data.ai.AiClient
import com.careear.analyzer.data.ai.AiException
import com.careear.analyzer.data.ai.AiPrompt
import com.careear.analyzer.data.ai.ask
import com.careear.analyzer.data.knowledge.KnowledgePrompt
import com.careear.analyzer.data.profiles.ProfileCategory
import com.careear.analyzer.data.cache.JsonCache
import com.careear.analyzer.data.remote.WebPageLoader
import com.careear.analyzer.data.reviews.HttpClient
import com.careear.analyzer.data.util.PersianText
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

enum class RecordKind(val title: String, val about: String) {
    Codal("کدال", "سامانهٔ اطلاعیه‌های رسمی شرکت‌های بورسی: صورت‌های مالی، مجمع‌ها، تغییر مدیران و هر خبر مهمی که باید به سهام‌داران بگویند."),
    Gazette("روزنامهٔ رسمی", "جایی که هر شرکت ثبت‌شده باید تغییراتش را آگهی کند: تأسیس، تغییر مدیرعامل و هیئت‌مدیره، تغییر سرمایه و آدرس، انحلال."),
}

@Serializable
data class CodalCompany(val symbol: String, val name: String)

@Serializable
data class CodalLetter(
    val title: String,
    val company: String = "",
    val symbol: String = "",
    val sentAt: String? = null,
    val publishedAt: String? = null,
    val url: String? = null,
    val pdfUrl: String? = null,
)

@Serializable
data class GazetteAd(
    val title: String,
    val date: String? = null,
    val company: String? = null,
    val nationalId: String? = null,
    val city: String? = null,
    val text: String = "",
    val url: String? = null,
)

/** What one register says about a company, in one list. */
@Serializable
data class RecordList(
    val kind: RecordKind,
    /** The name the register knows it by, when found. */
    val matchedName: String? = null,
    val symbol: String? = null,
    val items: List<Item> = emptyList(),
    val total: Int = 0,
) {
    @Serializable
    data class Item(val title: String, val date: String? = null, val detail: String = "", val url: String? = null)
}

/** The AI's plain-language reading of a register's entries. */
@Serializable
data class RecordExplanation(
    val summary: String = "",
    val points: List<Point> = emptyList(),
    val verdict: String = "",
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
) {
    @Serializable
    data class Point(val title: String = "", val text: String = "", val tone: String = "neutral")
}

/**
 * Official registers about a company: Codal's disclosures (its JSON search API) and the
 * Official Gazette's registration notices. rrk.ir has no public API: it is an Oracle APEX app
 * that only answers inside a session, so its search runs in an off-screen page and only the
 * results come back. Both are cached for a day.
 */
class RecordsRepository(
    private val http: HttpClient,
    private val cache: JsonCache,
    private val loader: WebPageLoader,
    private val ai: AiClient,
    /** The user's knowledge base for a category's ads, as prompt text. */
    private val knowledge: (ProfileCategory) -> KnowledgePrompt.Block = { KnowledgePrompt.Block.EMPTY },
) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    suspend fun load(kind: RecordKind, company: String, fresh: Boolean = false): RecordList {
        val key = "records2:${kind.name}:${PersianText.normalizeName(company)}"
        if (!fresh) cache.get(key, RecordList.serializer())?.let { if (System.currentTimeMillis() - it.savedAt < DAY) return it.value }
        val list = when (kind) {
            RecordKind.Codal -> codal(company)
            RecordKind.Gazette -> gazette(company)
        }
        cache.put(key, RecordList.serializer(), list)
        return list
    }

    // ---- Codal ----

    private val codalHeaders = mapOf(
        "Accept" to "application/json, text/plain, */*",
        "Origin" to "https://codal.ir",
        "Referer" to "https://codal.ir/",
        "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36",
    )

    /** Every company Codal knows (a few thousand), kept for a week. */
    private suspend fun codalCompanies(): List<CodalCompany> {
        val key = "codal:companies"
        cache.get(key, ListSerializer(CodalCompany.serializer()))?.let { if (System.currentTimeMillis() - it.savedAt < 7 * DAY && it.value.isNotEmpty()) return it.value }
        val raw = http.get("https://search.codal.ir/api/search/v1/companies", codalHeaders)
        Log.i(TAG, "codal companies: ${raw.length} chars, starts ${raw.take(160)}")
        val list = parseCompanies(raw)
        if (list.isNotEmpty()) cache.put(key, ListSerializer(CodalCompany.serializer()), list)
        return list
    }

    private suspend fun codal(company: String): RecordList {
        val found = matchCompany(company, codalCompanies()) ?: return RecordList(RecordKind.Codal)
        // The same parameters codal.ir's own search sends (checked 2026-12): it now answers
        // HTTP 400 to FromDate/ToDate/YearEndToDate = -1, so those are left out.
        val q = linkedMapOf<String, Any>(
            "Audited" to true, "AuditorRef" to -1, "Category" to -1, "Childs" to true, "CompanyState" to -1, "CompanyType" to -1,
            "Consolidatable" to true, "IsNotAudited" to false, "Length" to -1, "LetterType" to -1, "Mains" to true,
            "NotAudited" to true, "NotConsolidatable" to true, "PageNumber" to 1, "Publisher" to false, "ReportingType" to -1,
            "Symbol" to found.symbol, "TracingNo" to -1,
        ).entries.joinToString("&") { (k, v) -> "$k=" + URLEncoder.encode(v.toString(), "UTF-8") }
        val raw = http.get("https://search.codal.ir/api/search/v2/q?$q&search=true", codalHeaders)
        Log.i(TAG, "codal letters for ${found.symbol}: ${raw.length} chars, starts ${raw.take(160)}")
        val (letters, total) = parseLetters(raw)
        return RecordList(
            RecordKind.Codal, found.name, found.symbol,
            letters.map { RecordList.Item(it.title, it.publishedAt ?: it.sentAt, it.company, it.url) }, total,
        )
    }

    // ---- Official Gazette ----

    private suspend fun gazette(company: String): RecordList {
        val full = PersianText.companyNameCandidates(company).firstOrNull { it.any { c -> c in '؀'..'ۿ' } }
            ?: company.substringBefore('|').trim()
        // Notices write «شرکت سهامی عام X», so a leading «شرکت» would miss the newest ones.
        val name = full.replace(Regex("^(شرکت|گروه|مجموعه|هلدینگ)\\s+"), "").trim().ifBlank { full }
        val raw = loader.extract(RRK, "https://rrk.ir/ords/r/rrs/rrs-front/home", gazetteScript(name), interactive = true)
        Log.i(TAG, "gazette for $name: ${raw.take(300)}")
        val o = JSONObject(raw)
        // Still pending when the wait ran out: the site was too slow, which isn't «nothing found».
        if (o.optBoolean("pending")) throw java.io.IOException("روزنامهٔ رسمی دیر جواب داد")
        val arr = o.optJSONArray("items") ?: JSONArray()
        val ads = (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { j ->
                GazetteAd(
                    title = j.optString("title").ifBlank { return@let null },
                    date = j.optString("date").takeIf { it.isNotBlank() },
                    company = j.optString("company").takeIf { it.isNotBlank() },
                    nationalId = j.optString("nationalId").takeIf { it.isNotBlank() },
                    city = j.optString("city").takeIf { it.isNotBlank() },
                    text = j.optString("text"),
                    url = j.optString("url").takeIf { it.startsWith("http") },
                )
            }
        }
        return RecordList(
            RecordKind.Gazette, ads.firstOrNull()?.company, null,
            ads.map { RecordList.Item(it.title, it.date, listOfNotNull(it.company, it.city, it.nationalId?.let { n -> "شناسهٔ ملی $n" }, it.text.take(400).takeIf(String::isNotBlank)).joinToString(" · "), it.url) },
            o.optInt("total", ads.size),
        )
    }

    // ---- AI ----

    /** The entries in plain words, for someone who has never read a financial filing. */
    suspend fun explain(list: RecordList, company: String): RecordExplanation {
        // Registers are about employers; the user's criteria for jobs (and the general ones) apply.
        val kb = knowledge(ProfileCategory.Employment)
        val key = "records-ai:${list.kind.name}:${PersianText.normalizeName(company)}:${list.items.firstOrNull()?.title.hashCode()}:${kb.text.hashCode()}"
        cache.get(key, RecordExplanation.serializer())?.let { return it.value }
        val answer = ai.ask(explainPrompt(list, company, kb))
        val r = runCatching { json.decodeFromString(RecordExplanation.serializer(), answer.json) }
            .getOrElse { throw AiException("پاسخ مدل با قالب خواسته‌شده جور نبود.") }
            .copy(promptTokens = answer.promptTokens, completionTokens = answer.completionTokens)
        cache.put(key, RecordExplanation.serializer(), r)
        return r
    }

    companion object {
        /** The plain-words reading of a register; the knowledge base after the system prompt. */
        fun explainPrompt(list: RecordList, company: String, knowledge: KnowledgePrompt.Block): AiPrompt {
            val user = buildString {
                appendLine("REGISTER: ${list.kind.title} — ${list.kind.about}")
                appendLine("COMPANY (as the user searched it): $company")
                list.matchedName?.let { appendLine("Name in the register: $it") }
                list.symbol?.let { appendLine("Stock symbol: $it") }
                appendLine("ENTRIES (${list.total} in total, latest first):")
                list.items.take(25).forEach { appendLine("- ${it.date.orEmpty()} | ${it.title} | ${it.detail.take(300)}") }
            }
            return AiPrompt(KnowledgePrompt.system(EXPLAIN_SYSTEM, knowledge), user, 1_200)
        }

        private const val TAG = "Records"
        private const val DAY = 24 * 60 * 60 * 1000L
        val RRK = JobSite("rrk", "روزنامهٔ رسمی", "rrk.ir", "https://rrk.ir/")

        /** Codal's list: objects with the symbol and name under short or long keys. */
        fun parseCompanies(raw: String): List<CodalCompany> {
            val arr = runCatching { JSONArray(raw) }.getOrNull()
                ?: runCatching { JSONObject(raw).let { it.optJSONArray("Companies") ?: it.optJSONArray("companies") ?: it.optJSONArray("data") } }.getOrNull()
                ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val sym = listOf("sy", "Symbol", "symbol").firstNotNullOfOrNull { o.optString(it).takeIf(String::isNotBlank) } ?: return@mapNotNull null
                val name = listOf("n", "Name", "name", "CompanyName").firstNotNullOfOrNull { o.optString(it).takeIf(String::isNotBlank) } ?: return@mapNotNull null
                CodalCompany(sym.trim(), name.trim())
            }
        }

        fun parseLetters(raw: String): Pair<List<CodalLetter>, Int> {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("Letters") ?: JSONArray()
            val letters = (0 until arr.length()).mapNotNull { i ->
                val l = arr.optJSONObject(i) ?: return@mapNotNull null
                fun s(k: String) = l.optString(k).takeIf { it.isNotBlank() && it != "null" }
                fun abs(u: String?) = u?.let { if (it.startsWith("http")) it else "https://codal.ir" + (if (it.startsWith("/")) it else "/$it") }
                CodalLetter(
                    title = s("Title") ?: return@mapNotNull null,
                    company = s("CompanyName").orEmpty(), symbol = s("Symbol").orEmpty(),
                    sentAt = s("SentDateTime")?.let(PersianText::toPersianDigits), publishedAt = s("PublishDateTime")?.let(PersianText::toPersianDigits),
                    url = abs(s("Url")), pdfUrl = abs(s("PdfUrl")),
                )
            }
            return letters to o.optInt("Total", letters.size)
        }

        /** The register's company for a job site's name: same name, else one name inside the other. */
        fun matchCompany(company: String, all: List<CodalCompany>): CodalCompany? {
            val names = PersianText.companyNameCandidates(company).map(::clean).filter { it.length >= 3 }
            if (names.isEmpty()) return null
            val byName = all.map { it to clean(it.name) }
            return byName.firstOrNull { (_, n) -> n in names }?.first
                ?: byName.filter { (_, n) -> names.any { q -> n.length >= 3 && (n.contains(q) || q.contains(n)) } }
                    .minByOrNull { (_, n) -> n.length }?.first
        }

        private fun clean(s: String) = PersianText.normalizeName(
            s.replace(Regex("سهامی\\s*(عام|خاص)|\\(.*?\\)|خاص|عام|هلدینگ|ایرانیان|سرمایه\\s*گذاری"), ""),
        )

        /**
         * Searches rrk.ir by company name. First run on a new page layout it reports what the
         * page holds (`probe`), so the reader can be fitted to it from the log.
         */
        /**
         * rrk.ir is an Oracle APEX site whose links carry a session checksum, so the search can't be
         * opened from a URL: the script walks it a step per page — home: type the name and search;
         * the search page: open «آگهی ها»; the results grid: read the rows that name the company.
         */
        fun gazetteScript(name: String): String {
            val q = JSONObject.quote(name)
            return """
                (function () {
                  var q = $q;
                  function norm(s) { return (s || '').replace(/ي/g, 'ی').replace(/ك/g, 'ک').replace(/[\u200c\u200f]/g, ' ').replace(/\s+/g, ' ').trim(); }
                  function txt(e) { return (e && e.innerText || '').trim(); }
                  var pending = JSON.stringify({ challenge: false, pending: true });
                  if (!document.body || document.readyState !== 'complete') return pending;
                  if (document.getElementById('P199_SINGLE_SEARCH')) {
                    if (/Processing/.test(document.body.innerText)) return pending;
                    var rows = [].slice.call(document.querySelectorAll('tr.a-GV-row')).filter(function (r) { return r.querySelectorAll('td').length > 8; });
                    var none = document.querySelector('.a-GV-noDataMsg');
                    if (!rows.length && !(none && none.offsetParent)) return pending;
                    var want = norm(q);
                    var all = rows.map(function (r) {
                      var td = r.querySelectorAll('td'), a = td[0].querySelector('a');
                      return { title: norm(txt(td[0])), text: norm(txt(td[1])), nationalId: txt(td[3]), date: txt(td[6]) || txt(td[5]),
                               city: txt(td[8]), url: a ? a.href : '' };
                    });
                    var items = all.filter(function (i) { return (i.title + ' ' + i.text).indexOf(want) >= 0; });
                    var m = document.body.innerText.match(/\d+\s*-\s*\d+\s*از\s*(\d+)/);
                    var total = items.length < all.length ? items.length : (m ? +m[1] : items.length);
                    return JSON.stringify({ challenge: false, items: items, total: total });
                  }
                  var ads = [].slice.call(document.querySelectorAll('a')).filter(function (e) { return /p199_single_search/i.test(e.getAttribute('href') || ''); })[0];
                  if (ads) { if (!window.__rrk) { window.__rrk = 1; ads.click(); } return pending; }
                  var box = document.getElementById('P0_SEARCH_ITEM'), go = document.getElementById('BTN_ADVANCEDSEARCH');
                  if (box && go && window.apex) { if (!window.__rrk) { window.__rrk = 1; apex.item('P0_SEARCH_ITEM').setValue(q); go.click(); } return pending; }
                  return pending;
                })()
            """.trimIndent()
        }

        private val EXPLAIN_SYSTEM = """
            You explain an Iranian company's official records to a 16-year-old job seeker who has never read one.
            You get the register (Codal: stock-market disclosures, or the Official Gazette: registration notices) and its latest entries.
            Answer ONLY with JSON, all in simple, friendly Persian, no jargon (if a term is unavoidable, explain it in a few words):
            {"summary": 2-3 sentences: what kind of company this looks like from these records and what has been happening lately,
             "points": up to 5 [{"title": 2-4 words, "text": one or two short sentences: what this entry means for someone who might work there,
                                 "tone": "good"|"warn"|"bad"|"neutral"}]
                        — e.g. profit or loss, capital increase, new CEO or board, frequent manager changes, late or missing filings,
                          address change, liquidation; group similar entries,
             "verdict": one sentence: is there anything here a job seeker should worry about, or does it look stable}
            Base everything only on the given entries; when they are too few to judge, say so plainly. Never invent numbers.
        """.trimIndent()
    }
}
