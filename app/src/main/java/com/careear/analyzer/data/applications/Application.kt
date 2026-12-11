package com.careear.analyzer.data.applications

import kotlinx.serialization.Serializable

/** Where an application stands, in the same few steps for every site. */
@Serializable
enum class Stage(val label: String) {
    Sent("ارسال‌شده"),
    Seen("دیده‌شده"),
    Interview("مصاحبه"),
    Hired("استخدام"),
    Rejected("ردشده"),
    Closed("بسته‌شده"),
}

/** One résumé the user sent on a job site, as the site reports it now. */
@Serializable
data class TrackedApplication(
    val siteId: String,
    /** The site's own id of the application. */
    val id: String,
    val title: String,
    val company: String,
    val logoUrl: String? = null,
    val url: String? = null,
    val stage: Stage,
    /** The site's own wording, e.g. «ارزیابی اولیه». */
    val status: String,
    /** As the site writes it, e.g. «۱۹ آذر ۱۴۰۵» or «۷ روز پیش». */
    val appliedAt: String? = null,
    /** When the employer first opened it, as the site writes it; null if not yet or unknown. */
    val seenAt: String? = null,
    /** Position in the site's own list (newest first). */
    val order: Int = 0,
    /** When this app first saw the application. */
    val trackedSince: Long = 0,
    /** When this app last saw its status change. */
    val changedAt: Long = 0,
    val history: List<StatusChange> = emptyList(),
) {
    val key get() = "$siteId:$id"

    /**
     * The ad this application was sent to, for the app's own ad screen. The ad's id is the last
     * part of its link (Jobinja's code, Jobvision's number); null when there's no link.
     */
    fun toJob(): com.careear.analyzer.data.model.JobPosting? {
        val link = url?.substringBefore('?')?.trimEnd('/') ?: return null
        val jobId = Regex("/jobs/([^/]+)").find(link)?.groupValues?.get(1) ?: return null
        return com.careear.analyzer.data.model.JobPosting(
            siteId = siteId, id = jobId, title = title, company = company.ifBlank { null },
            details = emptyList(), postedAgo = null, url = link, logoUrl = logoUrl,
        )
    }
}

@Serializable
data class StatusChange(val stage: Stage, val status: String, val at: Long)

/** A status the app noticed changing since the last check. */
data class ApplicationChange(val application: TrackedApplication, val previous: TrackedApplication)

/** What one site returned: its applications, or why it couldn't. */
sealed interface SiteResult {
    data class Ok(val items: List<TrackedApplication>) : SiteResult
    /** The site wants the user signed in again. */
    data object NeedsLogin : SiteResult
    data class Failed(val message: String) : SiteResult
}
