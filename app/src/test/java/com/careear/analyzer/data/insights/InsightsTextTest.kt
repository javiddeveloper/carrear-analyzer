package com.careear.analyzer.data.insights

import com.careear.analyzer.data.adapter.sources.TelegramAdapter
import com.careear.analyzer.data.util.PersianText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsTextTest {
    @Test fun salaryRange() = assertEquals(20f to 30f, PersianText.salaryMillions("۲۰ تا ۳۰ میلیون تومان"))
    @Test fun salaryMax() = assertEquals(25f to 25f, PersianText.salaryMillions("حداکثر ۲۵ میلیون تومان"))
    @Test fun salaryInTomans() = assertEquals(30f to 30f, PersianText.salaryMillions("از ۳۰,۰۰۰,۰۰۰ تومان"))
    @Test fun salaryDash() = assertEquals(12f to 18f, PersianText.salaryMillions("حقوق ۱۲ - ۱۸ میلیون"))
    @Test fun salaryNegotiable() = assertNull(PersianText.salaryMillions("حقوق توافقی"))
    @Test fun noSalary() = assertNull(PersianText.salaryMillions("تهران، تمام‌وقت"))

    @Test fun titleKeyIgnoresNoise() = assertEquals(
        AdHistoryStore.titleKey("برنامه‌نویس اندروید"),
        AdHistoryStore.titleKey("استخدام برنامه‌نویس اندروید (تهران) - فوری"),
    )

    @Test fun telegramHtml() = assertEquals("خط اول\nخط دوم & سوم", TelegramAdapter.html2text("خط اول<br/>خط <b>دوم</b> &amp; سوم"))
}
