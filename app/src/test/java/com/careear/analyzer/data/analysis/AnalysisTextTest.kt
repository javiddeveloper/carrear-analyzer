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

    private val rich = JobAnalysis(
        score = 72, verdict = "مناسب است.",
        requirements = listOf(JobAnalysis.Requirement("Kotlin", "met")),
        strengths = listOf("Compose"), gaps = listOf("تست"),
        company = JobAnalysis.CompanyInsight(summary = "خوب", sentiment = JobAnalysis.Sentiment(3, 0, 1)),
        interviewQuestions = listOf("Coroutine چیست؟"),
    )

    @Test fun eachPartHasOnlyItsOwnContent() {
        val s = saved(rich)
        val req = AnalysisText.part(s, AnalysisText.Part.Requirements)
        assertTrue(req.startsWith("نیازمندی‌ها · تحلیل آگهی «برنامه‌نویس اندروید»"))
        assertTrue(req.contains("✓ Kotlin"))
        assertFalse(req.contains("Compose"))
        assertFalse(req.contains("امتیاز کلی"))
        assertTrue(req.endsWith("آگهی: https://jobinja.ir/42"))

        val fit = AnalysisText.part(s, AnalysisText.Part.Fit)
        assertTrue(fit.contains("نقاط قوت:\n• Compose") && fit.contains("کمبودها:\n• تست"))
        assertFalse(fit.contains("Kotlin"))

        val company = AnalysisText.part(s, AnalysisText.Part.Company)
        assertTrue(company.contains("نظر کارکنان: ۳ مثبت، ۰ بی‌طرف، ۱ منفی"))
        assertTrue(AnalysisText.part(s, AnalysisText.Part.Interview).contains("• Coroutine چیست؟"))
    }

    @Test fun reviewsUseFullTextWhenOnlyAnExcerptWasKept() {
        val s = saved(rich).copy(
            reviews = listOf(
                com.careear.analyzer.data.model.ReviewRef(
                    sourceId = "tajrobe", title = "محیط خوب", position = "اندروید", rating = 4f,
                    snippet = "کوتاه…", url = "https://x/1",
                ),
            ),
        )
        val text = AnalysisText.part(s, AnalysisText.Part.Reviews, fullTexts = mapOf("https://x/1" to "متن کامل تجربه"))
        assertTrue(text.contains("۱. محیط خوب · اندروید · امتیاز ۴ از ۵"))
        assertTrue(text.contains("متن کامل تجربه"))
        assertFalse(text.contains("کوتاه…"))
    }

    @Test fun anEmptyPartSaysSo() {
        val text = AnalysisText.part(saved(JobAnalysis()), AnalysisText.Part.Interview)
        assertTrue(text.contains("چیزی در این بخش نیست."))
    }

    @Test fun everyTabHasAPart() {
        // The report's tabs map onto the parts by name.
        assertEquals(
            listOf("Summary", "Requirements", "Fit", "Company", "LinkedIn", "Reviews", "Interview"),
            AnalysisText.Part.entries.map { it.name },
        )
    }
}
