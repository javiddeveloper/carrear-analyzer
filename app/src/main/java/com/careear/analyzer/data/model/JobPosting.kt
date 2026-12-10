package com.careear.analyzer.data.model

import kotlinx.serialization.Serializable

/** The one job model the UI sees, whatever site it came from. */
@Serializable
data class JobPosting(
    val siteId: String,
    val id: String,
    val title: String,
    val company: String?,
    val details: List<String>,
    val postedAgo: String?,
    val url: String,
    val logoUrl: String? = null,
)

/** One page of search results, already converted to [JobPosting]. */
@Serializable
data class JobPage(
    val jobs: List<JobPosting>,
    val hasNextPage: Boolean,
)

/** Full ad, read from the ad's own page. */
@Serializable
data class JobDetail(
    val title: String,
    val company: String?,
    val logoUrl: String?,
    /** Short key/value facts (location, contract, salary, ...). */
    val facts: List<Fact>,
    /** Free-text parts of the ad (description, requirements, benefits, ...), in page order. */
    val sections: List<Section>,
) {
    @Serializable
    data class Fact(val label: String, val value: String)

    @Serializable
    data class Section(val title: String, val body: String)
}
