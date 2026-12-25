package com.chadgeist.frontieractivities.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

/**
 * Receives live snapshots and wrist pings pushed from the paired Pixel phone over Bluetooth.
 */
class WatchWearableListenerService : WearableListenerService() {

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

            else -> super.onMessageReceived(messageEvent)
        }
    }
}
