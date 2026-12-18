package com.careear.analyzer.data

/** What a site is to the user: one to sign in to, or a public source read as a guest. */
enum class SiteKind(val label: String) {
    /** A job board with accounts: login, résumé tracking. */
    Board("سایت‌های کاریابی"),
    /** Public listings, no account: classifieds and channels. */
    Public("آگهی‌های عمومی"),
    /** Freelance projects rather than jobs. */
    Freelance("پروژه‌های فریلنس"),
}

/** A job site the user can sign in to (in Chrome via a Custom Tab), or a public source. */
data class JobSite(
    val id: String,
    val name: String,
    /** Host the in-app reader stays on. */
    val host: String,
    /** Page opened by the "ورود" button. Falls back to the home page where the login URL is unknown. */
    val loginUrl: String,
    val kind: SiteKind = SiteKind.Board,
    /** One line on what it brings, for the sources settings. */
    val about: String = "",
) {
    val needsAccount get() = kind == SiteKind.Board
}

object JobSites {
    val JOBINJA = JobSite("jobinja", "جابینجا", "jobinja.ir", "https://jobinja.ir/login/user")
    val JOBVISION = JobSite("jobvision", "جاب‌ویژن", "jobvision.ir", "https://jobvision.ir/")
    val E_ESTEKHDAM = JobSite("e-estekhdam", "ای‌استخدام", "e-estekhdam.com", "https://www.e-estekhdam.com/")
    val KARBOOM = JobSite("karboom", "کاربوم", "karboom.io", "https://karboom.io/account")
    val IRANTALENT = JobSite("irantalent", "ایران‌تلنت", "irantalent.com", "https://www.irantalent.com/")
    val QUERA = JobSite("quera", "کوئرا", "quera.org", "https://quera.org/magnet/jobs", SiteKind.Public, "آگهی‌های برنامه‌نویسی و فنی")
    val DIVAR = JobSite("divar", "دیوار", "divar.ir", "https://divar.ir/s/iran/jobs", SiteKind.Public, "استخدام در همهٔ شهرها، به‌خصوص کارهای غیرفنی")
    val TELEGRAM = JobSite("telegram", "تلگرام", "t.me", "https://t.me/", SiteKind.Public, "کانال‌های عمومی آگهی؛ کانال‌ها را خودتان انتخاب کنید")
    val LINKEDIN = JobSite("linkedin", "لینکدین", "linkedin.com", "https://www.linkedin.com/login", SiteKind.Public, "آگهی‌های دورکاری و خارج از ایران؛ کلیدواژهٔ انگلیسی بنویسید")
    val PONISHA = JobSite("ponisha", "پونیشا", "ponisha.ir", "https://ponisha.ir/", SiteKind.Freelance, "پروژه‌های باز فریلنس")
    val KARLANCER = JobSite("karlancer", "کارلنسر", "karlancer.com", "https://www.karlancer.com/", SiteKind.Freelance, "پروژه‌های باز فریلنس")

    val all = listOf(JOBINJA, JOBVISION, E_ESTEKHDAM, KARBOOM, IRANTALENT, QUERA, DIVAR, TELEGRAM, LINKEDIN, PONISHA, KARLANCER)
    /** Sites with accounts (login, tracking). */
    val boards = all.filter { it.needsAccount }
    /** Read without an account; on by default. */
    val publicSources = all.filterNot { it.needsAccount }
}
