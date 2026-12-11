package com.careear.analyzer.data

/** A job site the user can sign in to (in Chrome via a Custom Tab). */
data class JobSite(
    val id: String,
    val name: String,
    /** Host the in-app reader stays on. */
    val host: String,
    /** Page opened by the "ورود" button. Falls back to the home page where the login URL is unknown. */
    val loginUrl: String,
)

object JobSites {
    val JOBINJA = JobSite("jobinja", "جابینجا", "jobinja.ir", "https://jobinja.ir/login/user")
    val JOBVISION = JobSite("jobvision", "جاب‌ویژن", "jobvision.ir", "https://jobvision.ir/")
    val E_ESTEKHDAM = JobSite("e-estekhdam", "ای‌استخدام", "e-estekhdam.com", "https://www.e-estekhdam.com/")
    val KARBOOM = JobSite("karboom", "کاربوم", "karboom.io", "https://karboom.io/account")
    val IRANTALENT = JobSite("irantalent", "ایران‌تلنت", "irantalent.com", "https://www.irantalent.com/")

    val all = listOf(JOBINJA, JOBVISION, E_ESTEKHDAM, KARBOOM, IRANTALENT)
}
