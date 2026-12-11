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
) {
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
) {
    val key get() = "${job.siteId}:${job.id}"
}
