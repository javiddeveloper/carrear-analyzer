package com.careear.analyzer.data.adapter

import com.careear.analyzer.data.adapter.sources.LinkedInAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Pages saved from LinkedIn's guest job API (2026-12-18), so the tests don't call LinkedIn. */
class LinkedInParseTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource("linkedin/$name")!!.readText()

    @Test fun searchCards() {
        val jobs = LinkedInAdapter.parseSearch(res("search.html"), today = LocalDate.of(2026, 12, 18))
        assertEquals(10, jobs.size)
        val first = jobs.first()
        assertEquals("4497548657", first.id)
        assertEquals("Android Software Engineer - Global Payment - Singapore", first.title)
        assertEquals("ByteDance", first.company)
        assertTrue(first.details.contains("Singapore, Singapore"))
        assertEquals("۱۴ روز پیش", first.postedAgo)
        assertEquals("https://www.linkedin.com/jobs/view/4497548657", first.url)
        assertTrue(first.logoUrl!!.startsWith("https://media.licdn.com/"))
        assertTrue(jobs.any { it.postedAgo == "امروز" })
    }

    @Test fun detailPage() {
        val job = LinkedInAdapter.parseSearch(res("search.html")).first()
        val d = LinkedInAdapter.parseDetail(res("detail.html"), job)
        assertEquals("ByteDance", d.company)
        assertTrue(d.sections.single().body.length > 200)
        assertTrue(d.sections.single().body.contains('\n'))
        assertTrue(d.facts.any { it.label == "نوع همکاری" })
        assertNotNull(d.about)
        assertEquals("https://www.linkedin.com/company/bytedance", d.about!!.companyPage)
    }

    @Test fun companyPageFromLink() {
        assertEquals("https://www.linkedin.com/company/acme-co", LinkedInAdapter.companyPage("https://ir.linkedin.com/company/acme-co?trk=x"))
    }
}
