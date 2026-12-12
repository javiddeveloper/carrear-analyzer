package com.careear.analyzer.data.model

import kotlinx.serialization.Serializable

/** The one job model the UI sees, whatever site it came from. */
@Serializable
data class JobPosting(
    val siteId: String,
    val id: String,
    val title: String,
    val company: String?,
    val details: List<String>,
    val postedAgo: String?,
    val url: String,
    val logoUrl: String? = null,
)

/** One page of search results, already converted to [JobPosting]. */
@Serializable
data class JobPage(
    val jobs: List<JobPosting>,
    val hasNextPage: Boolean,
)

/** Full ad, read from the ad's own page. */
@Serializable
data class JobDetail(
    val title: String,
    val company: String?,
    val logoUrl: String?,
    /** Short key/value facts (location, contract, salary, ...). */
    val facts: List<Fact>,
    /** Free-text parts of the ad (description, requirements, benefits, ...), in page order. */
    val sections: List<Section>,
    /** What the ad's page says about the company; null in ads read before this was kept. */
    val about: CompanyAbout? = null,
    /** For freelance projects: status, budget, deadline, employer and the other bids. */
    val project: com.careear.analyzer.data.freelance.ProjectInfo? = null,
) {
    /** The company's details from the page, with its introduction and industry taken from the ad's text when the page has no separate field. */
    fun companyAbout(): CompanyAbout {
        val a = about ?: CompanyAbout()
        return a.copy(
            description = a.description?.takeIf { it.isNotBlank() } ?: sections.firstOrNull { ABOUT_TITLE.containsMatchIn(it.title) }?.body,
            industry = a.industry?.takeIf { it.isNotBlank() } ?: facts.firstOrNull { it.label.contains("صنعت") }?.value,
        )
    }

    /** The ad's own text, without the company introduction (that has its own tab). */
    val adSections: List<Section> get() = sections.filterNot { ABOUT_TITLE.containsMatchIn(it.title) }

    /** Each field null when the page doesn't say. */
    @Serializable
    data class CompanyAbout(
        val description: String? = null,
        val website: String? = null,
        val industry: String? = null,
        val size: String? = null,
        val founded: String? = null,
        val address: String? = null,
        /** The company's own page on the job site. */
        val companyPage: String? = null,
    )

    @Serializable
    data class Fact(val label: String, val value: String)

    @Serializable
    data class Section(val title: String, val body: String)
}

/** Titles of the part of an ad that introduces the company. */
private val ABOUT_TITLE = Regex("""معرفی\s*(شرکت|سازمان|کارفرما)|درباره(ٔ|ی)?\s*(شرکت|ما|سازمان|کارفرما)|توصیف\s*شرکت""")
