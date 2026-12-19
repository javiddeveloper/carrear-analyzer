package com.careear.analyzer.ui

import com.careear.analyzer.data.model.JobPosting
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The first-run intro. */
@Serializable
object IntroRoute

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

@Serializable
object RecentJobsRoute

@Serializable
object SettingsRoute

@Serializable
object SourcesRoute

/** Companies the user follows, opened from the profile. */
@Serializable
object FollowedCompaniesRoute

/** A person on LinkedIn, opened from the ad's LinkedIn tab. */
@Serializable
data class LinkedInPersonRoute(
    val url: String, val name: String, val photo: String? = null, val headline: String? = null,
    /** The ad and why this person: the AI writes the invite note from it. */
    val jobTitle: String? = null, val company: String? = null, val kind: String? = null,
)

/** A company found by name, with its open ads. */
@Serializable
data class CompanyRoute(val hitJson: String) {
    constructor(hit: com.careear.analyzer.data.company.CompanyHit) : this(kotlinx.serialization.json.Json.encodeToString(com.careear.analyzer.data.company.CompanyHit.serializer(), hit))
    val hit get() = kotlinx.serialization.json.Json.decodeFromString(com.careear.analyzer.data.company.CompanyHit.serializer(), hitJson)
}

/** Ads the user hid with a swipe, opened from the profile. */
@Serializable
object HiddenJobsRoute

/** Ads the user bookmarked, opened from the profile. */
@Serializable
object SavedJobsRoute


/** One résumé of the library. */
@Serializable
data class ResumeDetailRoute(val id: String)

/** A pasted résumé: a new one ([id] null) for [category], or the text of an existing one. */
@Serializable
data class ResumeTextRoute(val id: String? = null, val category: String = "Employment", val title: String = "")

/** «هوش مصنوعی»: connections and the knowledge base. */
@Serializable
object AiHubRoute

/** The knowledge base entries for one scope («All», «Employment», «Freelance»). */
@Serializable
data class KnowledgeRoute(val scope: String)

/** «پرسش و پاسخ» for one scope. */
@Serializable
data class KnowledgeInterviewRoute(val scope: String)
