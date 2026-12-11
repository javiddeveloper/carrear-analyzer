package com.careear.analyzer.data.reviews.tajrobegithub

import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.CompanyReviews
import com.careear.analyzer.data.model.ReviewSource
import com.careear.analyzer.data.reviews.CompanyReviewAdapter
import com.careear.analyzer.data.reviews.HttpClient
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * tajrobe.github.io: a static site. Companies are matched against its public index
 * (search.json); each company page has all its reviews with machine-readable dates and ratings.
 */
class TajrobeGithubAdapter(private val http: HttpClient) : CompanyReviewAdapter {
    override val source = ReviewSource("tajrobe-github", "تجربه‌های کاری")

    private val indexLock = Mutex()
    private var index: List<TajrobeCompanyDto>? = null

    override suspend fun reviewsFor(companyName: String): CompanyReviews? {
        val company = findCompany(companyName) ?: return null
        val url = BASE + company.path
        val doc = Jsoup.parse(http.get(url), url)
        val reviews = doc.select("main article").mapNotNull(::parseCard).map { toDomain(it, url) }
            .sortedByDescending { it.timestamp ?: 0L }
        return CompanyReviews(
            sourceId = source.id,
            companyName = company.title,
            companyUrl = url,
            rating = company.rate,
            reviewCount = maxOf(company.reviewCount, reviews.size),
            reviews = reviews,
        )
    }

    private suspend fun findCompany(companyName: String): TajrobeCompanyDto? {
        val all = loadIndex()
        for (candidate in PersianText.companyNameCandidates(companyName)) {
            val wanted = PersianText.normalizeName(candidate)
            all.firstOrNull { c ->
                PersianText.normalizeName(c.title) == wanted ||
                    PersianText.normalizeName(c.titleEn) == wanted ||
                    PersianText.normalizeName(c.slug) == wanted
            }?.let { return it }
        }
        return null
    }

    private suspend fun loadIndex(): List<TajrobeCompanyDto> = indexLock.withLock {
        index ?: JSONArray(http.get("$BASE/assets/search.json")).let { arr ->
            (0 until arr.length()).map { arr.getJSONObject(it) }.map { o ->
                TajrobeCompanyDto(
                    title = o.optString("title"),
                    titleEn = o.optString("title_en"),
                    slug = o.optString("company_slug"),
                    path = o.optString("url"),
                    rate = o.optDouble("rate").takeIf { !it.isNaN() }?.toFloat(),
                    reviewCount = o.optInt("review_count"),
                )
            }
        }.also { index = it }
    }

    // <article data-date data-rate data-state> → [header: h3, time] [content: text, pros/cons, note]
    private fun parseCard(article: Element): TajrobeReviewDto? {
        val content = article.children().getOrNull(1) ?: return null
        val body = content.children().firstOrNull()?.wholeText()
            ?.lines()?.joinToString("\n") { it.trim() }
            ?.replace(Regex("\n{3,}"), "\n\n")?.trim().orEmpty()
        if (body.isEmpty()) return null
        val points = content.select("span").map { it.text().trim() }
        return TajrobeReviewDto(
            epochSeconds = article.attr("data-date").toLongOrNull(),
            rate = article.attr("data-rate").toFloatOrNull(),
            state = article.attr("data-state").ifBlank { null },
            heading = article.selectFirst("h3")?.text()?.trim(),
            dateText = article.selectFirst("time")?.text()?.trim(),
            body = body,
            pros = points.filter { it.startsWith("+") }.map { it.removePrefix("+").trim() },
            cons = points.filter { it.startsWith("−") || it.startsWith("-") }.map { it.drop(1).trim() },
        )
    }

    /** Reviews have no page of their own: they link to the company's page, where they're listed. */
    private fun toDomain(dto: TajrobeReviewDto, pageUrl: String): CompanyReview {
        val position = dto.heading?.takeIf { '|' in it }?.substringBefore('|')?.trim()
        return CompanyReview(
            sourceId = source.id,
            id = "${dto.epochSeconds}-${dto.body.hashCode()}",
            kind = dto.state,
            title = null,
            position = position,
            rating = dto.rate,
            // <time> is filled by the page's script; build the date from data-date instead.
            dateText = dto.epochSeconds?.let { PersianText.formatJalali(it * 1000) } ?: dto.dateText,
            timestamp = dto.epochSeconds?.times(1000),
            body = dto.body,
            pros = dto.pros,
            cons = dto.cons,
            url = pageUrl,
        )
    }

    private companion object { const val BASE = "https://tajrobe.github.io" }
}
