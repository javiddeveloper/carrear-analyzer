package com.careear.analyzer.data.adapter

import com.careear.analyzer.data.linkedin.LinkedInSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Openings of real LinkedIn search results (2026-12), shortened. */
class LinkedInPostsTest {
    @Test fun hiringPostsPass() {
        assertTrue(LinkedInSession.isHiring("🚀 استخدام Senior .NET Back-End Developer | مشهد\nدر شرکت کیاکوشیار رایانه به دنبال یک برنامه‌نویس ارشد بک‌اند دات‌نت هستیم"))
        assertTrue(LinkedInSession.isHiring("#موقعیت_شغلی #استخدام\nبه تیم فراز بپیوندید! 🚀"))
        assertTrue(LinkedInSession.isHiring("دعوت به همکاری | برنامه‌نویس فول‌استک\nاصفهان | همکاری حضوری و تمام‌وقت"))
        assertTrue(LinkedInSession.isHiring("📢 فرصت‌های همکاری در کاریزما | We're Hiring"))
        assertTrue(LinkedInSession.isHiring("We're hiring an Android developer. Full-time, remote. Apply here."))
    }

    @Test fun talkAboutHiringDoesNot() {
        assertFalse(LinkedInSession.isHiring("💡 اضافه کردن یک Skill جدید به هوش مصنوعی معجزه نمی‌کنه؛ همون‌طور که استخدام یک متخصصِ کاربلد بدون «بریف درست»، خروجی خوب نمی‌ده"))
        assertFalse(LinkedInSession.isHiring("🚀 I'm Open to Work | Flutter Developer. Looking for a full-time role, my resume is attached."))
    }

    @Test fun queryWordsMustAppear() {
        assertTrue(LinkedInSession.hasWords("استخدام برنامه‌نویس ارشد PHP", "برنامه‌نویس"))
        assertTrue(LinkedInSession.hasWords("Senior Android Developer", "android developer"))
        assertFalse(LinkedInSession.hasWords("Senior iOS Developer", "android"))
    }

    @Test fun ages() {
        assertEquals(0, LinkedInSession.ageDays("16m"))
        assertEquals(6, LinkedInSession.ageDays("6d"))
        assertEquals(14, LinkedInSession.ageDays("2w"))
        assertEquals(30, LinkedInSession.ageDays("1mo"))
    }

    @Test fun companyQueryFromWebsite() {
        assertEquals("digikala", LinkedInSession.guessQuery("دیجی‌کالا", "https://www.digikala.com/"))
        assertEquals("snapp", LinkedInSession.guessQuery("اسنپ", "snapp.ir"))
        assertEquals("cafebazaar", LinkedInSession.guessQuery("کافه بازار", "https://cafebazaar.ir"))
        assertEquals("Tapsi", LinkedInSession.guessQuery("Tapsi", null))
    }
}
