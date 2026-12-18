package com.careear.analyzer.data.linkedin

import kotlinx.serialization.Serializable

/** One month of the company's headcount, as LinkedIn's «hiring trends» chart draws it. */
@Serializable
data class HeadcountPoint(val month: String, val count: Int)

/** «Where they live», «What they do», …: the top answers with how many people give each. */
@Serializable
data class PeopleFacet(val title: String, val items: List<FacetItem>)

@Serializable
data class FacetItem(val label: String, val count: Int)

/** What the company's LinkedIn pages (home, about, people) say about it. */
@Serializable
data class LinkedInInsights(
    val name: String,
    val url: String,
    val logo: String? = null,
    val tagline: String? = null,
    val industry: String? = null,
    val place: String? = null,
    val followers: String? = null,
    val employees: String? = null,
    /** «229 associated members»: people who list it as their workplace. */
    val members: String? = null,
    val overview: String? = null,
    val website: String? = null,
    val founded: String? = null,
    val verified: String? = null,
    val locations: List<String> = emptyList(),
    val headcount: List<HeadcountPoint> = emptyList(),
    /** «149%» employee growth. */
    val growth: String? = null,
    /** «Saloni and 2 others». */
    val recentHires: String? = null,
    val recentHirePhotos: List<String> = emptyList(),
    /** Clickable recently-hired people scraped from the company's LinkedIn Recent hires block. */
    val recentHirePeople: List<LinkedInPerson> = emptyList(),
    val facets: List<PeopleFacet> = emptyList(),
    val readAt: Long = System.currentTimeMillis(),
)

/** A comment the person left: on whose post, a piece of that post, the comment and how long ago. */
@Serializable
data class LinkedInComment(
    val postAuthor: String,
    val postText: String? = null,
    val postUrl: String? = null,
    val text: String,
    val ago: String? = null,
)

/** Who to look for at the company; [past] reads people who used to work there. */
@Serializable
data class PeopleQuery(
    val currentIds: List<String> = emptyList(),
    val pastIds: List<String> = emptyList(),
    val keywords: String = "",
    /** F, S, O: 1st, 2nd, 3rd+ connections; empty is everyone. */
    val network: List<String> = emptyList(),
)

@Serializable
data class LinkedInExperience(
    val title: String, val org: String?, val dates: String?, val place: String?, val description: String?,
    /** The company's logo on LinkedIn; null when it has no LinkedIn page. */
    val logo: String? = null,
)

@Serializable
data class LinkedInEducation(val school: String, val degree: String?, val dates: String?)

/** A person's profile page, with its experience and education pages. */
@Serializable
data class LinkedInProfile(
    val url: String,
    val name: String,
    val headline: String? = null,
    val degree: String? = null,
    val place: String? = null,
    val company: String? = null,
    val followers: String? = null,
    val connections: String? = null,
    val pronouns: String? = null,
    val about: String? = null,
    val hiring: String? = null,
    val photo: String? = null,
    val experience: List<LinkedInExperience> = emptyList(),
    val education: List<LinkedInEducation> = emptyList(),
    /** Read only for the user's own profile (a résumé from LinkedIn). */
    val skills: List<String> = emptyList(),
    /** Read with company logos (profiles saved before that are read again once). */
    val withLogos: Boolean = false,
    val readAt: Long = System.currentTimeMillis(),
) {
    /** The part after /in/ that LinkedIn's invite page takes. */
    val vanity: String get() = url.substringAfter("/in/").trim('/').substringBefore('/')
}
