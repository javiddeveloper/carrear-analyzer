package com.careear.analyzer.data.reviews

import com.careear.analyzer.data.model.CompanyReviews
import com.careear.analyzer.data.model.ReviewSource

/**
 * Adapter pattern for company-review sites: each site has its own pages and raw data; an adapter
 * finds a company there and converts its reviews into the shared [CompanyReviews] model.
 */
interface CompanyReviewAdapter {
    val source: ReviewSource

    /** Reviews for the company, or null when the site has no page for it. */
    suspend fun reviewsFor(companyName: String): CompanyReviews?
}
