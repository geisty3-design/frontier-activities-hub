package com.chadgeist.frontieractivities.wear

import android.content.Intent
import com.chadgeist.frontieractivities.wear.ota.WatchOtaUpdater
import com.google.android.gms.wearable.ChannelClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Receives live snapshots, wrist pings, and Bluetooth-streamed Watch OTA APKs pushed from
 * the paired Pixel phone.
 */
class WatchWearableListenerService : WearableListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        @Volatile
        private var incomingBluetoothOtaTag: String = "latest"
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        val appCtx = applicationContext
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == WatchStoreAndSync.PATH_WATCH_SNAPSHOT
            ) {
                val payload = DataMapItem.fromDataItem(event.dataItem).dataMap.getString("payload_json")
                if (!payload.isNullOrBlank()) {
                    WatchStoreAndSync.saveCachedSnapshot(appCtx, payload)
                    WatchStoreAndSync.notifyWatchUi(appCtx)
                }
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        val appCtx = applicationContext
        when (messageEvent.path) {
            WatchStoreAndSync.PATH_WATCH_SNAPSHOT_MSG -> {
                val payload = messageEvent.data.toString(Charsets.UTF_8)
                if (payload.isNotBlank()) {
                    WatchStoreAndSync.saveCachedSnapshot(appCtx, payload)
                    WatchStoreAndSync.notifyWatchUi(appCtx)
                }
            }

            WatchStoreAndSync.PATH_PHONE_PING -> {
                WatchHaptics.twoMinuteWarning(appCtx)
                WatchStoreAndSync.notifyWatchUi(appCtx, "Pixel Phone Connected ✓")
            }

            WatchOtaUpdater.PATH_WATCH_OTA_META -> {
                val raw = messageEvent.data.toString(Charsets.UTF_8)
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                val tag = obj?.optString("tagName", "latest")?.ifBlank { "latest" } ?: "latest"
                incomingBluetoothOtaTag = tag
                WatchHaptics.tick(appCtx)
                WatchStoreAndSync.notifyWatchUi(appCtx, "Receiving $tag via Phone BT...")
            }

            else -> super.onMessageReceived(messageEvent)
        }
    }

    override fun onChannelOpened(channel: ChannelClient.Channel) {
        if (channel.path != WatchOtaUpdater.PATH_WATCH_OTA_APK) {
            super.onChannelOpened(channel)
            return
        }
        val appCtx = applicationContext
        val tagForThisStream = incomingBluetoothOtaTag
        serviceScope.launch {
            val channelClient = Wearable.getChannelClient(appCtx)
            val targetFile = WatchOtaUpdater.stagedWatchApkFile(appCtx)
            val tempFile = File(targetFile.parentFile, "${targetFile.name}.bt.part")
            val receivedOk = runCatching {
                channelClient.getInputStream(channel).await().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                        }
                    }
                }
                if (tempFile.exists() && tempFile.length() > 1_000_000L) {
                    if (targetFile.exists()) targetFile.delete()
                    tempFile.renameTo(targetFile)
                    WatchOtaUpdater.setPendingStagedTag(appCtx, tagForThisStream)
                    true
                } else {
                    false
                }
            }.getOrElse {
                false
            }
            if (tempFile.exists()) runCatching { tempFile.delete() }
            runCatching { channelClient.close(channel).await() }

            if (receivedOk) {
                WatchHaptics.twoMinuteWarning(appCtx)
                if (WatchOtaUpdater.canInstallPackages(appCtx)) {
                    WatchStoreAndSync.notifyWatchUi(appCtx, "Opening $tagForThisStream Installer...")
                    WatchOtaUpdater.commitApkViaPackageInstaller(appCtx, targetFile)
                } else {
                    // Bring watch app to foreground so user can grant unknown-sources & tap Install
                    val openIntent = Intent(appCtx, WearMainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        putExtra("focus_ota", true)
                    }
                    runCatching { appCtx.startActivity(openIntent) }
                    WatchStoreAndSync.notifyWatchUi(appCtx, "$tagForThisStream Ready — Tap Install OTA")
                }
            } else {
                WatchStoreAndSync.notifyWatchUi(appCtx, "Bluetooth OTA stream interrupted")
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
