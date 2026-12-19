package com.careear.analyzer.data.salary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class JobvisionSalaryTest {

    @Test
    fun parsesJobVisionSalaryListAndComputesStats() {
        val json = """
            {
              "isSuccess": true,
              "data": {
                "jobPosts": [
                  {"title": "برنامه نویس اندروید", "salary": {"min": 40, "max": 60}, "seniorityLevel": {"titleFa": "کارشناس"}},
                  {"title": "توسعه دهنده ارشد اندروید", "salary": {"min": 80, "max": 120}, "seniorityLevel": {"titleFa": "کارشناس ارشد"}},
                  {"title": "Android Senior", "salary": {"min": 90, "max": 130}, "seniorityLevel": {"titleFa": "کارشناس ارشد"}},
                  {"title": "توسعه دهنده ارشد موبایل", "salary": {"min": 100, "max": 140}, "seniorityLevel": {"titleFa": "کارشناس ارشد"}},
                  {"title": "توافقی", "salary": null, "seniorityLevel": {"titleFa": "کارشناس"}}
                ]
              }
            }
        """.trimIndent()

        val page = JobvisionSalaryClient.parseJobPostSalaries(json)
        assertEquals(5, page.totalReturned)
        assertEquals(4, page.samples.size)

        val senior = JobvisionSalaryClient.computeBenchmark(
            samples = page.samples,
            positionTitle = "Android",
            seniority = SeniorityFilter.Senior,
            year = 1405,
        )
        assertNotNull(senior)
        assertEquals(3, senior!!.sampleCount)
        assertEquals(SeniorityFilter.Senior.label, senior.seniority)
        assertEquals(80, senior.minMillion)
        assertEquals(110, senior.medianMillion)
        assertEquals(140, senior.maxMillion)

        // When seniority filter has fewer than 3 samples, falls back to all samples.
        val mid = JobvisionSalaryClient.computeBenchmark(
            samples = page.samples,
            positionTitle = "Android",
            seniority = SeniorityFilter.Mid,
            year = 1405,
        )
        assertNotNull(mid)
        assertEquals(4, mid!!.sampleCount)
        assertEquals(SeniorityFilter.All.label, mid.seniority)
    }

    @Test
    fun autoMatchesCommonPositions() {
        val all = JobvisionSalaryClient.FALLBACK_POSITIONS
        assertEquals("Android", JobvisionSalaryClient.matchPosition(all, "برنامه‌نویس اندروید ارشد", "")?.keyword)
        assertEquals("Java", JobvisionSalaryClient.matchPosition(all, "Backend Developer", "جاوا Spring")?.keyword)
        assertEquals("Flutter", JobvisionSalaryClient.matchPosition(all, "توسعه‌دهنده فلاتر", "")?.keyword)
        assertNull(JobvisionSalaryClient.matchPosition(all, "آشپز سنتی", "آشپز"))
    }

    @Test
    fun detectsSeniorityFromTitle() {
        assertEquals(SeniorityFilter.Senior, JobvisionSalaryClient.detectSeniority("Senior Android Developer"))
        assertEquals(SeniorityFilter.Senior, JobvisionSalaryClient.detectSeniority("برنامه‌نویس ارشد اندروید"))
        assertEquals(SeniorityFilter.Lead, JobvisionSalaryClient.detectSeniority("Tech Lead / مدیر فنی"))
        assertEquals(SeniorityFilter.Junior, JobvisionSalaryClient.detectSeniority("کارآموز جاوا"))
        assertEquals(SeniorityFilter.Mid, JobvisionSalaryClient.detectSeniority("کارشناس اندروید"))
    }

    @Test
    fun onlyAdsNamingThePositionCount() {
        val pos = JobvisionSalaryClient.FALLBACK_POSITIONS
        val android = JobvisionSalaryClient.titleMatcher(pos.first { it.id == "sw:33" })
        assertEquals(true, android.containsMatchIn("برنامه نویس اندروید"))
        assertEquals(true, android.containsMatchIn("Senior Android Developer"))
        assertEquals(false, android.containsMatchIn("سفیر موتور (Mega Lab)"))
        assertEquals(false, android.containsMatchIn("برنامه نویس Unity"))
        val java = JobvisionSalaryClient.titleMatcher(pos.first { it.id == "sw:31" })
        assertEquals(true, java.containsMatchIn("برنامه‌نویس Java (Spring)"))
        assertEquals(false, java.containsMatchIn("JavaScript Developer"))
        assertEquals(false, java.containsMatchIn("برنامه نویس جاوا اسکریپت"))
        val qa = JobvisionSalaryClient.titleMatcher(pos.first { it.id == "cat:261" })
        assertEquals(true, qa.containsMatchIn("کارشناس تست نرم افزار"))
        assertEquals(false, qa.containsMatchIn("مسئول رزرواسیون هتل"))
    }
}
