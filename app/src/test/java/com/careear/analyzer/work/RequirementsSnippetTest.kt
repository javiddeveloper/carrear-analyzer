package com.careear.analyzer.work

import com.careear.analyzer.data.model.JobDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RequirementsSnippetTest {
    private fun detail(vararg sections: Pair<String, String>) =
        JobDetail("t", null, null, emptyList(), sections.map { JobDetail.Section(it.first, it.second) })

    @Test fun prefersRequirementsSection() {
        val d = detail("شرح شغل / وظایف" to "توسعهٔ API", "الزامات / مهارت‌ها" to "مهارت‌ها و الزامات\n- تسلط به C#\n- آشنایی با SQL")
        assertEquals("تسلط به C#، آشنایی با SQL", NewJobsWorker.requirementsSnippet(d))
    }

    @Test fun fallsBackToDescription() {
        val d = detail("مزایا" to "بیمه", "شرح شغل" to "طراحی سرویس‌ها")
        assertEquals("طراحی سرویس‌ها", NewJobsWorker.requirementsSnippet(d))
    }

    @Test fun cutsLongText() {
        val s = NewJobsWorker.requirementsSnippet(detail("نیازمندی‌ها" to "الف ".repeat(100)))!!
        assertTrue(s.endsWith("…") && s.length <= 161)
    }

    @Test fun noSections() = assertNull(NewJobsWorker.requirementsSnippet(detail()))
}
