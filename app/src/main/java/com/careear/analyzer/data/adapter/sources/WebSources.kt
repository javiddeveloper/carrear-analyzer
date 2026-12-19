package com.careear.analyzer.data.adapter.sources

import android.net.Uri
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.adapter.DtoJobSiteAdapter
import com.careear.analyzer.data.adapter.GENERIC_DETAIL_SCRIPT
import com.careear.analyzer.data.model.JobPosting
import org.json.JSONArray
import org.json.JSONObject

/** Raw card every public source's script returns. */
data class CardDto(
    val id: String,
    val title: String,
    val company: String?,
    val details: List<String>,
    val posted: String?,
    val url: String,
    val logo: String?,
)

/** Shared parsing for the scripts below: `{challenge, pending?, hasNext, items:[CardDto]}`. */
abstract class CardSourceAdapter : DtoJobSiteAdapter<CardDto>() {
    override fun parse(rawJson: String): RawPage<CardDto> {
        val o = JSONObject(rawJson)
        val arr = o.optJSONArray("items") ?: JSONArray()
        val items = (0 until arr.length()).map { arr.getJSONObject(it) }.mapNotNull { j ->
            val id = j.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val title = j.optString("title").trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val details = j.optJSONArray("details")?.let { d -> (0 until d.length()).map { d.optString(it).trim() }.filter { it.isNotBlank() } } ?: emptyList()
            CardDto(
                id = id, title = title,
                company = j.optString("company").trim().takeIf { it.isNotBlank() },
                details = details.distinct(),
                posted = j.optString("posted").trim().takeIf { it.isNotBlank() },
                url = j.optString("url"),
                logo = j.optString("logo").takeIf { it.startsWith("http") },
            )
        }
        return RawPage(items, o.optBoolean("hasNext"))
    }

    override fun toDomain(dto: CardDto) = JobPosting(
        siteId = site.id, id = dto.id, title = dto.title, company = dto.company,
        details = dto.details, postedAgo = dto.posted, url = dto.url, logoUrl = dto.logo,
    )

    override val detailScript = GENERIC_DETAIL_SCRIPT

    override fun adaptDetail(rawJson: String, job: JobPosting): com.careear.analyzer.data.model.JobDetail {
        val d = super.adaptDetail(rawJson, job)
        val p = JSONObject(rawJson).optJSONObject("project") ?: return d
        val info = runCatching { PROJECT_JSON.decodeFromString(com.careear.analyzer.data.freelance.ProjectInfo.serializer(), p.toString()) }.getOrNull()
        // The list card knows how many bids there are; the page shows only the first few.
        val bids = job.details.firstNotNullOfOrNull { Regex("(\\d+)\\s*پیشنهاد").find(com.careear.analyzer.data.util.PersianText.toLatinDigits(it))?.groupValues?.get(1)?.toInt() }
        val skills = info?.skills.orEmpty().filter { it.isNotBlank() }
        return d.copy(
            project = info?.copy(bids = info.bids ?: bids ?: info.competitors.size.takeIf { it > 0 }),
            sections = d.sections + listOfNotNull(skills.takeIf { it.isNotEmpty() }?.let { com.careear.analyzer.data.model.JobDetail.Section("مهارت‌های لازم", it.joinToString(" · ")) }),
        )
    }
}

private val PROJECT_JSON = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

private const val TXT = "function txt(el) { return el ? el.textContent.replace(/\\s+/g, ' ').trim() : ''; }"

/**
 * Divar's job category, nationwide; the city is in each card's last line. The page shows 10 ads and
 * loads more as it is scrolled: the script scrolls it until it holds the requested page (of
 * [PAGE_SIZE]) or nothing more comes, keeping the cards it saw (the list drops far-off ones).
 */
class DivarAdapter : CardSourceAdapter() {
    override val site = JobSites.DIVAR
    override fun searchUrl(query: String, page: Int) = "https://divar.ir/s/iran/jobs?q=${Uri.encode(query.trim())}"
    override val extractionScript get() = extractionScript(1)
    override fun extractionScript(page: Int) = """
        (function () {
          $TXT
          var PAGE = $page, SIZE = $PAGE_SIZE;
          var st = window.__careearDivar || (window.__careearDivar = { seen: {}, list: [], last: 0, still: 0 });
          var cards = document.querySelectorAll('a.kt-post-card__action');
          for (var i = 0; i < cards.length; i++) {
            var a = cards[i], href = a.getAttribute('href') || '';
            var id = href.split('?')[0].split('/').pop();
            if (!id || st.seen[id]) continue;
            st.seen[id] = true;
            var bottom = txt(a.querySelector('.kt-post-card__bottom-description'));
            var parts = bottom.split(' در ');
            var details = [];
            a.querySelectorAll('.kt-post-card__description').forEach(function (d) { details.push(txt(d)); });
            if (parts[1]) details.unshift(parts.slice(1).join(' در '));
            st.list.push({ id: id, title: txt(a.querySelector('.kt-post-card__title')), company: '',
              details: details, posted: parts[0], url: 'https://divar.ir' + href.split('?')[0],
              logo: (a.querySelector('img') || {}).src || '' });
          }
          var empty = /نتیجه‌ای|یافت نشد/.test(document.body.innerText.slice(0, 4000));
          var want = PAGE * SIZE;
          st.still = st.list.length > st.last ? 0 : st.still + 1;
          st.last = st.list.length;
          // Done: the page is full, the search found nothing, or scrolling brought nothing for ~5 s.
          var done = st.list.length >= want || empty || (st.list.length > 0 && st.still >= 8);
          if (!done && st.list.length > 0) window.scrollTo(0, document.documentElement.scrollHeight);
          return JSON.stringify({ challenge: false, pending: !done, hasNext: st.list.length >= want,
            items: st.list.slice((PAGE - 1) * SIZE, want) });
        })()
    """.trimIndent()

    companion object {
        const val PAGE_SIZE = 20
    }

    /** Divar ad pages: a facts table, label/value rows and the description. */
    override val detailScript = """
        (function () {
          $TXT
          var h1 = document.querySelector('h1');
          if (!h1) return JSON.stringify({ challenge: false, pending: true });
          var facts = [];
          var heads = document.querySelectorAll('.kt-group-row-item__header'), vals = document.querySelectorAll('.kt-group-row-item__value');
          for (var i = 0; i < heads.length && i < vals.length; i++) facts.push({ label: txt(heads[i]), value: txt(vals[i]) });
          document.querySelectorAll('.kt-unexpandable-row').forEach(function (r) {
            var t = txt(r.querySelector('.kt-unexpandable-row__title')), v = txt(r.querySelector('.kt-unexpandable-row__value'));
            if (t && v) facts.push({ label: t, value: v });
          });
          var place = txt(document.querySelector('.kt-page-title__subtitle'));
          if (place) facts.unshift({ label: 'زمان و مکان', value: place });
          var desc = '';
          document.querySelectorAll('.kt-description-row__text--primary').forEach(function (d) { var t = d.innerText.trim(); if (t.length > desc.length) desc = t; });
          return JSON.stringify({ challenge: false, title: txt(h1), company: '', logo: '', facts: facts,
            sections: desc ? [{ title: 'توضیحات', body: desc }] : [] });
        })()
    """.trimIndent()
}

/**
 * Quera's job board (technical jobs). Each card is an `article`: the title in a heading, the company in the first
 * `p`, then city, level, contract and skills as `span`s. The list no longer shows a date, and its buttons
 * («نشان کردن», «ارسال رزومه») are left out of the card text.
 */
class QueraAdapter : CardSourceAdapter() {
    override val site = JobSites.QUERA
    override fun searchUrl(query: String, page: Int) = "https://quera.org/magnet/jobs?search=${Uri.encode(query.trim())}&page=$page"
    override val extractionScript = """
        (function () {
          var cards = document.querySelectorAll('article'), seen = {}, items = [];
          var skip = /^(ارسال رزومه|نشان کردن|کپی لینک آگهی|هایلایت)$/;
          for (var i = 0; i < cards.length; i++) {
            var c = cards[i], a = c.querySelector('a[href^="/magnet/jobs/"]');
            var m = a && a.getAttribute('href').match(/^\/magnet\/jobs\/([a-z0-9]+)$/);
            if (!m || seen[m[1]]) continue;
            var h = c.querySelector('h1, h2, h3, h4');
            var title = h ? h.textContent.trim() : '';
            if (!title) continue;
            seen[m[1]] = true;
            var company = '', rest = [];
            c.querySelectorAll('span, p').forEach(function (e) {
              if (e.children.length || e.closest('button') || e.closest('h1, h2, h3, h4')) return;
              var t = e.textContent.trim();
              if (!t || skip.test(t)) return;
              if (e.tagName === 'P' && !company) company = t; else if (e.tagName === 'SPAN' && rest.indexOf(t) < 0) rest.push(t);
            });
            items.push({ id: m[1], title: title, company: company, posted: '',
              details: [rest.slice(0, 3).join('، '), rest.slice(3, 7).join('، ')],
              url: 'https://quera.org' + a.getAttribute('href'), logo: (c.querySelector('img') || {}).src || '' });
          }
          var empty = /موردی یافت نشد|نتیجه‌ای/.test(document.body.innerText);
          return JSON.stringify({ challenge: false, pending: !items.length && !empty, hasNext: items.length >= 10, items: items });
        })()
    """.trimIndent()
}

/** Ponisha's open projects, newest first; each card is an `article`. */
class PonishaAdapter : CardSourceAdapter() {
    override val site = JobSites.PONISHA
    override val detailScript = com.careear.analyzer.data.freelance.FreelanceScripts.PONISHA_DETAIL
    override fun searchUrl(query: String, page: Int) =
        "https://ponisha.ir/search/projects?page=$page&query=${Uri.encode(query.trim())}&order=approved_at%7Cdesc&filterByProjectStatus=open"
    override val extractionScript = """
        (function () {
          $TXT
          var cards = document.querySelectorAll('article'), items = [];
          for (var i = 0; i < cards.length; i++) {
            var c = cards[i], a = c.querySelector('a[href*="/project/"]');
            var m = a && a.getAttribute('href').match(/\/project\/(\d+)/);
            if (!m) continue;
            var text = c.innerText;
            var budget = (text.match(/بودجه\s*[^\n]*تومان/) || [''])[0].replace(/^بودجه\s*(کارفرما)?\s*/, 'بودجه ');
            var bids = (text.match(/(\d+)\s*پیشنهاد/) || [''])[0];
            var skills = [];
            c.querySelectorAll('a[href*="/search/projects/"], [class*="skill"] span').forEach(function (s) { var t = txt(s); if (t && skills.length < 3 && skills.indexOf(t) < 0) skills.push(t); });
            items.push({ id: m[1], title: txt(a), company: '', posted: '',
              details: [budget, bids, skills.join('، ')], url: 'https://ponisha.ir' + a.getAttribute('href').split('?')[0], logo: '' });
          }
          var empty = /پروژه‌ای یافت نشد|0 پروژه/.test(document.body.innerText);
          return JSON.stringify({ challenge: false, pending: !items.length && !empty, hasNext: items.length >= 20, items: items });
        })()
    """.trimIndent()
}

/** Karlancer's open projects. A card's lines: title, age, «بودجه», amount, «زمان پیشنهادی», days, …, province. */
/**
 * Karlancer: the list from its search page, a project's details from the site's public API
 * (the page cuts the description short on phones and its layout changes).
 */
class KarlancerAdapter(private val http: com.careear.analyzer.data.reviews.HttpClient) : CardSourceAdapter(), com.careear.analyzer.data.adapter.DirectDetailAdapter {
    override val site = JobSites.KARLANCER
    override val detailScript = com.careear.analyzer.data.freelance.FreelanceScripts.KARLANCER_DETAIL

    override suspend fun detailDirect(job: JobPosting): com.careear.analyzer.data.model.JobDetail =
        parseApi(http.get("https://www.karlancer.com/api/publics/projects/${Uri.encode(job.id)}"), job)

    companion object {
        /** Lines the site appends to every project; not the employer's words. */
        private val BOILERPLATE = Regex("^داشتن نمونه کار.*$", RegexOption.MULTILINE)

        fun parseApi(raw: String, job: JobPosting, now: Long = System.currentTimeMillis()): com.careear.analyzer.data.model.JobDetail {
            val root = JSONObject(raw)
            val d = root.optJSONObject("data") ?: throw java.io.IOException(root.optString("error").ifBlank { "پروژه پیدا نشد" })
            fun str(k: String) = d.optString(k).takeIf { it.isNotBlank() && it != "null" }
            val title = str("title") ?: job.title
            val min = d.optLong("min_budget"); val max = d.optLong("max_budget")
            fun t(n: Long) = com.careear.analyzer.data.util.PersianText.toPersianDigits("%,d".format(java.util.Locale.US, n)).replace(',', '٬')
            val budget = when {
                min > 0 && max > 0 && min != max -> "از ${t(min)} تا ${t(max)} تومان"
                max > 0 -> "${t(max)} تومان"
                min > 0 -> "${t(min)} تومان"
                else -> null
            }
            val days = d.optInt("job_duration").takeIf { it > 0 }
            val deadline = str("hire_deadline")?.let { runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }
            val expired = d.optBoolean("is_expired") || (deadline != null && deadline < now)
            val status = when {
                expired -> "بسته"
                str("status")?.lowercase() in setOf("closed", "done", "finished", "canceled", "cancelled", "hired") -> "بسته"
                else -> "باز"
            }
            val timeLeft = deadline?.takeIf { !expired }?.let {
                val h = ((it - now) / 3_600_000L).toInt()
                val text = if (h >= 24) "${h / 24} روز" + (if (h % 24 > 0) " و ${h % 24} ساعت" else "") else "$h ساعت"
                com.careear.analyzer.data.util.PersianText.toPersianDigits(text)
            }
            val rate = d.optDouble("rate_num").takeIf { !it.isNaN() && it > 0 }
            val employerNote = if (rate != null) "امتیاز کارفرما ${com.careear.analyzer.data.util.PersianText.toPersianDigits("%.1f".format(java.util.Locale.US, rate))} از ۵" else "کارفرمای جدید"
            val category = d.optJSONArray("breadcrumbs")?.let { b -> (0 until b.length()).mapNotNull { b.optJSONObject(it)?.optString("name") }.lastOrNull() }
                ?.removePrefix("پروژه های ")?.removePrefix("پروژه‌های ")
            val skills = d.optJSONArray("skills")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optString("display")?.takeIf(String::isNotBlank) } }.orEmpty()
            val kinds = listOfNotNull("فوری".takeIf { d.optBoolean("is_urgent") }, "تمام‌وقت".takeIf { d.optBoolean("is_fulltime") }, "حضوری".takeIf { d.optBoolean("is_onsite") })
            val desc = str("description").orEmpty().replace(BOILERPLATE, "").replace(Regex("[ \t]{2,}"), " ").replace(Regex("\n{3,}"), "\n\n").trim()
            val facts = listOfNotNull(
                budget?.let { com.careear.analyzer.data.model.JobDetail.Fact("بودجه", it) },
                days?.let { com.careear.analyzer.data.model.JobDetail.Fact("زمان پیشنهادی کارفرما", com.careear.analyzer.data.util.PersianText.toPersianDigits("$it روز")) },
                timeLeft?.let { com.careear.analyzer.data.model.JobDetail.Fact("مهلت پیشنهاد", it) },
                com.careear.analyzer.data.model.JobDetail.Fact("وضعیت", status),
                category?.let { com.careear.analyzer.data.model.JobDetail.Fact("دسته", it) },
                str("country")?.let { com.careear.analyzer.data.model.JobDetail.Fact("شهر", it) },
                com.careear.analyzer.data.model.JobDetail.Fact("کارفرما", employerNote),
                kinds.takeIf { it.isNotEmpty() }?.let { com.careear.analyzer.data.model.JobDetail.Fact("نوع", it.joinToString("، ")) },
            )
            val sections = listOfNotNull(
                desc.takeIf { it.isNotBlank() }?.let { com.careear.analyzer.data.model.JobDetail.Section("شرح پروژه", it) },
                skills.takeIf { it.isNotEmpty() }?.let { com.careear.analyzer.data.model.JobDetail.Section("مهارت‌های لازم", it.joinToString(" · ")) },
            )
            return com.careear.analyzer.data.model.JobDetail(
                title = title, company = null, logoUrl = null, facts = facts, sections = sections,
                project = com.careear.analyzer.data.freelance.ProjectInfo(
                    status = status, budget = budget, timeLeft = timeLeft, duration = days?.let { com.careear.analyzer.data.util.PersianText.toPersianDigits("$it روز") },
                    category = category, skills = skills, employerNote = employerNote,
                ),
            )
        }
    }
    override fun searchUrl(query: String, page: Int) = "https://www.karlancer.com/search?q=${Uri.encode(query.trim())}&page=$page"
    override val extractionScript = """
        (function () {
          var links = document.querySelectorAll('a[href*="/projects/"]'), seen = {}, items = [];
          for (var i = 0; i < links.length; i++) {
            var a = links[i], href = a.getAttribute('href');
            if (a.innerText.trim().length < 5) continue;
            var id = href.split('?')[0].split('-').pop();
            if (!id || seen[id]) continue;
            var c = a;
            for (var k = 0; k < 10 && c.parentElement && c.innerText.indexOf('بودجه') < 0; k++) c = c.parentElement;
            var lines = c.innerText.split('\n').map(function (l) { return l.trim(); }).filter(Boolean);
            function after(label) { var j = lines.indexOf(label); return j >= 0 ? lines[j + 1] : ''; }
            seen[id] = true;
            var place = lines.filter(function (l) { return /استان|تهران|اصفهان|خراسان|فارس|آذربایجان|سیستان|گیلان|مازندران|کرمان|البرز|قم|یزد|همدان|خوزستان/.test(l) && l.length < 30; })[0] || '';
            items.push({ id: id, title: a.innerText.trim(), company: '', posted: lines[1] || '',
              details: [after('بودجه') ? 'بودجه ' + after('بودجه') : '', after('زمان پیشنهادی') ? 'زمان ' + after('زمان پیشنهادی') : '', place],
              url: href.indexOf('http') === 0 ? href : 'https://www.karlancer.com' + href, logo: '' });
          }
          var empty = /پروژه‌ای یافت نشد|نتیجه‌ای یافت نشد/.test(document.body.innerText);
          return JSON.stringify({ challenge: false, pending: !items.length && !empty, hasNext: items.length >= 10, items: items });
        })()
    """.trimIndent()
}
