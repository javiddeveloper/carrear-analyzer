package com.careear.analyzer.data.resume

import org.junit.Assert.assertEquals
import org.junit.Test

class ResumeTextTest {
    @Test fun presentationFormsBecomeLetters() =
        assertEquals("مهندس", ResumeText.normalize("ﻣﻬﻨﺪﺱ"))

    @Test fun arabicYehAndKafBecomePersian() =
        assertEquals("کار یابی", ResumeText.normalize("\u0643ار \u064Aاب\u064A"))

    @Test fun keepsZwnjDropsBidiMarks() =
        assertEquals("می‌خواهم", ResumeText.normalize("‏می‌خواهم‎"))

    @Test fun tidiesSpacesAndBlankLines() =
        assertEquals("الف ب\n\nج", ResumeText.normalize("  الف   ب  \r\n\n\n\n ج "))

    @Test fun lamAlefLigatureSplitsIntoLetters() {
        assertEquals("\u0644\u0627", ResumeText.ligatureLetters("\uFEFC"))
        assertEquals("\u0644\u0623", ResumeText.ligatureLetters("\uFEF7"))
        assertEquals("\u0644\u0627", ResumeText.ligatureLetters("\u0644\u0627"))
        assertEquals(null, ResumeText.ligatureLetters("\u0644"))
        assertEquals(null, ResumeText.ligatureLetters("fi"))
    }

    @Test fun twoEyedHehBecomesHeh() = assertEquals("مهندسی", ResumeText.normalize("م\u06BEندسی"))
}
