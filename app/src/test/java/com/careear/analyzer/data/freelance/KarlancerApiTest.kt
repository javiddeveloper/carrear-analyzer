package com.careear.analyzer.data.freelance

import com.careear.analyzer.data.adapter.sources.KarlancerAdapter
import com.careear.analyzer.data.model.JobPosting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KarlancerApiTest {
    private val raw = javaClass.classLoader!!.getResource("karlancer_project.json")!!.readText()
    private val job = JobPosting("karlancer", "2w6o797536ne", "x", null, emptyList(), null, "u")
    // A day before the project's deadline (2027-01-13).
    private val now = java.time.OffsetDateTime.parse("2027-01-12T00:24:06+03:30").toInstant().toEpochMilli()

    @Test fun readsTheWholeProject() {
        val d = KarlancerAdapter.parseApi(raw, job, now)
        assertEquals("ترجمه تخصصی متن ۸۰۰ کلمه‌ای کامپیوتری", d.title)
        val desc = d.sections.first { it.title == "شرح پروژه" }.body
        assertTrue(desc.startsWith("نیاز به یک مترجم حرفه ای"))
        assertTrue(desc.endsWith("در زمینه کامپیوتر دارم."))
        assertFalse(desc.contains("داشتن نمونه کار"))
        assertEquals("۱۳۴٬۴۰۰ تومان", d.project!!.budget)
        assertEquals("۵ روز", d.project!!.duration)
        assertEquals("۱ روز", d.project!!.timeLeft)
        assertEquals("باز", d.project!!.status)
        assertEquals("کارفرمای جدید", d.project!!.employerNote)
        assertTrue(d.project!!.skills.contains("ترجمه"))
    }

    @Test fun closedAfterDeadline() {
        val later = now + 3L * 24 * 3600 * 1000
        assertEquals("بسته", KarlancerAdapter.parseApi(raw, job, later).project!!.status)
    }
}
