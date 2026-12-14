package com.careear.analyzer.data.adapter

import com.careear.analyzer.data.adapter.sources.TelegramAdapter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramMatchTest {
    private val footer = "👁‍🗨 متقاضیان واجد شرایط علاوه بر ارسال رزومه از طریق لینک «مشاهده شرایط و ارسال رزومه»، می‌توانند رزومه خود را به واتس‌اپ زیر ارسال و یا با شماره موبایل زیر تماس حاصل نمایند."

    @Test fun channelFooterDoesNotMatch() {
        val salon = "✳️ استخدام سالن زیبایی\nآرایشگر خانم با سابقه\n$footer\n09121234567"
        assertFalse(TelegramAdapter.matches(salon, "موبایل"))
    }

    @Test fun contactPhrasesDoNotMatch() {
        assertFalse(TelegramAdapter.matches("استخدام حسابدار\nشماره موبایل: 09121234567", "موبایل"))
        assertFalse(TelegramAdapter.matches("استخدام منشی\nموبایل: ۰۹۱۲۱۲۳۴۵۶۷", "موبایل"))
    }

    @Test fun theJobItselfMatches() {
        assertTrue(TelegramAdapter.matches("✳️ استخدام فروشنده موبایل\nتماس: 09121234567\n$footer", "موبایل"))
        assertTrue(TelegramAdapter.matches("استخدام برنامه نویس اپلیکیشن موبایل", "برنامه نویس موبایل"))
        // Arabic letters and half-spaces read the same.
        assertTrue(TelegramAdapter.matches("تعميرکار موبايل", "تعمیرکار موبایل"))
    }

    @Test fun everyWordIsNeeded() {
        assertFalse(TelegramAdapter.matches("استخدام فروشنده موبایل", "برنامه نویس موبایل"))
        assertTrue(TelegramAdapter.matches("هر متنی", "  "))
    }
}
