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

    fun adapt(rawJson: String): JobPage

    /** Script run on an ad's page ([JobPosting.url]). */
    val detailScript: String

    fun adaptDetail(rawJson: String, job: JobPosting): JobDetail
}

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
