package com.careear.analyzer.data.adapter.karboom

/** A job card exactly as read from Karboom's search results page. */
data class KarboomJobDto(
    /** Short code in the ad's path (`/jobs/{id}/{slug}`). */
    val id: String,
    val title: String,
    val company: String,
    val location: String,
    /** Card tags such as «فوری» or «پیگیری قطعی». */
    val tags: List<String>,
    val posted: String,
    val url: String,
    val logo: String,
)
