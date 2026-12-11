package com.careear.analyzer.data.reviews.tajrobewiki

import android.net.Uri
import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.CompanyReviews
import com.careear.analyzer.data.model.ReviewSource
import com.careear.analyzer.data.reviews.CompanyReviewAdapter
import com.careear.analyzer.data.reviews.HttpClient
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** tajrobewiki.com: server-rendered pages; search, then the company page lists its reviews. */
class TajrobewikiAdapter(private val http: HttpClient) : CompanyReviewAdapter {
    override val source = ReviewSource("tajrobewiki", "ویکی‌تجربه")

    override suspend fun reviewsFor(companyName: String): CompanyReviews? {
        val company = findCompany(companyName) ?: return null
        val url = BASE + company.path
        return toDomain(Jsoup.parse(http.get(url), url), company)
    }

    private suspend fun findCompany(companyName: String): TajrobewikiCompanyDto? {
        for (candidate in PersianText.companyNameCandidates(companyName)) {
            val url = "$BASE/search?q=${Uri.encode(candidate)}"
            val companies = Jsoup.parse(http.get(url), url)
                .select("main a[href^=/companies/]")
                .filter { '?' !in it.attr("href") && it.parents().none { p -> p.tagName() == "article" } }
                .map { a ->
                    val path = a.attr("href")
                    val name = a.selectFirst("img")?.attr("alt")?.ifBlank { null }
                        ?: Uri.decode(path.substringAfterLast('/')).replace('-', ' ')
                    TajrobewikiCompanyDto(name, path)
                }
                .distinctBy { it.path }
            val wanted = PersianText.normalizeName(candidate)
            companies.firstOrNull { PersianText.normalizeName(it.name) == wanted }?.let { return it }
        }
        return null
    }

    /**
     * The company page cuts long reviews short ("…"); their full text is on each review's own page.
     * Failures keep the excerpt.
     */
    private suspend fun completeTruncated(cards: List<TajrobewikiReviewDto>): List<TajrobewikiReviewDto> = coroutineScope {
        val limit = Semaphore(4)
        cards.map { card ->
            async {
                val path = card.path
                if (path == null || !card.body.trimEnd().endsWith("…")) return@async card
                limit.withPermit {
                    runCatching {
                        val url = BASE + path
                        Jsoup.parse(http.get(url), url).selectFirst("p.dsk-read-body")?.wholeText()?.trim()
                    }.getOrNull()?.takeIf { it.length >= card.body.length - 1 }?.let { card.copy(body = it) } ?: card
                }
            }
        }.awaitAll()
    }

    private suspend fun toDomain(doc: Document, company: TajrobewikiCompanyDto): CompanyReviews {
        var name = company.name
        var rating: Float? = null
        var count: Int? = null
        for (s in doc.select("script[type=application/ld+json]")) {
            val o = runCatching { JSONObject(s.data()) }.getOrNull() ?: continue
            when (o.optString("@type")) {
                "Organization" -> name = o.optString("name").ifBlank { name }
                "EmployerAggregateRating" -> {
                    rating = o.optDouble("ratingValue").takeIf { !it.isNaN() }?.toFloat()
                    count = o.optInt("ratingCount")
                }
            }
        }
        // The page also lists reviews of other companies in the same industry («تجربه‌های مرتبط»): keep only this company's.
        val own = Uri.decode(company.path).trimEnd('/')
        val articles = doc.select("main article").filter { a ->
            a.select("a[href^=/companies/]").firstOrNull()?.let { Uri.decode(it.attr("href")).substringBefore('?').trimEnd('/') == own } == true
        }
        val cards = completeTruncated(articles.mapNotNull(::parseCard))
        val reviews = cards.map(::toDomain).sortedByDescending { it.timestamp ?: 0L }
        return CompanyReviews(
            sourceId = source.id,
            companyName = name,
            companyUrl = BASE + company.path,
            rating = rating,
            reviewCount = maxOf(count ?: 0, reviews.size),
            reviews = reviews,
        )
    }

    // Card: [company link (with kind label)] [meta spans] [rating/labels] [title link] [text].
    private fun parseCard(article: Element): TajrobewikiReviewDto? {
        val companyLink = article.selectFirst("a[href^=/companies/]")
        val metaRow = companyLink?.nextElementSibling()
        val badgeRow = metaRow?.nextElementSibling()
        val body = article.selectFirst("p")?.wholeText()?.trim().orEmpty()
        if (body.isEmpty()) return null
        return TajrobewikiReviewDto(
            path = article.selectFirst("a[href^=/experiences/]")?.attr("href"),
            kind = companyLink?.children()?.lastOrNull()?.text()?.trim(),
            meta = metaRow?.select("span > span")?.map { it.text().trim() }?.filter { it.isNotEmpty() }.orEmpty(),
            badges = badgeRow?.select("span")?.map { it.text().trim() }?.filter { it.isNotEmpty() }.orEmpty(),
            title = article.selectFirst("a[href^=/experiences/]")?.text()?.trim(),
            body = body.replace(Regex("\n{3,}"), "\n\n"),
        )
    }

    private fun toDomain(dto: TajrobewikiReviewDto): CompanyReview {
        val date = dto.meta.firstOrNull { PersianText.parseJalaliText(it) != null }
        val ratingText = dto.badges.firstOrNull { RATING.matches(PersianText.toLatinDigits(it)) }
        // Meta is [author, position, date, period]; position is whatever isn't author/date/period.
        val position = dto.meta.drop(1).firstOrNull { it != date && " تا " !in it }
        return CompanyReview(
            sourceId = source.id,
            id = dto.path ?: dto.body.hashCode().toString(),
            kind = dto.kind,
            title = dto.title,
            position = position,
            rating = ratingText?.let { PersianText.toLatinDigits(it).toFloatOrNull() },
            dateText = date,
            timestamp = date?.let(PersianText::parseJalaliText),
            body = dto.body,
            tags = dto.badges.filter { it != ratingText } + dto.meta.filter { " تا " in it },
            url = dto.path?.let { BASE + it },
        )
    }

    private companion object {
        const val BASE = "https://tajrobewiki.com"
        val RATING = Regex("""\d(\.\d)?""")
    }
}
