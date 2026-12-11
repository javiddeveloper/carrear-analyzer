package com.careear.analyzer.data.analysis

import com.careear.analyzer.data.model.CompanyReview

/**
 * Tells which reviews are about the user's target role, so an Android developer reads about the
 * mobile team rather than backend or frontend. Matches the role's words and their common
 * Persian/English spellings in the reviewer's position, title and text.
 */
object RoleMatcher {
    private val SYNONYMS: List<Set<String>> = listOf(
        setOf("android", "اندروید", "اندرويد"),
        setOf("ios", "آی‌او‌اس", "آی او اس", "swift"),
        setOf("mobile", "موبایل", "flutter", "فلاتر", "react native"),
        setOf("backend", "back-end", "back end", "بک‌اند", "بک اند", "بکند", "بک‌اند"),
        setOf("frontend", "front-end", "front end", "فرانت‌اند", "فرانت اند", "فرانت", "فرانتند"),
        setOf("devops", "دواپس", "sre", "زیرساخت"),
        setOf("data", "دیتا", "داده", "machine learning", "یادگیری ماشین", "ml", "ai"),
        setOf("qa", "test", "تست", "تستر", "کنترل کیفیت"),
        setOf("ui", "ux", "designer", "طراح", "دیزاینر", "طراحی"),
        setOf("product", "محصول", "پروداکت", "pm"),
        setOf("fullstack", "full-stack", "full stack", "فول‌استک", "فول استک"),
    )

    /** The words that mean [targetRole], lower-cased. */
    fun termsFor(targetRole: String): Set<String> {
        val role = targetRole.lowercase().trim()
        if (role.isEmpty()) return emptySet()
        val own = role.split(Regex("[\\s،,/]+")).filter { it.length >= 2 }.toSet() + role
        return own + SYNONYMS.filter { group -> group.any { it in role } }.flatten()
    }

    fun isRelevant(review: CompanyReview, terms: Set<String>): Boolean {
        if (terms.isEmpty()) return false
        val text = listOfNotNull(review.position, review.title, review.body).joinToString(" ").lowercase()
        return terms.any { term -> containsWord(text, term) }
    }

    /** Whole-word match, so «ai» doesn't hit «email». */
    private fun containsWord(text: String, term: String): Boolean {
        var i = text.indexOf(term)
        while (i >= 0) {
            val before = text.getOrNull(i - 1)
            val after = text.getOrNull(i + term.length)
            if ((before == null || !before.isLetterOrDigit()) && (after == null || !after.isLetterOrDigit())) return true
            i = text.indexOf(term, i + 1)
        }
        return false
    }
}
