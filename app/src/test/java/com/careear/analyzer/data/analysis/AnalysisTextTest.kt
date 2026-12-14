package com.careear.analyzer.data.analysis

import com.careear.analyzer.data.model.JobAnalysis
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.SavedAnalysis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisTextTest {
    private val job = JobPosting(siteId = "jobinja", id = "42", title = "برنامه‌نویس اندروید", company = "کافه بازار", details = emptyList(), postedAgo = null, url = "https://jobinja.ir/42")

    private fun saved(a: JobAnalysis) = SavedAnalysis(job = job, targetRole = "Android developer", analysis = a, createdAt = 1_765_000_000_000)

    @Test fun fullReportHasEveryPart() {
        val text = AnalysisText.of(
            saved(
                JobAnalysis(
                    score = 72, verdict = "مناسب است.",
                    breakdown = JobAnalysis.Breakdown(80, 60, 70, 75),
                    requirements = listOf(
                        JobAnalysis.Requirement("Kotlin", "met", "۵ سال"),
                        JobAnalysis.Requirement("Flutter", "missing"),
                    ),
                    strengths = listOf("Compose"), gaps = listOf("تست"), resumeTips = listOf("پروژهٔ Compose را بالا بیاورید"),
                    company = JobAnalysis.CompanyInsight(summary = "خوب", redFlags = listOf("اضافه‌کاری"), sentiment = JobAnalysis.Sentiment(3, 0, 1)),
                    interviewQuestions = listOf("Coroutine چیست؟"),
                    decision = JobAnalysis.Decision("apply", "تطابق خوب"),
                    chance = JobAnalysis.Chance(40, "رقابت زیاد"),
                )
            ),
            siteName = "جابینجا",
        )
        listOf(
            "تحلیل آگهی: برنامه‌نویس اندروید", "کافه بازار، از جابینجا", "برای «Android developer»",
            "امتیاز کلی:", "تطابق رزومه: ۷۲٪", "مهارت‌ها ۸۰٪", "پیشنهاد: بفرستید؛ تطابق خوب", "شانس پاسخ: ۴۰٪؛ رقابت زیاد",
            "جمع‌بندی:\nمناسب است.", "✓ Kotlin (۵ سال)", "✗ Flutter", "نقاط قوت:\n• Compose", "کمبودها:\n• تست",
            "هشدارها:\n• اضافه‌کاری", "سؤال‌های احتمالی مصاحبه:\n• Coroutine چیست؟", "آگهی: https://jobinja.ir/42",
        ).forEach { assertTrue("missing «$it» in:\n$text", text.contains(it)) }
    }

    @Test fun emptyPartsAreLeftOut() {
        val text = AnalysisText.of(saved(JobAnalysis(score = 50, verdict = "متوسط")))
        assertFalse(text.contains("نقاط قوت"))
        assertFalse(text.contains("هشدارها"))
        assertFalse(text.contains("پیشنهاد:"))
        // No company reviews: the overall score is the résumé match.
        assertTrue(text.contains("امتیاز کلی: ۵۰٪"))
        assertFalse(text.contains("اعتبار شرکت"))
        assertFalse(text.endsWith("\n"))
    }

    @Test fun noSiteNameKeepsCompanyLine() {
        val first = AnalysisText.of(saved(JobAnalysis())).lines().take(2)
        assertEquals(listOf("تحلیل آگهی: برنامه‌نویس اندروید", "کافه بازار"), first)
    }
}
