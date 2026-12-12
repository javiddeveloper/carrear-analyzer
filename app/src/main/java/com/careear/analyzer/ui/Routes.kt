package com.careear.analyzer.ui

import com.careear.analyzer.data.model.JobPosting
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
object SearchRoute

/** The tapped ad travels as JSON so the detail screen can show its header right away. */
@Serializable
data class JobDetailRoute(val jobJson: String) {
    constructor(job: JobPosting) : this(Json.encodeToString(JobPosting.serializer(), job))

    val job: JobPosting get() = Json.decodeFromString(JobPosting.serializer(), jobJson)
}

// Bottom-bar destinations.
@Serializable
object ApplicationsRoute

@Serializable
object AnalysisRoute

@Serializable
object ProfileRoute

// Opened from the profile list.
@Serializable
object AlertsRoute

@Serializable
object ResumeRoute

@Serializable
object AboutRoute

/** Analysis of one ad, opened from its detail screen. */
@Serializable
data class JobAnalysisRoute(val jobJson: String, val rerun: Boolean = false) {
    constructor(job: JobPosting, rerun: Boolean = false) : this(Json.encodeToString(JobPosting.serializer(), job), rerun)

    val job: JobPosting get() = Json.decodeFromString(JobPosting.serializer(), jobJson)
}

@Serializable
object AiSettingsRoute

/** Ads the user hid with a swipe, opened from the profile. */
@Serializable
object HiddenJobsRoute

/** Ads the user bookmarked, opened from the profile. */
@Serializable
object SavedJobsRoute

@Serializable
object ResumeReviewRoute
