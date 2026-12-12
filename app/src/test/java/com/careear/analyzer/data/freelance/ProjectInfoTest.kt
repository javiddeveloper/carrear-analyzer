package com.careear.analyzer.data.freelance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectInfoTest {
    @Test fun hoursLeftReadsDaysAndHours() {
        assertEquals(14 * 24 + 22, ProjectInfo(timeLeft = "14 روز و 22 ساعت").hoursLeft)
        assertEquals(5, ProjectInfo(timeLeft = "۵ ساعت").hoursLeft)
        assertNull(ProjectInfo(timeLeft = null).hoursLeft)
    }

    @Test fun closedWhenStatusSaysSo() {
        assertFalse(ProjectInfo(status = "بسته").open)
        assertTrue(ProjectInfo(status = "باز").open)
        assertTrue(ProjectInfo().open)
    }
}
