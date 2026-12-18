package com.careear.analyzer.data.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ShamsiTest {
    @Test
    fun gregorianDatesBecomeShamsi() {
        assertEquals("دی ۱۴۰۲ - Present", PersianText.shamsi("Jan 2024 - Present"))
        assertEquals("۲۷ آذر ۱۴۰۵", PersianText.shamsi("Dec 18, 2026"))
        assertEquals("آذر ۱۴۰۴", PersianText.shamsi("2025-12"))
        assertEquals("۱۳۹۷ – ۱۳۹۹", PersianText.shamsi("2018 – 2020"))
        assertEquals("Founded ۱۳۹۴", PersianText.shamsi("Founded 2015"))
        // Not dates.
        assertEquals("۱۲,۰۰۰ followers", PersianText.shamsi("12,000 followers"))
    }

    @Test
    fun relativeTimes() {
        assertEquals("۲ هفته پیش", PersianText.relative("2 weeks ago"))
        assertEquals("۴ ساعت پیش", PersianText.relative("4h"))
        assertEquals("۱ ماه پیش", PersianText.relative("1mo"))
        assertEquals("Edited", PersianText.relative("Edited"))
    }
}
