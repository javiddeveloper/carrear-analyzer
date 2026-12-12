package com.careear.analyzer.data.records

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordsParseTest {
    private val companies = RecordsRepository.parseCompanies(
        """[{"sy":"آپ","n":"آسان پرداخت پرشین","i":"1"},{"sy":"همراه","n":"ارتباطات سیار ایران","i":"2"},{"sy":"فولاد","n":"فولاد مبارکه اصفهان","i":"3"}]""",
    )

    @Test fun parsesCompanies() = assertEquals(3, companies.size)

    @Test fun matchesJobSiteNames() {
        assertEquals("آپ", RecordsRepository.matchCompany("آسان پرداخت پرشین | AP", companies)?.symbol)
        assertEquals("همراه", RecordsRepository.matchCompany("شرکت ارتباطات سیار ایران (همراه اول)", companies)?.symbol)
        assertNull(RecordsRepository.matchCompany("دیجی‌کالا", companies))
    }

    @Test fun parsesLetters() {
        val (letters, total) = RecordsRepository.parseLetters(
            """{"Total":120,"Page":12,"Letters":[{"Title":"صورت‌های مالی سال مالی منتهی به ۱۴۰۴/۱۲/۲۹","CompanyName":"آسان پرداخت پرشین","Symbol":"آپ","SentDateTime":"1405/03/01 10:00:00","PublishDateTime":"1405/03/01 10:05:00","Url":"/Reports/Decision.aspx?LetterSerial=abc","PdfUrl":"DownloadFile.aspx?id=1"}]}""",
        )
        assertEquals(120, total)
        assertEquals("https://codal.ir/Reports/Decision.aspx?LetterSerial=abc", letters.single().url)
        assertEquals("https://codal.ir/DownloadFile.aspx?id=1", letters.single().pdfUrl)
        assertEquals("۱۴۰۵/۰۳/۰۱ ۱۰:۰۵:۰۰", letters.single().publishedAt)
    }
}
