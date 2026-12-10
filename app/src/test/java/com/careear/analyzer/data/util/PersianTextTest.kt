package com.careear.analyzer.data.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersianTextTest {
    @Test fun jalaliToGregorian_knownDates() {
        assertEquals(Triple(2026, 3, 21), PersianText.jalaliToGregorian(1405, 1, 1))
        assertEquals(Triple(2026, 10, 12), PersianText.jalaliToGregorian(1405, 7, 20))
        assertEquals(Triple(2025, 3, 20), PersianText.jalaliToGregorian(1403, 12, 30))
    }

    @Test fun gregorianToJalali_roundTrip() {
        assertEquals(Triple(1405, 7, 20), PersianText.gregorianToJalali(2026, 10, 12))
        assertEquals(Triple(1403, 12, 30), PersianText.gregorianToJalali(2025, 3, 20))
        assertEquals("۸ آذر ۱۴۰۵", PersianText.formatJalali(PersianText.jalaliToEpochMillis(1405, 9, 8)))
    }

    @Test fun parseJalaliText_persianDigitsAndMonthName() {
        assertEquals(PersianText.jalaliToEpochMillis(1405, 9, 8), PersianText.parseJalaliText("۸ آذر ۱۴۰۵"))
        assertNull(PersianText.parseJalaliText("کاربر ناشناس"))
    }

    @Test fun companyNameCandidates_splitsBilingualNames() {
        val c = PersianText.companyNameCandidates("نرم افزاری امن پرداز | Amn Pardaz")
        assertEquals(listOf("نرم افزاری امن پرداز", "Amn Pardaz", "نرم افزاری امن پرداز | Amn Pardaz"), c)
    }

    @Test fun normalizeName_ignoresSpacingAndArabicLetters() {
        assertEquals(PersianText.normalizeName("اسنپ فود"), PersianText.normalizeName("شرکت اسنپ‌فود"))
        assertEquals(PersianText.normalizeName("كيميا"), PersianText.normalizeName("کیمیا"))
    }
}
