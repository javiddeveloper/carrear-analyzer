package com.careear.analyzer.data.adapter

import com.careear.analyzer.data.adapter.sources.DivarAdapter
import com.careear.analyzer.data.adapter.sources.QueraAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DivarPagingTest {
    @Test fun divarScriptKnowsItsPage() {
        val d = DivarAdapter()
        assertTrue(d.extractionScript(1).contains("var PAGE = 1, SIZE = ${DivarAdapter.PAGE_SIZE};"))
        assertTrue(d.extractionScript(3).contains("var PAGE = 3,"))
        assertNotEquals(d.extractionScript(1), d.extractionScript(2))
        assertEquals(d.extractionScript(1), d.extractionScript)
        // It scrolls the page for more instead of stopping at the first screen.
        assertTrue(d.extractionScript(1).contains("window.scrollTo"))
    }

    @Test fun otherSourcesUseOneScriptForEveryPage() {
        val q = QueraAdapter()
        assertEquals(q.extractionScript, q.extractionScript(4))
    }
}
