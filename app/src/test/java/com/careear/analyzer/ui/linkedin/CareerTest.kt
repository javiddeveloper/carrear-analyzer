package com.careear.analyzer.ui.linkedin

import com.careear.analyzer.data.linkedin.LinkedInExperience
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class CareerTest {
    private val now = YearMonth.of(2026, 12)

    @Test
    fun readsLinkedInDateLines() {
        assertEquals(YearMonth.of(2022, 6) to now, Career.range("Jun 2022 - Present · 4 yrs 7 mos", now))
        assertEquals(YearMonth.of(2018, 1) to YearMonth.of(2020, 12), Career.range("2018 – 2020", now))
        assertEquals(null, Career.range("Present", now))
    }

    @Test
    fun overlappingRolesCountOnce() {
        val a = YearMonth.of(2020, 1) to YearMonth.of(2020, 12)
        val b = YearMonth.of(2020, 6) to YearMonth.of(2021, 6)
        val c = YearMonth.of(2023, 1) to YearMonth.of(2023, 3)
        assertEquals(18 + 3, Career.span(listOf(a, b, c)))
        assertEquals("۱ سال و ۶ ماه", Career.label(18))
    }

    @Test
    fun rolesAtOneCompanyGroupTogether() {
        fun e(t: String, org: String?) = LinkedInExperience(t, org, null, null, null)
        val g = Career.groups(listOf(e("Lead", "Acme"), e("Engineer", "ACME"), e("Intern", "Other"), e("Dev", null)))
        assertEquals(listOf(2, 1, 1), g.map { it.roles.size })
    }
}
