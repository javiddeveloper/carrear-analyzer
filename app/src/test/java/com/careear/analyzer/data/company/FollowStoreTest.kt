package com.careear.analyzer.data.company

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FollowStoreTest {
    private val hit = CompanyHit("jobvision", "1", "وصال گشت رهام", null, null, 2, null, "https://jobvision.ir/companies/1")
    private fun store() = FollowStore(File.createTempFile("follow", ".json").apply { delete() })

    @Test fun followingWithWhatIsShownNotifiesOnlyLaterAds() {
        val s = store()
        s.follow(hit, listOf("a", "b"), listOf("r1"))
        val (jobs, reviews) = s.remember(hit, listOf("a", "b", "c"), listOf("r1", "r2"))
        assertEquals(listOf("c"), jobs)
        assertEquals(listOf("r2"), reviews)
        // Seen once, never again.
        assertTrue(s.remember(hit, listOf("a", "b", "c"), listOf("r1", "r2")).first.isEmpty())
    }

    @Test fun firstLookWithoutKnownListsIsQuiet() {
        val s = store()
        s.follow(hit, null, null)
        val (jobs, reviews) = s.remember(hit, listOf("a", "b"), listOf("r1"))
        assertTrue(jobs.isEmpty() && reviews.isEmpty())
        assertEquals(listOf("c"), s.remember(hit, listOf("a", "b", "c"), listOf("r1")).first)
    }

    @Test fun unreadablePartKeepsItsHistory() {
        val s = store()
        s.follow(hit, listOf("a"), listOf("r1"))
        s.remember(hit, null, listOf("r1"))
        assertEquals(listOf("b"), s.remember(hit, listOf("a", "b"), listOf("r1")).first)
    }

    @Test fun returningAdIsNotNews() {
        val s = store()
        s.follow(hit, listOf("a", "b"), emptyList())
        s.remember(hit, listOf("b"), emptyList())
        assertTrue(s.remember(hit, listOf("a", "b"), emptyList()).first.isEmpty())
    }
}
