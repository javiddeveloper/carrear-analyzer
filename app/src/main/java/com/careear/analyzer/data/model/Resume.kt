package com.careear.analyzer.data.model

import kotlinx.serialization.Serializable

/** Where a résumé's text came from. */
@Serializable
enum class ResumeSource { Pdf, Text }

/** One of the user's résumés as the app keeps it. */
@Serializable
data class StoredResume(
    /** The PDF's name; empty for a pasted résumé. */
    val fileName: String,
    val pages: Int,
    /** Text read from the PDF, or pasted by the user. */
    val text: String,
    val savedAt: Long,
    /** Built from [text] by the AI, then editable by the user; null until built. */
    val profile: ResumeProfile? = null,
    /** The last improvement review of this résumé; a new file starts without one. */
    val review: ResumeReview? = null,
    /** Stable id inside the library; empty only in the old single-résumé file. */
    val id: String = "",
    /** The user's own name for it, e.g. «رزومهٔ اندروید». */
    val title: String = "",
    /** Which ads it is for. */
    val category: com.careear.analyzer.data.profiles.ProfileCategory = com.careear.analyzer.data.profiles.ProfileCategory.Employment,
    val source: ResumeSource = ResumeSource.Pdf,
) {
    /** What to call it in lists: the user's title, else the target role, else the file. */
    val displayTitle: String
        get() = title.ifBlank { profile?.targetRole?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.').ifBlank { "رزومهٔ متنی" } }
}

/** How the résumé could be improved, as the AI judged it. */
@Serializable
data class ResumeReview(
    /** 0–100. */
    val score: Int = 0,
    val verdict: String = "",
    val sections: List<SectionScore> = emptyList(),
    val rewrites: List<Rewrite> = emptyList(),
    /** Gaps that came up in several saved analyses, most frequent first. */
    val recurringGaps: List<Gap> = emptyList(),
    val tips: List<String> = emptyList(),
    val createdAt: Long = 0,
    /** How many saved analyses the review drew gaps from. */
    val analysesUsed: Int = 0,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
) {
    @Serializable
    data class SectionScore(val name: String = "", val score: Int = 0, val comment: String = "")

    @Serializable
    data class Rewrite(
        val section: String = "",
        val original: String = "",
        /** In the résumé's own language, ready to paste into it. */
        val improved: String = "",
        /** Persian translation of [improved] when that is not already Persian. */
        val improvedFa: String = "",
        val why: String = "",
    )

    @Serializable
    data class Gap(val skill: String = "", val count: Int = 0, val advice: String = "")
}

/** The résumé in a shape that can be compared with ads. Missing fields keep their defaults. */
@Serializable
data class ResumeProfile(
    val name: String? = null,
    /** Current title, e.g. «توسعه‌دهندهٔ ارشد اندروید». */
    val title: String? = null,
    /** The kind of job the user is looking for, e.g. «اندروید»; reviews and ads are read for it. */
    val targetRole: String = "",
    /** junior, mid, senior, lead. */
    val seniority: String? = null,
    val yearsOfExperience: Float? = null,
    val summary: String? = null,
    val skills: List<String> = emptyList(),
    val experiences: List<Experience> = emptyList(),
    val education: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val location: String? = null,
) {
    @Serializable
    data class Experience(
        val role: String = "",
        val company: String? = null,
        val period: String? = null,
        val highlights: List<String> = emptyList(),
    )
}
