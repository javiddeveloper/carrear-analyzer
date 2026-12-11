package com.careear.analyzer.data.adapter.irantalent

/** A job card exactly as read from IranTalent's search results page. */
data class IranTalentJobDto(
    /** Numeric id at the end of the ad's path (`/job/{slug}/{id}`). */
    val id: String,
    val title: String,
    val company: String,
    val location: String,
    /** Other short facts on the card (salary, work mode, ...). */
    val details: List<String>,
    val posted: String,
    /** Promoted by the employer; pinned above the newest ads. */
    val boosted: Boolean,
    val path: String,
    val logo: String,
)
