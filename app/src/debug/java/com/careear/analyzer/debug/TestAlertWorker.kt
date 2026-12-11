package com.careear.analyzer.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.careear.analyzer.CareearApp
import com.careear.analyzer.data.JobSites
import com.careear.analyzer.work.JobAlerts
import com.careear.analyzer.work.NewJobsWorker

/**
 * Debug builds only: posts new-ad notifications right away from the cached results of a search
 * (the first ad of each site), so their look can be checked without waiting for the 20-minute
 * check or for a real new ad. Nothing is marked seen.
 *
 * adb shell am broadcast -n com.careear.analyzer/.debug.TestAlertReceiver --es query developer
 */
class TestAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val query = intent.getStringExtra("query") ?: "developer"
        val request = OneTimeWorkRequestBuilder<TestAlertWorker>().setInputData(workDataOf("query" to query)).build()
        WorkManager.getInstance(context).enqueue(request)
    }
}

class TestAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val query = inputData.getString("query") ?: return Result.failure()
        val c = (applicationContext as CareearApp).container
        val names = JobSites.all.associate { it.id to it.name }
        val jobs = JobSites.all.mapNotNull { site -> c.jobRepository.cachedFirstPage(site.id, query)?.jobs?.firstOrNull() }
        Log.d("TestAlert", "'$query': ${jobs.size} cached ads (${jobs.joinToString { it.siteId }})")
        val items = jobs.map { NewJobsWorker.enrich(applicationContext, it) }
        JobAlerts.notifyNewJobs(applicationContext, query, items, names)
        return Result.success()
    }
}
