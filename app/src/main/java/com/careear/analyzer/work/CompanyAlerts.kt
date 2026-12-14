package com.careear.analyzer.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.careear.analyzer.AppContainer
import com.careear.analyzer.MainActivity
import com.careear.analyzer.R
import com.careear.analyzer.data.company.CompanyHit
import com.careear.analyzer.data.company.FollowedCompany
import com.careear.analyzer.data.company.key
import com.careear.analyzer.data.model.CompanyReview
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json

/** Followed companies: new ads and new employee reviews, each switchable per company. */
object CompanyAlerts {
    /** Intent extra holding a company (JSON) whose page opens on its reviews. */
    const val EXTRA_COMPANY = "open_company"
    private const val CHANNEL_ID = "followed_companies"
    private const val TAG = "CompanyAlerts"
    private const val MAX_PER_COMPANY = 4
    private const val TIMEOUT_MS = 60_000L

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "شرکت‌های دنبال‌شده", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "آگهی تازه یا تجربهٔ کاری تازه از شرکت‌هایی که دنبال می‌کنید"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Looks at every followed company once and notifies what's new, as the user chose per company. */
    suspend fun check(context: Context, c: AppContainer) {
        for (f in c.follows.follows.value.filter { it.wantsAnything }) {
            val jobs = read("${f.hit.name} ads") { c.companies.jobs(f.hit) }
            val reviews = read("${f.hit.name} reviews") { reviewsOf(c, f) }
            val (newJobIds, newReviewIds) = c.follows.remember(f.hit, jobs?.map { it.id }, reviews?.map(::reviewKey))
            Log.d(TAG, "${f.hit.name}: ${jobs?.size} ads (${newJobIds.size} new), ${reviews?.size} reviews (${newReviewIds.size} new)")
            if (!JobAlerts.canNotify(context)) continue
            if (f.notifyJobs) jobs.orEmpty().filter { it.id in newJobIds }.take(MAX_PER_COMPANY).forEach { notifyJob(context, f.hit, it) }
            if (f.notifyReviews) reviews.orEmpty().filter { reviewKey(it) in newReviewIds }.take(MAX_PER_COMPANY).forEach { notifyReview(context, f.hit, it) }
            // The company's own careers page: some jobs are posted only there.
            if (f.notifyJobs) read("${f.hit.name} careers") { careersPage(c, f) }?.let { (url, changed) ->
                if (changed) notifyCareers(context, f.hit, url)
            }
        }
    }

    /** The careers page's address, and whether its text changed since the last check. */
    private suspend fun careersPage(c: AppContainer, f: FollowedCompany): Pair<String, Boolean>? {
        val url = c.insights.forHit(f.hit)?.careersUrl ?: return null
        val text = com.careear.analyzer.data.adapter.sources.TelegramAdapter.html2text(
            c.http.get(url).replace(Regex("(?s)<(script|style|noscript)[^>]*>.*?</\\1>"), ""),
        ).replace(Regex("\\s+"), " ")
        val hash = java.security.MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
        return url to c.follows.careersChanged(f.hit, hash)
    }

    private fun notifyCareers(context: Context, company: CompanyHit, url: String) {
        val open = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
        post(
            context, "careers:${company.key}",
            title = "صفحهٔ «همکاری با ما»ی ${company.name} تغییر کرد",
            text = "شاید فرصت شغلی تازه‌ای گذاشته که در سایت‌های کاریابی نیست. برای دیدن بزنید.",
            intent = open,
        )
    }

    private fun reviewKey(r: CompanyReview) = "${r.sourceId}:${r.id}"

    /** Fresh reviews from every review site; null when none could be read. */
    private suspend fun reviewsOf(c: AppContainer, f: FollowedCompany): List<CompanyReview>? {
        val name = listOfNotNull(f.hit.name, f.hit.nameEn).joinToString(" | ")
        val got = c.reviewRepository.sources.map { s -> runCatching { c.reviewRepository.fresh(s.id, name) } }
        if (got.all { it.isFailure }) return null
        return got.mapNotNull { it.getOrNull() }.flatMap { it.reviews }
    }

    private suspend fun <T> read(what: String, block: suspend () -> T): T? = try {
        withTimeoutOrNull(TIMEOUT_MS) { block() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "$what: ${e.message}")
        null
    }

    private fun notifyJob(context: Context, company: CompanyHit, job: JobPosting) {
        val open = Intent(context, MainActivity::class.java)
            .putExtra(JobAlerts.EXTRA_JOB, Json.encodeToString(JobPosting.serializer(), job))
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        post(
            context, "job:${job.siteId}:${job.id}",
            title = "آگهی تازه از ${company.name}",
            text = listOfNotNull(job.title, job.details.firstOrNull()).joinToString("، "),
            intent = open,
            job = job,
        )
    }

    private fun notifyReview(context: Context, company: CompanyHit, r: CompanyReview) {
        val open = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_COMPANY, Json.encodeToString(CompanyHit.serializer(), company))
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val stars = r.rating?.let { "★ ${PersianText.toPersianDigits(it.toInt().toString())} · " }.orEmpty()
        val kind = if (r.kind?.contains("مصاحبه") == true) "تجربهٔ مصاحبهٔ تازه" else "تجربهٔ کاری تازه"
        post(
            context, "review:${company.key}:${r.sourceId}:${r.id}",
            title = "$kind از ${company.name}",
            text = stars + listOfNotNull(r.title, r.position).joinToString("، ").ifBlank { "در سایت‌های تجربه" },
            intent = open,
        )
    }

    private fun post(context: Context, key: String, title: String, text: String, intent: Intent, job: JobPosting? = null) {
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_job)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(PendingIntent.getActivity(context, key.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .setGroup(CHANNEL_ID)
            .apply { if (job != null) JobActionReceiver.actions(context, job, key.hashCode(), null).forEach(::addAction) }
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(key.hashCode(), n) }
    }
}
