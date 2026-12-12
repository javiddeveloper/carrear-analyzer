package com.careear.analyzer.data.profiles

import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.SiteKind
import kotlinx.serialization.Serializable

/** What a résumé, a knowledge entry or an ad is for: a regular job or a freelance project. */
@Serializable
enum class ProfileCategory(val label: String, val english: String) {
    Employment("استخدام", "employment (a regular job at a company)"),
    Freelance("فریلنسر", "freelance (project work for a client)");

    companion object {
        /** Freelance marketplaces' ads are projects; every other source's ads are jobs. */
        fun forSite(siteId: String?): ProfileCategory =
            if (JobSites.all.firstOrNull { it.id == siteId }?.kind == SiteKind.Freelance) Freelance else Employment
    }
}
