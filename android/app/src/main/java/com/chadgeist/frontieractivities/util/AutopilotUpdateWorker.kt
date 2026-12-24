package com.chadgeist.frontieractivities.util

import android.content.Context
import androidx.work.*
import com.chadgeist.frontieractivities.BuildConfig
import com.chadgeist.frontieractivities.network.AppUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Periodic 12-hour Wi-Fi background worker that silently checks GitHub Releases
 * for new signed Frontier Activities Hub APK updates and pre-stages the APK in cache
 * when auto-download is enabled so installation is instant on next launch.
 */
class AutopilotUpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!AppUpdater.isAutoCheckEnabled(applicationContext)) {
            return@withContext Result.success()
        }
        val repo = AppUpdater.getSavedRepo(applicationContext)
        AppUpdater.checkLatestRelease(repo, BuildConfig.VERSION_NAME).onSuccess { info ->
            if (info.isNewer) {
                AppUpdater.setPendingBackgroundTag(applicationContext, info.tagName)
                if (AppUpdater.isAutoDownloadEnabled(applicationContext) && info.apkDownloadUrl.isNotBlank()) {
                    AppUpdater.downloadApkToCache(
                        context = applicationContext,
                        downloadUrl = info.apkDownloadUrl,
                        tagName = info.tagName,
                        onProgress = {},
                    )
                }
            } else {
                AppUpdater.setPendingBackgroundTag(applicationContext, null)
            }
        }
        Result.success()
    }
}

object AutopilotUpdateScheduler {
    private const val WORK_NAME = "frontier_activities_autopilot_wifi_ota"

    fun syncSchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.UNMETERED)
            .setRequiresBatteryNotLow(true)
            .build()
        val req = PeriodicWorkRequestBuilder<AutopilotUpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }
}
