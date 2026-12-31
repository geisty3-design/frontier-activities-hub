package com.chadgeist.frontieractivities.wearsync

import com.chadgeist.frontieractivities.data.ActivitiesRepository
import com.chadgeist.frontieractivities.network.CloudSyncManager
import com.chadgeist.frontieractivities.util.EventTimerNotificationHelper
import com.chadgeist.frontieractivities.util.FieldIntents
import com.chadgeist.frontieractivities.util.PixelPaVoiceAnnouncer
import com.chadgeist.frontieractivities.widget.ActivitiesWidgetProvider
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Background WearableListenerService on the Pixel phone that receives instant wrist commands
 * from the paired Pixel Watch 4 — even when MainActivity is closed or the phone screen is off
 * while connected to a Bluetooth PA speaker across the gym.
 */
class PhoneWearableListenerService : WearableListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path != PhoneWearSyncManager.PATH_WATCH_CMD) {
            super.onMessageReceived(messageEvent)
            return
        }

        val rawJson = messageEvent.data.toString(Charsets.UTF_8)
        val appCtx = applicationContext
        val repository = ActivitiesRepository(appCtx)
        val currentState = repository.loadState()
        val outcome = PhoneWearSyncManager.applyWatchCommandToState(currentState, rawJson)

        val finalState = if (outcome.stateChanged) {
            val saved = repository.saveState(outcome.updatedState)
            EventTimerNotificationHelper.syncWeatherHoldNotification(
                appCtx,
                saved.derbyAndCheckIn.lastWeatherHoldEpochMs,
            )
            ActivitiesWidgetProvider.refreshAllWidgets(appCtx)
            PhoneWearSyncManager.notifyLocalUiStateUpdated(appCtx, outcome.summaryLabel)
            saved
        } else {
            currentState
        }

        outcome.paAnnouncementToSpeak?.let { utterance ->
            PixelPaVoiceAnnouncer.speak(appCtx, utterance)
        }

        outcome.phoneToDial?.let { phone ->
            FieldIntents.dialPhone(appCtx, phone)
        }

        serviceScope.launch(Dispatchers.IO) {
            PhoneWearSyncManager.pushSnapshotToWear(
                context = appCtx,
                state = finalState,
                forceLiveWeatherFetch = outcome.requestLiveVenueWeatherFetch,
            )
            if (outcome.requestBluetoothWatchOta) {
                PhoneWearSyncManager.notifyLocalUiStateUpdated(appCtx, "Relaying Watch OTA APK to Pixel Watch 4...")
                PhoneWearSyncManager.pushWatchApkOtaViaBluetooth(
                    context = appCtx,
                    repoSlug = com.chadgeist.frontieractivities.network.AppUpdater.getSavedRepo(appCtx),
                    onProgress = { _, _ -> },
                )
            }
            if (outcome.stateChanged && CloudSyncManager.getConnectedAccount(appCtx) != null) {
                CloudSyncManager.syncWorkspace(
                    context = appCtx,
                    localState = finalState,
                    forcePushLocal = true,
                )
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
