package com.careear.analyzer.data.model

import kotlinx.serialization.Serializable

/** The user's résumé as the app keeps it. */
@Serializable
data class StoredResume(
    val fileName: String,
    val pages: Int,
    /** Text read from the PDF. */
    val text: String,
    val savedAt: Long,
    /** Built from [text] by the AI, then editable by the user; null until built. */
    val profile: ResumeProfile? = null,
)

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
