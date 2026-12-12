package com.careear.analyzer.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TabLayoutTest {
    private val sites = JobSites.all
    private fun ids(l: List<JobSite>) = l.map { it.id }

    @Test fun defaultKeepsSiteOrder() {
        assertEquals(ids(sites), ids(Layout().tabs(sites)))
    }

    @Test fun freelanceOffHidesPonishaAndKarlancerOnly() {
        val tabs = ids(Layout(sectionsOff = setOf(Section.Freelance)).tabs(sites))
        assertEquals(ids(sites) - "ponisha" - "karlancer", tabs)
    }

    @Test fun jobsOffLeavesOnlyFreelance() {
        assertEquals(listOf("ponisha", "karlancer"), ids(Layout(sectionsOff = setOf(Section.Jobs)).tabs(sites)))
    }

    @Test fun hiddenTabIsLeftOutButKeepsItsPlace() {
        val l = Layout(order = listOf("karlancer", "divar"), hidden = setOf("divar"))
        assertEquals(listOf("karlancer", "divar"), ids(l.sorted(sites)).take(2))
        assertEquals("karlancer", ids(l.tabs(sites)).first())
        assert("divar" !in ids(l.tabs(sites)))
    }

    @Test fun movingUpAndDown() {
        var l = Layout().move(sites, "karlancer", -1)
        assertEquals(listOf("karlancer", "ponisha"), ids(l.sorted(sites)).takeLast(2))
        l = l.move(sites, "jobinja", +1)
        assertEquals(listOf("jobvision", "jobinja"), ids(l.sorted(sites)).take(2))
        // The ends don't move further.
        assertEquals(l, l.move(sites, "jobvision", -1))
        assertEquals(l, l.move(sites, "ponisha", +1))
    }

    @Test fun moveWithinFewerSitesKeepsTheOthers() {
        val some = sites.filter { it.id in setOf("divar", "telegram", "ponisha") }
        val l = Layout(order = listOf("jobinja", "divar", "telegram", "ponisha")).move(some, "ponisha", -1)
        assertEquals(listOf("divar", "ponisha", "telegram"), ids(l.sorted(some)))
        assert("jobinja" in l.order)
    }

    @Test fun unknownIdsInOrderAreHarmless() {
        val l = Layout(order = listOf("gone-site", "quera"))
        assertEquals("quera", ids(l.tabs(sites)).first())
        assertEquals(sites.size, l.tabs(sites).size)
    }
}
