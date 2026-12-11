package com.careear.analyzer.data.adapter.eestekhdam

/** A job card exactly as read from e-Estekhdam's search results page. */
data class EEstekhdamJobDto(
    /** Short code at the start of the ad's path (`/kc1k1q-...`). */
    val id: String,
    val title: String,
    val company: String,
    /** Badges such as «فوری» and «جدید». */
    val badges: List<String>,
    val location: String,
    val contract: String,
    val salary: String,
    /** Site-relative path of the ad. */
    val path: String,
    val logo: String,
)
