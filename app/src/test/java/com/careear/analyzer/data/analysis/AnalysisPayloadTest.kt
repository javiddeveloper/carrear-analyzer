package com.careear.analyzer.data.analysis

import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.JobDetail
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.ResumeProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisPayloadTest {
    private val job = JobPosting("s", "1", "Android Developer", "شرکت", emptyList(), null, "u")
    private val longAd = JobDetail("Android Developer", "شرکت", null, emptyList(), List(10) { JobDetail.Section("بخش $it", "متن ".repeat(500)) })
    private fun review(i: Int, position: String) =
        CompanyReview("s", "$i", null, null, position, null, null, null, "خیلی ".repeat(400), url = null)

    @Test fun adTextIsCut() = assertTrue(AnalysisPayload.adText(longAd).length <= AnalysisPayload.AD_CHARS + 1)

    @Test fun relatedReviewsFirstAndCapped() {
        val reviews = List(30) { review(it, if (it % 2 == 0) "Android Developer" else "Backend Developer") }
        val built = AnalysisPayload.build(ResumeProfile(targetRole = "اندروید"), job, longAd, reviews)
        assertEquals(AnalysisPayload.RELATED_REVIEWS, built.relatedReviews)
        assertEquals(AnalysisPayload.RELATED_REVIEWS + AnalysisPayload.OTHER_REVIEWS, built.totalReviews)
        // Ad, reviews and profile together stay small, whatever the company has.
        assertTrue("payload ${built.json.length} chars", built.json.length < 14_000)
    }

    @Test fun profileLeavesOutEmptyFields() {
        val built = AnalysisPayload.build(ResumeProfile(targetRole = "اندروید", skills = listOf("Kotlin")), job, longAd, emptyList())
        assertFalse(built.json.contains("null"))
        assertFalse(built.json.contains("\"education\""))
    }

    @Test fun adSignalsAreSentWhenKnown() {
        val signals = com.careear.analyzer.data.insights.AdSignals(
            daysOpen = 40, reposts = 3, companyAds90 = 5, marketMedian = 50f, marketCount = 12, salary = 40f to 40f,
        )
        val ctx = com.careear.analyzer.data.insights.JobInsight(null, emptyList(), null, null, false, signals)
        val json = AnalysisPayload.build(ResumeProfile(targetRole = "اندروید"), job, longAd, emptyList(), ctx).json
        assertTrue(json.contains("\"sameJobRepostedTimes\":3"))
        assertTrue(json.contains("\"salaryVsMarketPercent\":-20"))
        assertFalse(json.contains("employer"))
        assertFalse(json.contains("myHistory"))
    }

    @Test fun noContextSendsNoSignals() {
        val json = AnalysisPayload.build(ResumeProfile(targetRole = "اندروید"), job, longAd, emptyList()).json
        assertFalse(json.contains("adSignals"))
    }
}
