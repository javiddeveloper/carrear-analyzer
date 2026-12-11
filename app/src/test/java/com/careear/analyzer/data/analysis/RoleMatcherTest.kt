package com.careear.analyzer.data.analysis

import com.careear.analyzer.data.model.CompanyReview
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleMatcherTest {
    private fun review(position: String? = null, body: String = "") =
        CompanyReview("s", "1", null, null, position, null, null, null, body, url = null)

    private val android = RoleMatcher.termsFor("اندروید")

    @Test fun persianTargetMatchesEnglishPosition() = assertTrue(RoleMatcher.isRelevant(review("Android Developer"), android))

    @Test fun matchesRoleMentionedInText() = assertTrue(RoleMatcher.isRelevant(review(body = "توی تیم اندروید بودم"), android))

    @Test fun backendReviewIsNotAndroid() = assertFalse(RoleMatcher.isRelevant(review("Backend Developer", "تیم بک‌اند خوب بود"), android))

    @Test fun wholeWordsOnly() {
        val ai = RoleMatcher.termsFor("AI")
        assertFalse(RoleMatcher.isRelevant(review(body = "send me an email"), ai))
        assertTrue(RoleMatcher.isRelevant(review("AI engineer"), ai))
    }

    @Test fun emptyTargetMatchesNothing() = assertFalse(RoleMatcher.isRelevant(review("Android"), RoleMatcher.termsFor(" ")))
}
