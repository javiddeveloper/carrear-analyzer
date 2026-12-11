package com.careear.analyzer.data.applications

import org.junit.Assert.assertEquals
import org.junit.Test

class StageTest {
    @Test fun jobinjaMachineStatuses() {
        assertEquals(Stage.Sent, JobinjaApplications.stageOf("pending"))
        assertEquals(Stage.Seen, JobinjaApplications.stageOf("read"))
        assertEquals(Stage.Interview, JobinjaApplications.stageOf("interview_accepted"))
        assertEquals(Stage.Hired, JobinjaApplications.stageOf("hired"))
        assertEquals(Stage.Rejected, JobinjaApplications.stageOf("dismissed_not_relative_location"))
        assertEquals(Stage.Closed, JobinjaApplications.stageOf("applicant_canceled"))
    }

    @Test fun jobvisionStatusTitles() {
        assertEquals(Stage.Sent, JobvisionApplications.stageOf("در انتظار بررسی", seen = false))
        assertEquals(Stage.Seen, JobvisionApplications.stageOf("در انتظار بررسی", seen = true))
        assertEquals(Stage.Seen, JobvisionApplications.stageOf("ارزیابی اولیه", seen = true))
        assertEquals(Stage.Interview, JobvisionApplications.stageOf("ارزیابی نهایی", seen = true))
        assertEquals(Stage.Rejected, JobvisionApplications.stageOf("رد شده", seen = true))
        assertEquals(Stage.Closed, JobvisionApplications.stageOf("انصراف داده شده", seen = false))
    }
}

class ToJobTest {
    private fun app(site: String, url: String?) = TrackedApplication(site, "9", "t", "c", url = url, stage = Stage.Sent, status = "")

    @Test fun jobinjaCode() = assertEquals("tymU", app("jobinja", "https://jobinja.ir/companies/abantether-com/jobs/tymU").toJob()!!.id)
    @Test fun jobvisionNumber() = assertEquals("1650824", app("jobvision", "https://jobvision.ir/jobs/1650824").toJob()!!.id)
    @Test fun noLink() = assertEquals(null, app("jobinja", null).toJob())
}
