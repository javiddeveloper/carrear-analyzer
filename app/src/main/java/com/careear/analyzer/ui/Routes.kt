package com.careear.analyzer.ui

import com.careear.analyzer.data.model.JobPosting
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
object SearchRoute

/** The tapped ad travels as JSON so the detail screen can show its header right away. */
@Serializable
data class JobDetailRoute(val jobJson: String) {
    constructor(job: JobPosting) : this(Json.encodeToString(JobPosting.serializer(), job))

    val job: JobPosting get() = Json.decodeFromString(JobPosting.serializer(), jobJson)
}
