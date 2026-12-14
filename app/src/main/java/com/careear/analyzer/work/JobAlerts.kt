package com.careear.analyzer.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.careear.analyzer.MainActivity
import com.careear.analyzer.R
import com.careear.analyzer.data.model.JobPosting
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

/** Scheduling of the background new-ad check and its notifications. */
object JobAlerts {
    const val EXTRA_QUERY = "open_query"
    const val EXTRA_JOB = "open_job"
    private const val WORK_NAME = "new-jobs-check"
    private const val CHANNEL_ID = "new_jobs"
    /**
     * Runs every [intervalMinutes] while any search is watched, with network; WorkManager keeps it
     * across app kills and reboots. Cancelled when nothing is watched. [intervalChanged] restarts
     * the schedule with the new interval; otherwise the running clock is kept.
     */
    fun sync(context: Context, hasWatches: Boolean, intervalMinutes: Long, intervalChanged: Boolean = false) {
        val wm = WorkManager.getInstance(context)
        if (!hasWatches) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<NewJobsWorker>(intervalMinutes, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // KEEP: don't restart the clock every time the app starts.
        val policy = if (intervalChanged) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP
        wm.enqueueUniquePeriodicWork(WORK_NAME, policy, request)
    }

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "آگهی‌های جدید", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "وقتی برای جستجوهای تحت نظر آگهی تازه‌ای منتشر شود"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** What one ad's notification shows; details and logo are best-effort. */
    data class NewJob(
        val job: JobPosting,
        val posted: String?,
        /** Start of the ad's requirements (or description) from its page. */
        val requirements: String?,
        val logo: Bitmap?,
    )

    /**
     * One notification per ad (logo, title, company, posting time and part of the requirements;
     * tapping it opens the ad), grouped under a summary per search that opens the search. Only the
     * summary makes a sound.
     */
    fun notifyNewJobs(context: Context, query: String, jobs: List<NewJob>, siteNames: Map<String, String>) {
        if (jobs.isEmpty() || !canNotify(context)) return
        val nm = NotificationManagerCompat.from(context)
        val group = "new_jobs:${query.lowercase()}"
        val shown = jobs.take(MAX_PER_SEARCH)

        for (item in shown) {
            val j = item.job
            val site = siteNames[j.siteId]
            val meta = listOfNotNull(j.company, item.posted).joinToString("، ")
            val big = listOfNotNull(
                meta.ifBlank { null },
                item.requirements?.let { "نیازمندی‌ها: $it" },
            ).joinToString("\n")
            val open = Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_JOB, Json.encodeToString(JobPosting.serializer(), j))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val key = "${j.siteId}:${j.id}"
            val n = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_job)
                .setLargeIcon(item.logo)
                .setContentTitle(j.title)
                .setContentText(meta.ifBlank { site })
                .setSubText(site)
                .setStyle(NotificationCompat.BigTextStyle().bigText(big.ifBlank { j.title }))
                .setContentIntent(
                    PendingIntent.getActivity(
                        context, key.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                )
                .setAutoCancel(true)
                .setGroup(group)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
                .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                .apply { JobActionReceiver.actions(context, j, key.hashCode(), group).forEach(::addAction) }
                .build()
            @Suppress("MissingPermission") // checked by canNotify
            nm.notify(key.hashCode(), n)
        }

        // Summary: what a collapsed group shows; tapping it opens the search.
        val open = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_QUERY, query)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val title = "${jobs.size} آگهی جدید برای «$query»"
        val style = NotificationCompat.InboxStyle().setBigContentTitle(title).also { st ->
            shown.forEach { st.addLine(listOfNotNull(it.job.title, it.job.company).joinToString("، ")) }
        }
        if (jobs.size > shown.size) style.setSummaryText("و ${jobs.size - shown.size} آگهی دیگر")
        val summary = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_job)
            .setContentTitle(title)
            .setContentText(shown.first().job.title)
            .setStyle(style)
            .setNumber(jobs.size)
            .setContentIntent(
                PendingIntent.getActivity(
                    context, query.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            )
            .setAutoCancel(true)
            .setGroup(group)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .build()
        @Suppress("MissingPermission")
        nm.notify(query.lowercase().hashCode(), summary)
    }

    /** More than this many separate ads per run would flood the shade; the summary counts all. */
    const val MAX_PER_SEARCH = 8
}
