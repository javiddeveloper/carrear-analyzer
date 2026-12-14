package com.careear.analyzer.data.sent

import com.careear.analyzer.data.applications.TrackedApplication
import com.careear.analyzer.data.freelance.BidRecord
import com.careear.analyzer.data.freelance.BidStatus
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.StoredResume

/**
 * One ad's sends, put together from the app's own log, the site's list of applications and the
 * bid record, newest first. Sends from before the log existed still show, without the résumé.
 */
object SendHistory {
    data class Item(
        val kind: SendKind,
        /** When the app recorded it; null when only the site's own date is known. */
        val at: Long?,
        /** The site's own date wording, e.g. «۱۹ آذر ۱۴۰۵». */
        val siteDate: String? = null,
        /** Where it stands now: the site's wording for an application, the bid's status for a bid. */
        val status: String? = null,
        val resume: StoredResume? = null,
        val resumeChosen: Boolean = false,
        val message: String = "",
        val amount: Long = 0,
        val days: Int = 0,
        /** From the app's own log, so the résumé is known (null then means there was none). */
        val logged: Boolean = false,
    )

    /** Whether [entry] is about [job]: the same ad, or the site application [application] points at. */
    fun matches(entry: SendEntry, job: JobPosting, application: TrackedApplication?): Boolean =
        entry.job.siteId == job.siteId && (
            entry.job.id == job.id ||
                (application?.url != null && entry.job.url.isNotBlank() && entry.job.url.trimEnd('/') == application.url.substringBefore('?').trimEnd('/'))
            )

    fun of(job: JobPosting, log: List<SendEntry>, application: TrackedApplication?, bid: BidRecord?): List<Item> {
        val mine = log.filter { matches(it, job, application) }
        val items = mutableListOf<Item>()
        val appStatus = application?.let { a -> a.status.ifBlank { a.stage.label } + (a.seenAt?.let { " · کارفرما دید $it" } ?: "") }
        val bidStatus = bid?.let { b -> b.status.label + (b.projectStatus?.let { " · پروژه $it" } ?: "") }
        mine.forEach { e ->
            items += Item(
                kind = e.kind, at = e.at,
                siteDate = if (e.kind == SendKind.Application) application?.appliedAt else null,
                status = if (e.kind == SendKind.Application) appStatus else bidStatus,
                resume = e.resume, resumeChosen = e.resumeChosen,
                message = e.message, amount = e.amount, days = e.days, logged = true,
            )
        }
        // Sent before the log existed: the site (or the bid) still knows about it.
        if (application != null && mine.none { it.kind == SendKind.Application }) {
            items += Item(SendKind.Application, at = null, siteDate = application.appliedAt, status = appStatus)
        }
        if (bid != null && bid.status != BidStatus.Draft && mine.none { it.kind == SendKind.Bid }) {
            items += Item(SendKind.Bid, at = bid.sentAt, status = bidStatus, message = bid.draft.text, amount = bid.draft.amount, days = bid.draft.days)
        }
        return items.sortedByDescending { it.at ?: application?.trackedSince ?: 0L }
    }
}
