package com.careear.analyzer.data.reviews

import com.careear.analyzer.data.cache.JsonCache
import com.careear.analyzer.data.cache.Loaded
import com.careear.analyzer.data.model.CompanyReviews
import com.careear.analyzer.data.model.ReviewSource
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.builtins.nullable

/** Company reviews from every review site, through their adapters, cached. */
class ReviewRepository(
    private val cache: JsonCache,
    private val adapters: List<CompanyReviewAdapter>,
) {
    val sources: List<ReviewSource> get() = adapters.map { it.source }

    /** One flow per site; a null value means the site has no page for this company. */
    fun reviews(sourceId: String, companyName: String): Flow<Loaded<CompanyReviews?>> {
        val adapter = adapters.first { it.source.id == sourceId }
        val key = "reviews2:$sourceId:${PersianText.normalizeName(companyName)}"
        return cache.cachedThenFresh(key, CompanyReviews.serializer().nullable) { adapter.reviewsFor(companyName) }
    }

    /** Reads the site now (for the background check) and refreshes the cache; null = no page for the company. */
    suspend fun fresh(sourceId: String, companyName: String): CompanyReviews? {
        val adapter = adapters.first { it.source.id == sourceId }
        val value = adapter.reviewsFor(companyName)
        cache.put("reviews2:$sourceId:${PersianText.normalizeName(companyName)}", CompanyReviews.serializer().nullable, value)
        return value
    }
}
