package com.chadgeist.frontieractivities.util

import android.content.Context
import androidx.work.*
import com.chadgeist.frontieractivities.BuildConfig
import com.chadgeist.frontieractivities.network.AppUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class AutopilotUpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!AppUpdater.isAutoCheckEnabled(applicationContext)) {
            return@withContext Result.success()
        }
        AppUpdater.checkLatestRelease(
            repoSlug = AppUpdater.getSavedRepo(applicationContext),
            currentVersion = BuildConfig.VERSION_NAME,
        )
        Result.success()
    }
}

object AutopilotUpdateScheduler {
    private const val WORK_NAME = "frontier_activities_ota_check"

    fun syncSchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .build()
        val req = PeriodicWorkRequestBuilder<AutopilotUpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }
}
