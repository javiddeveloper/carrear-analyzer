package com.careear.analyzer.data.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleRelevanceTest {
    @Test fun unrelatedTitlesAreDropped() {
        assertFalse(TitleRelevance.matches("مدیر محصول", "android"))
        assertFalse(TitleRelevance.matches("Product Owner (POS/Embedded)", "android"))
        assertFalse(TitleRelevance.matches("کارشناس پشتیبانی IT و شبکه - آقا", "android"))
    }

    @Test fun eitherSpellingCounts() {
        assertTrue(TitleRelevance.matches("برنامه‌نویس اندروید (Kotlin)", "android"))
        assertTrue(TitleRelevance.matches("Senior Android Engineer", "اندروید"))
        assertTrue(TitleRelevance.matches("برنامه نویس Flutter", "فلاتر"))
    }

    @Test fun javaIsNotJavaScript() {
        assertTrue(TitleRelevance.matches("Java (Spring) Developer", "java"))
        assertFalse(TitleRelevance.matches("JavaScript Developer", "java"))
        assertFalse(TitleRelevance.matches("برنامه نویس جاوا اسکریپت", "جاوا"))
    }

    @Test fun everyWordIsNeededAndShortWordsAreWhole() {
        assertTrue(TitleRelevance.matches("برنامه‌نویس ارشد اندروید", "برنامه نویس اندروید"))
        assertFalse(TitleRelevance.matches("برنامه نویس PHP", "برنامه نویس اندروید"))
        assertFalse(TitleRelevance.matches("Build Engineer", "ui"))
        assertTrue(TitleRelevance.matches("طراح UI/UX", "ui"))
        assertTrue(TitleRelevance.matches("کارشناس حسابداری", "حسابدار"))
        assertTrue(TitleRelevance.matches("هر عنوانی", " "))
    }
}
