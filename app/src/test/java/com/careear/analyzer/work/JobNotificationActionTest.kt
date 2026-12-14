package com.careear.analyzer.work

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JobNotificationActionTest {
    @Test fun everyButtonIsFoundByItsIntentAction() {
        JobNotificationAction.entries.forEach { assertEquals(it, JobNotificationAction.of(it.intentAction)) }
    }

    @Test fun unknownOrMissingActionsAreIgnored() {
        assertNull(JobNotificationAction.of(null))
        assertNull(JobNotificationAction.of("android.intent.action.BOOT_COMPLETED"))
    }

    @Test fun buttonsAreDistinctAndShort() {
        val actions = JobNotificationAction.entries
        assertEquals(actions.size, actions.map { it.intentAction }.toSet().size)
        // Notification buttons are cut after a few characters: keep the labels short.
        assertTrue(actions.all { it.label.length <= 10 })
    }
}
