package com.careear.analyzer.data.sent

import com.careear.analyzer.data.applications.Stage
import com.careear.analyzer.data.applications.TrackedApplication
import com.careear.analyzer.data.freelance.BidDraft
import com.careear.analyzer.data.freelance.BidRecord
import com.careear.analyzer.data.freelance.BidStatus
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.model.ResumeReview
import com.careear.analyzer.data.model.StoredResume
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SendHistoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun job(site: String = "jobinja", id: String = "abc", url: String = "https://jobinja.ir/companies/x/jobs/abc/android") =
        JobPosting(siteId = site, id = id, title = "اندروید", company = "کافه بازار", details = emptyList(), postedAgo = null, url = url)

    private val resume = StoredResume(fileName = "cv.pdf", pages = 2, text = "Kotlin developer", savedAt = 1, id = "r1", title = "اندروید")

    private fun app(url: String? = "https://jobinja.ir/companies/x/jobs/abc/android?ref=1") = TrackedApplication(
        siteId = "jobinja", id = "app9", title = "اندروید", company = "کافه بازار", url = url,
        stage = Stage.Seen, status = "دیده شد", appliedAt = "۱۹ آذر ۱۴۰۵", seenAt = "۲۰ آذر", trackedSince = 50,
    )

    @Test fun logKeepsResumeCopyWithoutReviewAndSurvivesRestart() = runBlocking {
        val f = File(tmp.root, "sent/sends.json")
        val log = SendLog(f)
        log.record(SendEntry(job(), SendKind.Application, at = 100, resume = resume.copy(review = ResumeReview(score = 80))))
        log.record(SendEntry(job(id = "zzz"), SendKind.Bid, at = 200, message = "سلام"))
        val again = SendLog(f)
        assertEquals(listOf(200L, 100L), again.all.value.map { it.at })
        assertEquals("Kotlin developer", again.of("jobinja:abc").single().resume?.text)
        assertNull(again.of("jobinja:abc").single().resume?.review)
        assertTrue(again.has("jobinja:abc", SendKind.Application))
        assertFalse(again.has("jobinja:abc", SendKind.Bid))
    }

    @Test fun logIsCapped() = runBlocking {
        val log = SendLog(File(tmp.root, "s.json"))
        repeat(SendLog.MAX + 5) { log.record(SendEntry(job(id = "$it"), SendKind.Bid, at = it.toLong())) }
        assertEquals(SendLog.MAX, log.all.value.size)
        // The oldest go first.
        assertFalse(log.all.value.any { it.at == 0L })
    }

    @Test fun applicationRecordedUnderTheSiteLinkMatchesTheAd() {
        // The site's link gave another id than the search card; the link still ties them together.
        val logged = SendEntry(job(id = "other", url = "https://jobinja.ir/companies/x/jobs/abc/android"), SendKind.Application, at = 100, resume = resume)
        val items = SendHistory.of(job(), listOf(logged), app(), null)
        assertEquals(1, items.size)
        val i = items.single()
        assertEquals("اندروید", i.resume?.displayTitle)
        assertEquals("دیده شد · کارفرما دید ۲۰ آذر", i.status)
        assertEquals("۱۹ آذر ۱۴۰۵", i.siteDate)
    }

    @Test fun sendsFromBeforeTheLogShowWithoutResume() {
        val bid = BidRecord(job(site = "ponisha", id = "p1"), BidDraft(amount = 5_000_000, days = 10, text = "متن"), status = BidStatus.Sent, sentAt = 300)
        val items = SendHistory.of(job(site = "ponisha", id = "p1"), emptyList(), null, bid)
        assertEquals(1, items.size)
        assertEquals(SendKind.Bid, items[0].kind)
        assertNull(items[0].resume)
        assertFalse(items[0].logged)
        assertEquals("متن", items[0].message)

        val apps = SendHistory.of(job(), emptyList(), app(), null)
        assertEquals(SendKind.Application, apps.single().kind)
        assertNull(apps.single().at)
    }

    @Test fun draftsAndOtherAdsAreLeftOut() {
        val draft = BidRecord(job(site = "ponisha", id = "p1"), BidDraft(text = "x"))
        assertTrue(SendHistory.of(job(site = "ponisha", id = "p1"), emptyList(), null, draft).isEmpty())
        val other = SendEntry(job(id = "nope", url = "https://jobinja.ir/jobs/nope"), SendKind.Application, at = 1)
        assertTrue(SendHistory.of(job(), listOf(other), null, null).isEmpty())
    }

    @Test fun loggedBidIsNotShownTwice() {
        val bid = BidRecord(job(site = "ponisha", id = "p1"), BidDraft(text = "متن"), status = BidStatus.Sent, sentAt = 300)
        val logged = SendEntry(job(site = "ponisha", id = "p1"), SendKind.Bid, at = 301, resume = resume, message = "متن")
        val items = SendHistory.of(job(site = "ponisha", id = "p1"), listOf(logged), null, bid)
        assertEquals(1, items.size)
        assertEquals("اندروید", items.single().resume?.displayTitle)
        assertTrue(items.single().logged)
        assertEquals("ارسال‌شده", items.single().status)
    }
}
