package com.careear.analyzer.data.applications

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ApplicationStoreTest {
    private fun app(id: String, stage: Stage, seenAt: String? = null) =
        TrackedApplication(siteId = "jobvision", id = id, title = "Android", company = "سرمایه", stage = stage, status = stage.label, seenAt = seenAt)

    private fun store() = ApplicationStore(File.createTempFile("applications", ".json").apply { delete() })

    @Test fun firstSyncNotifiesNothing() = runBlocking {
        assertTrue(store().merge("jobvision", listOf(app("1", Stage.Seen, "امروز"))).isEmpty())
    }

    @Test fun newApplicationAlreadySeenIsNews() = runBlocking {
        val s = store()
        s.merge("jobvision", listOf(app("1", Stage.Sent)))
        val changes = s.merge("jobvision", listOf(app("2", Stage.Seen, "امروز"), app("1", Stage.Sent)))
        assertEquals(listOf("2"), changes.map { it.application.id })
        assertEquals(Stage.Sent, changes.single().previous.stage)
        assertEquals(2, changes.single().application.history.size)
    }

    @Test fun newApplicationNotYetSeenIsQuiet() = runBlocking {
        val s = store()
        s.merge("jobvision", listOf(app("1", Stage.Sent)))
        assertTrue(s.merge("jobvision", listOf(app("2", Stage.Sent), app("1", Stage.Sent))).isEmpty())
    }
}
