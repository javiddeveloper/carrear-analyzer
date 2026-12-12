package com.careear.analyzer.data.company

import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.reviews.HttpClient
import com.careear.analyzer.data.util.PersianText
import kotlinx.serialization.Serializable
import org.json.JSONArray
import org.json.JSONObject

/** A company found by name on a job site, with how many ads it has open there now. */
@Serializable
data class CompanyHit(
    val siteId: String,
    val id: String,
    val name: String,
    val nameEn: String?,
    val logoUrl: String?,
    val openJobs: Int,
    /** The site's own score out of 5, when it has one. */
    val score: Float?,
    val pageUrl: String,
)

/**
 * Finds companies by name, so a company is found even when no ad title contains its name, and
 * lists all of a company's open ads. Jobvision answers both without login through its public API.
 */
class CompanyRepository(private val http: HttpClient) {

    /** Companies whose name contains [query] (spacing, diacritics and «شرکت» ignored), most open ads first. */
    suspend fun search(query: String): List<CompanyHit> {
        val q = PersianText.normalizeName(query)
        if (q.length < 2) return emptyList()
        val body = JSONObject()
            .put("keyword", query.trim())
            .put("filterParameters", JSONObject()
                .put("onlyHasActiveJobPosts", false)
                .put("listOfCityIds", JSONArray()).put("listOfCompanyBenefits", JSONArray())
                .put("listOfCompanyScores", JSONArray()).put("listOfCompanySizes", JSONArray())
                .put("listOfIndustryIds", JSONArray()))
            .put("pageSize", 20).put("pageNumber", 1).put("orderBy", 0)
        val res = JSONObject(http.postJson("$API/v1/Company/GetListOfFilteredCompaniesSummaries", body.toString()))
        val list = res.optJSONObject("data")?.optJSONArray("companies") ?: return emptyList()
        return (0 until list.length()).map { list.getJSONObject(it) }.map { c ->
            val title = c.optJSONObject("title")
            val nameFa = title?.optString("titleFa").orEmpty()
            CompanyHit(
                siteId = SITE,
                id = c.optLong("companyId").toString(),
                name = nameFa.ifBlank { title?.optString("titleEn").orEmpty() },
                nameEn = title?.optString("titleEn")?.takeIf { it.isNotBlank() && it != "null" },
                logoUrl = c.optString("companyLogoUrl").takeIf { it.startsWith("http") },
                openJobs = c.optInt("countOfJobPost"),
                score = c.optJSONObject("companyScore")?.optDouble("totalScore")?.takeIf { !it.isNaN() && it > 0 }?.toFloat(),
                pageUrl = "https://jobvision.ir" + c.optString("companyUrl"),
            )
        }.filter { h ->
            // The site also returns loose matches («وصال» → «قصر وصال»): keep names that contain the whole query.
            PersianText.normalizeName(h.name).contains(q) || h.nameEn?.let { PersianText.normalizeName(it).contains(q) } == true
        }.sortedByDescending { it.openJobs }
    }

    /**
     * The company behind an ad, by its name as the ad writes it («فارسی | English» tried part by
     * part): an exact name match, else the only match. Without one, a company known only by name,
     * followed for its reviews.
     */
    suspend fun forAd(companyName: String, siteId: String): CompanyHit {
        for (candidate in PersianText.companyNameCandidates(companyName)) {
            val hits = runCatching { search(candidate) }.getOrDefault(emptyList())
            val key = PersianText.normalizeName(candidate)
            val exact = hits.firstOrNull { PersianText.normalizeName(it.name) == key || it.nameEn?.let(PersianText::normalizeName) == key }
            (exact ?: hits.singleOrNull())?.let { return it }
        }
        val parts = companyName.split('|').map { it.trim() }.filter { it.isNotEmpty() }
        return CompanyHit(
            siteId = NAME_ONLY, id = PersianText.normalizeName(companyName),
            name = parts.firstOrNull() ?: companyName, nameEn = parts.getOrNull(1),
            logoUrl = null, openJobs = 0, score = null, pageUrl = "",
        )
    }

    /** Every open ad of [company], newest first; none for a company known only by name. */
    suspend fun jobs(company: CompanyHit): List<JobPosting> {
        if (company.siteId == NAME_ONLY) return emptyList()
        val res = JSONObject(http.get("$API/v1/JobPost/GetListOfCompanyJobPosts?companyId=${company.id}"))
        val list = res.optJSONArray("data") ?: return emptyList()
        return (0 until list.length()).map { list.getJSONObject(it) }.map { j ->
            val loc = j.optJSONObject("location")
            val city = loc?.optJSONObject("city")?.optString("titleFa")?.takeIf { it.isNotBlank() }
            val province = loc?.optJSONObject("province")?.optString("titleFa")?.takeIf { it.isNotBlank() }
            val details = listOfNotNull(
                listOfNotNull(province, city).distinct().joinToString("، ").ifBlank { null },
                j.optJSONObject("workType")?.optString("titleFa")?.takeIf { it.isNotBlank() },
                j.optJSONObject("seniorityLevel")?.optString("titleFa")?.takeIf { it.isNotBlank() },
            )
            JobPosting(
                siteId = SITE,
                id = j.optLong("id").toString(),
                title = j.optString("title").trim(),
                company = j.optJSONObject("company")?.optString("nameFa")?.takeIf { it.isNotBlank() } ?: company.name,
                details = details,
                postedAgo = j.optJSONObject("activationTime")?.optString("beautifyFa")?.takeIf { it.isNotBlank() }?.let(PersianText::toPersianDigits),
                url = "https://jobvision.ir/jobs/${j.optLong("id")}",
                logoUrl = j.optJSONObject("company")?.optString("logoUrl")?.takeIf { it.startsWith("http") } ?: company.logoUrl,
            )
        }
    }

    companion object {
        const val SITE = "jobvision"
        /** A company not found on Jobvision: only its reviews can be followed. */
        const val NAME_ONLY = "name"
        const val API = "https://candidateapi.jobvision.ir/api"
    }
}
