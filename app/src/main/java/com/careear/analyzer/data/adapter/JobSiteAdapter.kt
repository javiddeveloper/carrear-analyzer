package com.careear.analyzer.data.adapter

import com.careear.analyzer.data.JobSite
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPage
import com.careear.analyzer.data.model.JobPosting
import org.json.JSONArray
import org.json.JSONObject

/**
 * Adapter pattern: every job site has its own page structure and raw data (its DTO).
 * An adapter knows how to search one site and read one ad, and converts what it reads into the
 * shared [JobPage]/[JobPosting]/[JobDetail] models, so the repository and UI never deal with
 * site-specific formats.
 *
 * Scripts run on the loaded page and must evaluate to a JSON string with a boolean `challenge`
 * field (true when a bot check is shown instead of content). They may set `pending` while a
 * client-rendered page hasn't filled in yet (the loader re-runs them for a while).
 */
interface JobSiteAdapter {
    val site: JobSite

    /** Results URL, newest ads first. */
    fun searchUrl(query: String, page: Int): String

    val extractionScript: String

    /** The script for results page [page]; the same script for every page unless a site needs to know. */
    fun extractionScript(page: Int): String = extractionScript

    fun adapt(rawJson: String): JobPage

    /** Script run on an ad's page ([JobPosting.url]). */
    val detailScript: String

    fun adaptDetail(rawJson: String, job: JobPosting): JobDetail
}

/**
 * A source read over plain HTTP instead of a page in the WebView (e.g. Telegram's public
 * channel pages, which need several requests per search).
 */
interface DirectSiteAdapter : DirectDetailAdapter {
    suspend fun searchDirect(query: String, page: Int): JobPage
}

/**
 * A source that shows more when the user searches than the background check may read (e.g.
 * LinkedIn's hiring posts, read with the user's account). [JobRepository.search] uses this; the
 * background check keeps to [DirectSiteAdapter.searchDirect].
 */
interface InteractiveSiteAdapter {
    suspend fun searchInteractive(query: String, page: Int): JobPage
}

/** Reads an ad's details from the site's own API instead of its page. */
interface DirectDetailAdapter {
    suspend fun detailDirect(job: JobPosting): JobDetail
}

/**
 * Detail script for pages without a site-specific one: the main heading, then every sub-heading
 * with the text under it (or the whole main text when there are none).
 */
val GENERIC_DETAIL_SCRIPT = """
(function () {
  function txt(el) { return el ? el.innerText.replace(/\n{3,}/g, '\n\n').trim() : ''; }
  var h1 = document.querySelector('h1');
  if (!h1) return JSON.stringify({ challenge: false, pending: true });
  var root = document.querySelector('main, article, [role=main]') || document.body;
  var sections = [];
  var heads = root.querySelectorAll('h2, h3');
  for (var i = 0; i < heads.length && sections.length < 12; i++) {
    var h = heads[i], body = [], n = h.nextElementSibling;
    while (n && !/^H[1-3]$/.test(n.tagName) && body.length < 30) { var t = txt(n); if (t) body.push(t); n = n.nextElementSibling; }
    if (body.length) sections.push({ title: txt(h), body: body.join('\n') });
  }
  if (!sections.length) sections.push({ title: 'متن آگهی', body: txt(root).slice(0, 6000) });
  return JSON.stringify({ challenge: false, title: txt(h1), company: '', logo: '', facts: [], sections: sections });
})()
"""

/**
 * Base for adapters: parse the raw JSON into site DTOs, then map each DTO to the domain model.
 *
 * Detail scripts of all sites return the same raw shape
 * `{title, company, logo, facts:[{label, value}], sections:[{title, body}]}`, mapped here;
 * a site can override [adaptDetail] if its page needs more.
 */
abstract class DtoJobSiteAdapter<Dto> : JobSiteAdapter {

    protected data class RawPage<Dto>(val items: List<Dto>, val hasNext: Boolean)

    protected abstract fun parse(rawJson: String): RawPage<Dto>

    protected abstract fun toDomain(dto: Dto): JobPosting

    final override fun adapt(rawJson: String): JobPage {
        val raw = parse(rawJson)
        val jobs = raw.items.map(::toDomain)
        return JobPage(jobs = jobs, hasNextPage = raw.hasNext && jobs.isNotEmpty())
    }

    override fun adaptDetail(rawJson: String, job: JobPosting): JobDetail {
        val o = JSONObject(rawJson)
        val facts = (o.optJSONArray("facts") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .map { JobDetail.Fact(it.optString("label").trim(), it.optString("value").trim()) }
                .filter { it.value.isNotEmpty() }
        }
        val sections = (o.optJSONArray("sections") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .map { JobDetail.Section(it.optString("title").trim(), it.optString("body").trim()) }
                .filter { it.body.isNotEmpty() }
        }
        return JobDetail(
            // Some pages put the company name in the top heading; the list title is right then.
            title = o.optString("title").takeIf { it.isNotBlank() && it != o.optString("company") && it != job.company } ?: job.title,
            company = o.optString("company").ifBlank { null } ?: job.company,
            logoUrl = o.optString("logo").ifBlank { null } ?: job.logoUrl,
            facts = facts,
            sections = sections,
            about = o.optJSONObject("about")?.let { a ->
                fun f(k: String) = a.optString(k).trim().takeIf { it.isNotEmpty() && it != "null" }
                JobDetail.CompanyAbout(
                    description = f("description"), website = f("website"), industry = f("industry"),
                    size = f("size"), founded = f("founded"), address = f("address"), companyPage = f("companyPage"),
                )
            },
        )
    }
}
