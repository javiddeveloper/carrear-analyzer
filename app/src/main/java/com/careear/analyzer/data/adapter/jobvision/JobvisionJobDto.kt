package com.careear.analyzer.data.adapter.jobvision

/** A job card exactly as read from Jobvision's search results page. */
data class JobvisionJobDto(
    val id: String,
    val title: String,
    val company: String,
    /** Location, salary, etc., in the order the card shows them. */
    val details: List<String>,
    val posted: String,
    val urgent: Boolean,
    /** Site-relative path of the ad, without the tracking query. */
    val path: String,
    val logo: String,
)
