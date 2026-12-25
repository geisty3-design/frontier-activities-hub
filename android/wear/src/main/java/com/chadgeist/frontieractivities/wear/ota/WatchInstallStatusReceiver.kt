package com.chadgeist.frontieractivities.wear.ota

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import com.chadgeist.frontieractivities.wear.WatchHaptics
import com.chadgeist.frontieractivities.wear.WatchStoreAndSync

/**
 * Receives PackageInstaller.Session commit callbacks on Pixel Watch 4, launching the native
 * Wear OS confirmation dialog when user approval is requested.
 */
class WatchInstallStatusReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    WatchHaptics.tick(context)
                    runCatching { context.startActivity(confirmIntent) }.onFailure {
                        WatchStoreAndSync.notifyWatchUi(context, "Tap Install OTA on Watch")
                    }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                WatchOtaUpdater.setPendingStagedTag(context, null)
                runCatching { WatchOtaUpdater.stagedWatchApkFile(context).delete() }
                WatchHaptics.twoMinuteWarning(context)
                WatchStoreAndSync.notifyWatchUi(context, "Watch Updated ✓")
            }

            else -> {
                val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                WatchHaptics.timeUpAlert(context)
                WatchStoreAndSync.notifyWatchUi(
                    context,
                    "OTA Error ($status)${if (detail.isNotBlank()) ": ${detail.take(28)}" else ""}",
                )
            }
        }
    }
}
