package com.careear.analyzer.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.careear.analyzer.MainActivity
import com.careear.analyzer.R
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.data.applications.ApplicationChange
import com.careear.analyzer.data.applications.Stage

/** Notifications for changes in the status of the user's applications. */
object ApplicationAlerts {
    /** Intent extra that opens the Applications tab. */
    const val EXTRA_OPEN = "open_applications"
    private const val CHANNEL_ID = "application_status"
    private const val GROUP = "application_status"
    private const val MAX_SHOWN = 8

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "وضعیت رزومه‌ها", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "وقتی شرکتی رزومهٔ شما را ببیند، برای مصاحبه دعوت کند یا درخواست را رد کند"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** What the change means to the user, e.g. «اسنپ رزومهٔ شما را دید». */
    fun headline(change: ApplicationChange): String {
        val a = change.application
        val company = a.company.ifBlank { "کارفرما" }
        return when {
            a.stage == Stage.Seen && change.previous.stage == Stage.Sent -> "$company رزومهٔ شما را دید"
            a.stage == Stage.Interview -> "$company: ${a.status.ifBlank { "دعوت به مصاحبه" }}"
            a.stage == Stage.Hired -> "تبریک! $company شما را استخدام کرد"
            a.stage == Stage.Rejected -> "$company درخواست شما را رد کرد"
            a.seenAt != null && change.previous.seenAt == null -> "$company رزومهٔ شما را دید"
            else -> "$company: ${a.status}"
        }
    }

    suspend fun notify(context: Context, changes: List<ApplicationChange>) {
        if (changes.isEmpty() || !JobAlerts.canNotify(context)) return
        val nm = NotificationManagerCompat.from(context)
        val open = PendingIntent.getActivity(
            context, GROUP.hashCode(),
            Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val names = JobSites.all.associate { it.id to it.name }
        changes.take(MAX_SHOWN).forEach { change ->
            val a = change.application
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_job)
                .setContentTitle(headline(change))
                .setContentText("${a.title} · ${names[a.siteId] ?: a.siteId}")
                .setContentIntent(open)
                .setAutoCancel(true)
                .setGroup(GROUP)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
            loadLogo(context, a.logoUrl)?.let(builder::setLargeIcon)
            runCatching { nm.notify(a.key.hashCode(), builder.build()) }
        }
        if (changes.size > 1) {
            val summary = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_job)
                .setContentTitle("${changes.size} تغییر در وضعیت رزومه‌ها")
                .setContentIntent(open)
                .setAutoCancel(true)
                .setGroup(GROUP)
                .setGroupSummary(true)
                .build()
            runCatching { nm.notify(GROUP.hashCode(), summary) }
        }
    }

    private suspend fun loadLogo(context: Context, url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        val px = 192
        val request = ImageRequest.Builder(context).data(url).size(px).allowHardware(false).build()
        return runCatching { (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmap(px, px) }.getOrNull()
    }
}
