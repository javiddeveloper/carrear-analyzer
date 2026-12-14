package com.careear.analyzer.work

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.careear.analyzer.CareearApp
import com.careear.analyzer.R
import com.careear.analyzer.data.model.JobPosting
import com.careear.analyzer.data.shelf.key
import kotlinx.serialization.json.Json

/** What a new-ad notification's buttons do, without opening the app. */
enum class JobNotificationAction(val label: String, val done: String, val intentAction: String) {
    /** Never show this ad again; it goes to «آگهی‌های پنهان». */
    Hide("پنهان کن", "آگهی پنهان شد", "com.careear.analyzer.action.HIDE_JOB"),
    /** Keep it for later in «آگهی‌های نشان‌شده». */
    Save("نشان کن", "آگهی نشان شد", "com.careear.analyzer.action.SAVE_JOB");

    companion object {
        fun of(intentAction: String?) = entries.firstOrNull { it.intentAction == intentAction }
    }
}

/**
 * Handles the buttons on an ad's notification: hides or saves the ad, counts it as seen, and takes
 * the notification away (and the group's summary once nothing is left under it).
 */
class JobActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = JobNotificationAction.of(intent.action) ?: return
        val job = intent.getStringExtra(EXTRA_JOB)
            ?.let { runCatching { Json.decodeFromString(JobPosting.serializer(), it) }.getOrNull() } ?: return
        val c = (context.applicationContext as CareearApp).container
        when (action) {
            JobNotificationAction.Hide -> c.shelf.hide(job)
            JobNotificationAction.Save -> c.shelf.save(job)
        }
        c.watchStore.markOpened(job.key)

        val nm = context.getSystemService(NotificationManager::class.java)
        nm.cancel(intent.getIntExtra(EXTRA_ID, 0))
        val group = intent.getStringExtra(EXTRA_GROUP)
        if (group != null) {
            val left = nm.activeNotifications.filter { it.notification.group == group }
            // Only the summary is left: it would list an ad that is already dealt with.
            if (left.isNotEmpty() && left.all { it.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0 }) {
                left.forEach { nm.cancel(it.tag, it.id) }
            }
        }
        Toast.makeText(context, action.done, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val EXTRA_JOB = "job"
        private const val EXTRA_ID = "notification_id"
        private const val EXTRA_GROUP = "group"

        /** The «پنهان کن» and «نشان کن» buttons for [job]'s notification [id]. */
        fun actions(context: Context, job: JobPosting, id: Int, group: String?): List<NotificationCompat.Action> {
            val payload = Json.encodeToString(JobPosting.serializer(), job)
            return JobNotificationAction.entries.map { a ->
                val intent = Intent(context, JobActionReceiver::class.java)
                    .setAction(a.intentAction)
                    .putExtra(EXTRA_JOB, payload)
                    .putExtra(EXTRA_ID, id)
                    .apply { if (group != null) putExtra(EXTRA_GROUP, group) }
                // Request code per ad and button, so one ad's buttons never carry another's extras.
                val pi = PendingIntent.getBroadcast(
                    context, 31 * id + a.ordinal, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                NotificationCompat.Action.Builder(
                    if (a == JobNotificationAction.Hide) R.drawable.ic_action_hide else R.drawable.ic_action_save, a.label, pi,
                ).build()
            }
        }
    }
}
