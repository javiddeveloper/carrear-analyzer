package com.careear.analyzer.data.freelance

import android.content.Context
import com.careear.analyzer.data.model.JobPosting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/** A freelance project as its page shows it. */
@Serializable
data class ProjectInfo(
    /** «باز», «بسته», «در حال انجام», … as the site writes it. */
    val status: String? = null,
    val budget: String? = null,
    /** e.g. «۱۴ روز و ۱۴ ساعت»: time left to send a bid. */
    val timeLeft: String? = null,
    /** The employer's suggested delivery time (Karlancer). */
    val duration: String? = null,
    val category: String? = null,
    val skills: List<String> = emptyList(),
    val employer: String? = null,
    val employerUrl: String? = null,
    val employerPhoto: String? = null,
    /** e.g. «کارفرمای جدید». */
    val employerNote: String? = null,
    val bids: Int? = null,
    val competitors: List<Competitor> = emptyList(),
) {
    val open get() = status == null || status.contains("باز")
    /** Hours left to bid, when the page says. */
    val hoursLeft: Int?
        get() {
            val t = timeLeft?.let(com.careear.analyzer.data.util.PersianText::toLatinDigits) ?: return null
            val d = Regex("(\\d+)\\s*روز").find(t)?.groupValues?.get(1)?.toInt() ?: 0
            val h = Regex("(\\d+)\\s*ساعت").find(t)?.groupValues?.get(1)?.toInt() ?: 0
            return (d * 24 + h).takeIf { d > 0 || h > 0 }
        }
}

/** Another freelancer's bid on the same project. */
@Serializable
data class Competitor(
    val name: String,
    val rating: Float? = null,
    val ratingCount: Int? = null,
    val days: Int? = null,
    val ago: String? = null,
    val photo: String? = null,
    val profileUrl: String? = null,
)

/** What freelancers say about an employer. */
@Serializable
data class EmployerProfile(
    val name: String,
    val score: Float? = null,
    val reviewCount: Int = 0,
    /** («وضوح بیان», 5.0), («سرعت در پرداخت», 4.5), … */
    val criteria: List<Pair<String, Float>> = emptyList(),
    val projects: String? = null,
    val finished: Int? = null,
    val inProgress: Int? = null,
    val memberSince: String? = null,
    val lastActive: String? = null,
    val reviews: List<EmployerReview> = emptyList(),
)

@Serializable
data class EmployerReview(val by: String, val date: String? = null, val project: String? = null, val text: String)

/** A bid written for one project (by the AI, then edited by the user). */
@Serializable
data class BidDraft(
    /** Suggested price in tomans. */
    val amount: Long = 0,
    val days: Int = 0,
    val text: String = "",
    /** How well the project fits the user's résumé, 0..100. */
    val fit: Int = 0,
    val strengths: List<String> = emptyList(),
    val risks: List<String> = emptyList(),
    /** Questions worth asking the employer. */
    val questions: List<String> = emptyList(),
    /** Why this price, against the budget and the other bids. */
    val priceNote: String = "",
)

enum class BidStatus(val label: String) { Draft("پیش‌نویس"), Sent("ارسال‌شده"), Won("پذیرفته شد"), Lost("رد شد"), Closed("پروژه بسته شد") }

/** A project the user wrote (and maybe sent) a bid for, with what's known of it since. */
@Serializable
data class BidRecord(
    val job: JobPosting,
    val draft: BidDraft,
    val status: BidStatus = BidStatus.Draft,
    val createdAt: Long = System.currentTimeMillis(),
    val sentAt: Long? = null,
    /** The project's status at the last background check. */
    val projectStatus: String? = null,
    val bidsAtLastCheck: Int? = null,
    val deadlineWarned: Boolean = false,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
) {
    val key get() = "${job.siteId}:${job.id}"
}

/** Bids, kept in a file, newest first. */
class BidStore(context: Context) {
    private val file = File(context.filesDir, "bids.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val ser = ListSerializer(BidRecord.serializer())
    private val _all = MutableStateFlow(runCatching { json.decodeFromString(ser, file.readText()) }.getOrDefault(emptyList()))
    val all: StateFlow<List<BidRecord>> = _all.asStateFlow()

    fun get(key: String) = _all.value.firstOrNull { it.key == key }

    suspend fun put(r: BidRecord) = save(listOf(r) + _all.value.filterNot { it.key == r.key })
    suspend fun update(key: String, f: (BidRecord) -> BidRecord) = save(_all.value.map { if (it.key == key) f(it) else it })
    suspend fun remove(key: String) = save(_all.value.filterNot { it.key == key })

    private suspend fun save(list: List<BidRecord>) = withContext(Dispatchers.IO) {
        _all.value = list.sortedByDescending { it.sentAt ?: it.createdAt }
        file.writeText(json.encodeToString(ser, _all.value))
    }
}
