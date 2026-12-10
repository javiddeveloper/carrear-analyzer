package com.careear.analyzer.data.reviews.tajrobegithub

/** An entry of tajrobe.github.io's public company index (`/assets/search.json`). */
data class TajrobeCompanyDto(
    val title: String,
    val titleEn: String,
    val slug: String,
    val path: String,
    val rate: Float?,
    val reviewCount: Int,
)

/** One review as tajrobe.github.io renders it. */
data class TajrobeReviewDto(
    val epochSeconds: Long?,
    val rate: Float?,
    /** Employment type, e.g. "تمام وقت" or "مصاحبه". */
    val state: String?,
    /** "Position | type" or just the type. */
    val heading: String?,
    val dateText: String?,
    val body: String,
    val pros: List<String>,
    val cons: List<String>,
)
