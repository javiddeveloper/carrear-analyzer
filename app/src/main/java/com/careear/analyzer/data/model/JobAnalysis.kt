package com.careear.analyzer.data.model

import kotlinx.serialization.Serializable

/** How well the user's résumé fits one ad, and what the company's employees say about it. */
@Serializable
data class JobAnalysis(
    /** 0–100. */
    val score: Int = 0,
    val verdict: String = "",
    /** The score split by aspect; absent in analyses saved before it existed. */
    val breakdown: Breakdown? = null,
    val requirements: List<Requirement> = emptyList(),
    val strengths: List<String> = emptyList(),
    val gaps: List<String> = emptyList(),
    val resumeTips: List<String> = emptyList(),
    val company: CompanyInsight = CompanyInsight(),
    val interviewQuestions: List<String> = emptyList(),
    /** Chance of a reply or interview: fit weighed with the employer and the ad's history. */
    val chance: Chance? = null,
    /** What the employer's numbers, the ad's history and the user's own history mean here. */
    val signals: List<Signal> = emptyList(),
    val salaryAdvice: String = "",
    /** Concrete monthly salary range (million tomans) suggested for this ad; null if no salary data existed. */
    val salaryRange: SalaryRange? = null,
    val decision: Decision? = null,
    /** Whether employer numbers or ad history were sent; false in older analyses. */
    val usedSignals: Boolean = false,
    /** Whether the company's LinkedIn numbers were sent; false in older analyses. */
    val usedLinkedIn: Boolean = false,
    /** Dedicated LinkedIn analysis (growth, recent hires, teammates' tenure/experience, mood from comments, professionalism). */
    val linkedInReport: com.careear.analyzer.data.linkedin.LinkedInTeamReport? = null,
) {
    @Serializable
    data class Chance(val score: Int = 0, val reason: String = "")

    @Serializable
    data class SalaryRange(
        val minMillion: Int = 0,
        val maxMillion: Int = 0,
        val marketMedian: Int? = null,
        val source: String = "",
    ) {
        val valid get() = minMillion > 0 && maxMillion >= minMillion
    }

    @Serializable
    data class Signal(val label: String = "", val tone: String = "warn", val text: String = "")

    @Serializable
    data class Decision(val action: String = "", val reason: String = "") {
        val label get() = when (action) {
            "apply_now" -> "همین حالا بفرستید"
            "apply" -> "بفرستید"
            "apply_carefully" -> "با احتیاط بفرستید"
            else -> "بگذرید"
        }
        companion object { val ACTIONS = setOf("apply_now", "apply", "apply_carefully", "skip") }
    }

    @Serializable
    data class Requirement(
        val item: String = "",
        /** met, partial or missing. */
        val status: String = "",
        val evidence: String = "",
    )

    /** Each 0–100. */
    @Serializable
    data class Breakdown(
        val skills: Int = 0,
        val experience: Int = 0,
        val seniority: Int = 0,
        val domain: Int = 0,
    )

    /** How many of the reviews sent lean each way. */
    @Serializable
    data class Sentiment(
        val positive: Int = 0,
        val neutral: Int = 0,
        val negative: Int = 0,
    ) {
        val total get() = positive + neutral + negative
    }

    @Serializable
    data class CompanyInsight(
        val summary: String = "",
        /** What reviews say about the team and role closest to the user's target role. */
        val forTargetRole: String = "",
        val salary: String = "",
        val interview: String = "",
        val redFlags: List<String> = emptyList(),
        val sentiment: Sentiment? = null,
        /** How many of the reviews sent were about the target role. */
        val relevantReviews: Int = 0,
        val totalReviews: Int = 0,
    )
}

/** An analysis the user ran, kept for the Analyses tab. */
@Serializable
data class SavedAnalysis(
    val job: JobPosting,
    val targetRole: String,
    val analysis: JobAnalysis,
    val createdAt: Long,
    /** Tokens the analysis cost, as the service reported them. */
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    /** The reviews sent with the analysis, with their links; empty in older analyses. */
    val reviews: List<ReviewRef> = emptyList(),
) {
    val key get() = "${job.siteId}:${job.id}"
}

/** A short pointer to one review an analysis read. */
@Serializable
data class ReviewRef(
    val sourceId: String,
    val title: String? = null,
    val position: String? = null,
    val rating: Float? = null,
    val dateText: String? = null,
    val snippet: String = "",
    /** The review's whole text; empty in analyses saved before it was kept. */
    val body: String = "",
    val url: String? = null,
    val aboutTarget: Boolean = false,
)

/**
 * The company's standing from the reviews sent with the analysis (positive 100, neutral 50,
 * negative 0); null when there were none.
 */
val JobAnalysis.companyScore: Int?
    get() {
        val s = company.sentiment ?: return null
        val total = s.positive + s.neutral + s.negative
        if (total == 0) return null
        return ((s.positive * 100 + s.neutral * 50).toDouble() / total).let { Math.round(it).toInt() }
    }

/**
 * What the job is worth to the user: the résumé match, pulled toward the company's reviews,
 * by 30% with 3 or more reviews, 15% with fewer, not at all without any.
 */
val JobAnalysis.overallScore: Int
    get() {
        val c = companyScore ?: return score
        val total = company.sentiment!!.let { it.positive + it.neutral + it.negative }
        val w = if (total >= 3) 30 else 15
        return (score * (100 - w) + c * w + 50) / 100
    }
