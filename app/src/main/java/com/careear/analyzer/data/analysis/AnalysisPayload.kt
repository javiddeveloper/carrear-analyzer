package com.careear.analyzer.data.analysis

import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.ReviewRef
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.ResumeProfile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * What one analysis sends to the model, kept within fixed budgets so a long ad or a company
 * with hundreds of reviews doesn't make the request expensive. Persian costs roughly a token
 * per 2–3 characters, so the budgets are in characters.
 */
object AnalysisPayload {
    /** Ad facts and sections together. */
    const val AD_CHARS = 4_000
    /** Reviews about the target role come first and get more room. */
    const val RELATED_REVIEWS = 10
    const val RELATED_REVIEW_CHARS = 500
    const val OTHER_REVIEWS = 6
    const val OTHER_REVIEW_CHARS = 250
    const val PROFILE_EXPERIENCES = 6
    const val PROFILE_HIGHLIGHTS = 3

    data class Built(val json: String, val relatedReviews: Int, val totalReviews: Int, val sent: List<ReviewRef> = emptyList())

    private fun ref(r: CompanyReview, aboutTarget: Boolean) = ReviewRef(
        sourceId = r.sourceId, title = r.title, position = r.position, rating = r.rating, dateText = r.dateText,
        snippet = r.body.replace(SPACES, " ").trim().let { if (it.length > 180) it.take(180).trimEnd() + "…" else it },
        body = r.body.trim(), url = r.url, aboutTarget = aboutTarget,
    )

    // Leaves out nulls and empty lists, which only cost tokens.
    private val compact = Json { explicitNulls = false; encodeDefaults = false }
    private val SPACES = Regex("\\s+")

    fun build(
        profile: ResumeProfile, job: JobPosting, detail: JobDetail, reviews: List<CompanyReview>,
        context: com.careear.analyzer.data.insights.JobInsight? = null, resumeNote: String = "",
        linkedIn: kotlinx.serialization.json.JsonObject? = null,
        salaryBenchmark: kotlinx.serialization.json.JsonObject? = null,
    ): Built {
        val terms = RoleMatcher.termsFor(profile.targetRole)
        val (related, other) = reviews.partition { RoleMatcher.isRelevant(it, terms) }
        val sentRelated = related.take(RELATED_REVIEWS)
        val sentOther = other.take(OTHER_REVIEWS)

        val trimmedProfile = profile.copy(
            experiences = profile.experiences.take(PROFILE_EXPERIENCES).map { it.copy(highlights = it.highlights.take(PROFILE_HIGHLIGHTS)) },
        )
        val json = buildJsonObject {
            put("targetRole", profile.targetRole)
            if (resumeNote.isNotBlank()) put("resumeNote", resumeNote)
            put("candidate", compact.encodeToJsonElement(ResumeProfile.serializer(), trimmedProfile))
            put("ad", buildJsonObject {
                put("title", detail.title)
                put("company", detail.company ?: job.company.orEmpty())
                put("text", adText(detail))
            })
            put("reviews", buildJsonArray {
                sentRelated.forEach { add(review(it, aboutTarget = true, RELATED_REVIEW_CHARS)) }
                sentOther.forEach { add(review(it, aboutTarget = false, OTHER_REVIEW_CHARS)) }
            })
            context?.company?.let { put("employer", employer(it)) }
            context?.signals?.let { s -> adSignals(s, job)?.let { put("adSignals", it) } }
            context?.let { c -> history(c)?.let { put("myHistory", it) } }
            linkedIn?.let { put("linkedIn", it) }
            salaryBenchmark?.let { put("salaryBenchmark", it) }
        }.toString()
        return Built(json, sentRelated.size, sentRelated.size + sentOther.size, sentRelated.map { ref(it, true) } + sentOther.map { ref(it, false) })
    }

    /**
     * The employer as numbers: how it treats applicants (Jobvision, from applicants' own reports,
     * each out of 5), what employees score it, and what kind of company it is.
     */
    private fun employer(c: com.careear.analyzer.data.insights.CompanyInsights) = buildJsonObject {
        c.responseScore?.let { put("respondsToApplications", it) }
        c.interviewScore?.let { put("interviewExperience", it) }
        c.rejectFeedbackScore?.let { put("feedbackOnRejection", it) }
        c.reviewScore?.let { put("employeeScore", it) }
        if (c.reviewCount > 0) put("employeeReviewCount", c.reviewCount)
        if (c.interviewCount > 0) put("interviewReportCount", c.interviewCount)
        val parts = listOfNotNull(
            c.pay?.let { "pay" to it }, c.balance?.let { "workLifeBalance" to it }, c.culture?.let { "culture" to it },
            c.growth?.let { "careerGrowth" to it }, c.management?.let { "management" to it }, c.learning?.let { "learning" to it },
        )
        if (parts.isNotEmpty()) put("employeeSubScores", buildJsonObject { parts.forEach { (k, v) -> put(k, v) } })
        c.founded?.let { put("founded", it) }
        c.size?.let { put("size", it) }
        c.industry?.let { put("industry", it) }
        c.ownership?.let { put("ownership", it) }
        if (c.governmental == true) put("governmental", true)
        c.city?.let { put("city", it) }
        c.activeJobs?.let { put("openAds", it) }
        c.totalJobs?.let { put("adsEver", it) }
    }

    /** What the app has seen of this ad and this kind of job, on the phone only. */
    private fun adSignals(s: com.careear.analyzer.data.insights.AdSignals, job: JobPosting): kotlinx.serialization.json.JsonObject? {
        val o = buildJsonObject {
            s.daysOpen?.let { put("daysOpen", it) }
            if (s.reposts > 0) put("sameJobRepostedTimes", s.reposts)
            if (s.companyAds90 > 1) put("companyAdsLast90Days", s.companyAds90)
            s.salary?.let { put("adSalaryMillionToman", if (it.first == it.second) "${it.first}" else "${it.first}-${it.second}") }
            s.marketMedian?.let { put("marketMedianSalaryMillionToman", it); put("marketSampleAds", s.marketCount) }
            s.salaryVsMarket?.let { put("salaryVsMarketPercent", it) }
        }
        return o.takeIf { it.isNotEmpty() }
    }

    /** The candidate's own applications to this ad or company and how they went. */
    private fun history(c: com.careear.analyzer.data.insights.JobInsight): kotlinx.serialization.json.JsonObject? {
        val all = listOfNotNull(c.application) + c.otherApplications
        if (all.isEmpty()) return null
        return buildJsonObject {
            c.application?.let { put("thisAd", "${it.stage.name} (${it.status})" + (it.appliedAt?.let { d -> ", sent $d" } ?: "")) }
            if (c.otherApplications.isNotEmpty()) put("otherAdsAtThisCompany", buildJsonArray {
                c.otherApplications.take(5).forEach { a -> add(JsonPrimitive("${a.title}: ${a.stage.name}" + (a.seenAt?.let { ", seen $it" } ?: ""))) }
            })
        }
    }

    /** Facts then sections as one text, whitespace collapsed, cut at [AD_CHARS]. */
    fun adText(detail: JobDetail): String {
        val facts = detail.facts.joinToString("\n") { "${it.label}: ${it.value}" }
        val sections = detail.sections.joinToString("\n\n") { "${it.title}:\n${it.body}" }
        val text = listOf(facts, sections).filter { it.isNotBlank() }.joinToString("\n\n")
            .lines().joinToString("\n") { it.replace(SPACES, " ").trim() }.replace(Regex("\n{3,}"), "\n\n").trim()
        return clip(text, AD_CHARS)
    }

    private fun review(r: CompanyReview, aboutTarget: Boolean, chars: Int) = buildJsonObject {
        put("aboutTargetRole", aboutTarget)
        r.position?.let { put("position", it) }
        r.kind?.let { put("kind", it) }
        r.rating?.let { put("rating", it) }
        r.dateText?.let { put("date", it) }
        // Title, body, pros and cons share one budget.
        val parts = listOfNotNull(r.title, r.body.takeIf { it.isNotBlank() }) +
            r.pros.map { "+ $it" } + r.cons.map { "- $it" }
        put("text", clip(parts.joinToString("\n").replace(SPACES, " "), chars))
        if (r.tags.isNotEmpty()) put("tags", JsonArray(r.tags.take(4).map(::JsonPrimitive)))
    }

    private fun clip(s: String, max: Int) = if (s.length <= max) s else s.take(max).trimEnd() + "…"
}
