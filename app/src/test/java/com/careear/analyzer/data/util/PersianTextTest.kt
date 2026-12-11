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

class PostedAgeTest {
    @Test fun relativePersianAndEnglish() {
        assertEquals(0, PersianText.postedAgeDays("امروز"))
        assertEquals(0, PersianText.postedAgeDays("۳ ساعت پیش"))
        assertEquals(1, PersianText.postedAgeDays("دیروز"))
        assertEquals(4, PersianText.postedAgeDays("۴ روز قبل"))
        assertEquals(3, PersianText.postedAgeDays("3 روز پیش"))
        assertEquals(14, PersianText.postedAgeDays("۲ هفته قبل"))
        assertEquals(30, PersianText.postedAgeDays("بیش از ۱ ماه قبل"))
        assertEquals(30, PersianText.postedAgeDays("More Than a Month"))
        assertEquals(1, PersianText.postedAgeDays("Yesterday"))
    }

    @Test fun jalaliDate() {
        val now = PersianText.jalaliToEpochMillis(1405, 9, 20)
        assertEquals(5, PersianText.postedAgeDays("۱۵ آذر ۱۴۰۵", now))
    }

    @Test fun unknownOrMissing() {
        assertNull(PersianText.postedAgeDays(null))
        assertNull(PersianText.postedAgeDays(""))
        assertNull(PersianText.postedAgeDays("فوری"))
    }
}
