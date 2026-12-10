package com.careear.analyzer.data.model

import kotlinx.serialization.Serializable

/** A review site (Tajrobewiki, Tajrobe, ...). */
@Serializable
data class ReviewSource(val id: String, val name: String)

/** What one review site says about one company. */
@Serializable
data class CompanyReviews(
    val sourceId: String,
    /** Company name as the review site writes it. */
    val companyName: String,
    val companyUrl: String,
    /** Average rating out of 5, when the site shows one. */
    val rating: Float?,
    val reviewCount: Int,
    /** Newest first. */
    val reviews: List<CompanyReview>,
)

@Serializable
data class CompanyReview(
    val sourceId: String,
    val id: String,
    /** e.g. "تجربه کاری", "مصاحبه", "تمام وقت". */
    val kind: String?,
    val title: String?,
    /** Job title of the reviewer, when given. */
    val position: String?,
    val rating: Float?,
    /** Date as the site shows it (Persian calendar). */
    val dateText: String?,
    /** Milliseconds since epoch; used to sort reviews from all sites together, newest first. */
    val timestamp: Long?,
    val body: String,
    val pros: List<String> = emptyList(),
    val cons: List<String> = emptyList(),
    /** Extra labels such as interview result or difficulty. */
    val tags: List<String> = emptyList(),
    val url: String?,
)
