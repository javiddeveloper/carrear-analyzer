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
import com.careear.analyzer.data.freelance.BidRecord
import com.careear.analyzer.data.freelance.BidStatus
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.util.PersianText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json

/**
 * Freelance bids: a project you bid on was closed or awarded, more freelancers bid on it, or a
 * draft you never sent is about to miss its deadline.
 */
object BidAlerts {
    private const val CHANNEL_ID = "freelance_bids"
    private const val TAG = "BidAlerts"
    private const val TIMEOUT_MS = 60_000L
    private const val WEEK = 7 * 24 * 60 * 60 * 1000L

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "پیشنهادهای فریلنسری", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "تغییر وضعیت پروژه‌هایی که برایشان پیشنهاد داده‌اید و مهلت پیش‌نویس‌ها"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    suspend fun check(context: Context, c: AppContainer) {
        val store = c.freelance.bids
        // Only live ones: sent and waiting, or a draft written in the last week.
        val live = store.all.value.filter {
            it.status == BidStatus.Sent || (it.status == BidStatus.Draft && System.currentTimeMillis() - it.createdAt < WEEK)
        }
        for (r in live) {
            val p = try {
                withTimeoutOrNull(TIMEOUT_MS) { c.freelance.freshProject(r.job) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "${r.job.title}: ${e.message}"); null
            } ?: continue
            val notify = JobAlerts.canNotify(context)
            var next = r.copy(projectStatus = p.status ?: r.projectStatus, bidsAtLastCheck = p.bids ?: r.bidsAtLastCheck)
            if (r.status == BidStatus.Sent) {
                val was = r.projectStatus
                if (p.status != null && was != null && p.status != was) {
                    if (notify) post(context, r, "وضعیت «${r.job.title}» عوض شد", "از «$was» به «${p.status}». برای دیدن نتیجه بزنید.")
                    if (!p.open) next = next.copy(status = BidStatus.Closed)
                } else if (p.bids != null && r.bidsAtLastCheck != null && p.bids >= r.bidsAtLastCheck + 5 && notify) {
                    post(context, r, "رقابت روی «${r.job.title}» بیشتر شد", "${PersianText.toPersianDigits(p.bids.toString())} پیشنهاد ثبت شده؛ پیشنهادتان هنوز ارسال‌شده است.")
                }
            } else if (!r.deadlineWarned && p.open && (p.hoursLeft ?: Int.MAX_VALUE) < 24) {
                if (notify) post(context, r, "مهلت پیشنهاد «${r.job.title}» رو به پایان است", "کمتر از یک روز مانده و پیش‌نویس شما هنوز ارسال نشده.")
                next = next.copy(deadlineWarned = true)
            }
            if (next != r) store.update(r.key) { next }
        }
    }

    private fun post(context: Context, r: BidRecord, title: String, text: String) {
        val open = Intent(context, MainActivity::class.java)
            .putExtra(JobAlerts.EXTRA_JOB, Json.encodeToString(JobPosting.serializer(), r.job))
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val key = "bid:${r.key}"
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_job)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(PendingIntent.getActivity(context, key.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(key.hashCode(), n) }
    }
}
