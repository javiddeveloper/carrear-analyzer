package com.careear.analyzer.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import java.util.concurrent.TimeUnit

/** Scheduling of the background new-ad check and its notifications. */
object JobAlerts {
    const val EXTRA_QUERY = "open_query"
    private const val WORK_NAME = "new-jobs-check"
    private const val CHANNEL_ID = "new_jobs"
    const val INTERVAL_MINUTES = 20L

    /**
     * Runs every 20 minutes while any search is watched, with network; WorkManager keeps it
     * across app kills and reboots. Cancelled when nothing is watched.
     */
    fun sync(context: Context, hasWatches: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!hasWatches) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<NewJobsWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // KEEP: don't restart the 20-minute clock every time the app starts.
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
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

    /** One notification per search; tapping it opens that search in the app. */
    fun notifyNewJobs(context: Context, query: String, jobs: List<JobPosting>, siteNames: Map<String, String>) {
        if (jobs.isEmpty() || !canNotify(context)) return
        val open = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_QUERY, query)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(
            context, query.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val lines = jobs.take(6).map { j -> listOfNotNull(j.title, j.company, siteNames[j.siteId]).joinToString(" · ") }
        val title = "${jobs.size} آگهی جدید برای «$query»"
        val style = NotificationCompat.InboxStyle().setBigContentTitle(title).also { s -> lines.forEach(s::addLine) }
        if (jobs.size > lines.size) style.setSummaryText("و ${jobs.size - lines.size} آگهی دیگر")
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_job)
            .setContentTitle(title)
            .setContentText(lines.first())
            .setStyle(style)
            .setNumber(jobs.size)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .build()
        @Suppress("MissingPermission") // checked by canNotify
        NotificationManagerCompat.from(context).notify(query.lowercase().hashCode(), notification)
    }
}
