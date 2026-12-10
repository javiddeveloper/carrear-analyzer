package com.careear.analyzer.data.adapter.jobinja

/** A job card exactly as read from Jobinja's search results page. */
data class JobinjaJobDto(
    val code: String,
    val companySlug: String,
    val title: String,
    val meta: List<String>,
    val passedDays: String,
    val url: String,
    val logo: String,
)
