package com.careear.analyzer.data.reviews.tajrobewiki

/** A company link from tajrobewiki.com search results. */
data class TajrobewikiCompanyDto(val name: String, val path: String)

/** One review card exactly as tajrobewiki.com shows it. */
data class TajrobewikiReviewDto(
    val path: String?,
    val kind: String?,
    /** Author, position, date and employment period, in card order. */
    val meta: List<String>,
    /** Rating and labels such as interview result/difficulty. */
    val badges: List<String>,
    val title: String?,
    val body: String,
)
