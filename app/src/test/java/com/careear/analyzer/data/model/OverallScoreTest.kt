package com.careear.analyzer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OverallScoreTest {
    private fun analysis(score: Int, pos: Int, neu: Int, neg: Int) = JobAnalysis(
        score = score,
        company = JobAnalysis.CompanyInsight(sentiment = JobAnalysis.Sentiment(pos, neu, neg)),
    )

    @Test fun badReviewsPullAGoodMatchDown() {
        val a = analysis(85, 0, 0, 6)
        assertEquals(0, a.companyScore)
        assertEquals(60, a.overallScore)
    }

    @Test fun fewReviewsWeighLess() = assertEquals(72, analysis(85, 0, 0, 1).overallScore)

    @Test fun noReviewsKeepTheMatch() {
        val a = analysis(85, 0, 0, 0)
        assertNull(a.companyScore)
        assertEquals(85, a.overallScore)
    }
}
