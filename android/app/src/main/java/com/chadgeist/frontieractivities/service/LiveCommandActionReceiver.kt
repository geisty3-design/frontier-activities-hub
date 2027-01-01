package com.chadgeist.frontieractivities.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.chadgeist.frontieractivities.data.ActivitiesRepository
import com.chadgeist.frontieractivities.util.EventTimerNotificationHelper
import com.chadgeist.frontieractivities.util.V1900CommandSuite
import com.chadgeist.frontieractivities.util.V400CommandSuite
import com.chadgeist.frontieractivities.wearsync.PhoneWearSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles 1-tap lock-screen & status-bar actions from the Android 16 Promoted
 * Event-Day Live Command Pill without requiring Chad to unlock his Pixel phone.
 */
class LiveCommandActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_LIVE_PILL_NEXT_PERIOD = "com.chadgeist.frontieractivities.ACTION_LIVE_PILL_NEXT_PERIOD"
        const val ACTION_LIVE_PILL_RING_BELL = "com.chadgeist.frontieractivities.ACTION_LIVE_PILL_RING_BELL"
        const val ACTION_LIVE_PILL_DISMISS = "com.chadgeist.frontieractivities.ACTION_LIVE_PILL_DISMISS"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val repo = ActivitiesRepository(context.applicationContext)
        val state = repo.loadState()
        val now = System.currentTimeMillis()

        when (action) {
            ACTION_LIVE_PILL_NEXT_PERIOD -> {
                val slots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
                val total = slots.size.coerceAtLeast(1)
                val nextPeriod = (state.rotationConfig.activePeriodNumber % total) + 1
                val nextSlot = slots.firstOrNull { it.periodNumber == nextPeriod }
                val updated = state.copy(
                    rotationConfig = state.rotationConfig.copy(activePeriodNumber = nextPeriod),
                    liveCommandPill = state.liveCommandPill.copy(
                        isActive = true,
                        headlineLabel = "Period $nextPeriod/$total Active",
                        subStatusLabel = nextSlot?.let { "${it.startClock}–${it.endClock}" }
                            ?: "Advanced at ${V1900CommandSuite.nowClockLabel()}",
                        countdownMinutes = state.rotationConfig.blockMinutes.coerceAtLeast(5),
                        startedEpochMs = now,
                    ),
                )
                val saved = repo.saveState(updated)
                triggerHapticAndTone(context, doubleChime = false)
                EventTimerNotificationHelper.syncEventDayLiveCommandPill(context, saved)
                broadcastStateAndWatchSync(context, saved)
            }

            ACTION_LIVE_PILL_RING_BELL -> {
                triggerHapticAndTone(context, doubleChime = true)
                val updated = state.copy(
                    liveCommandPill = state.liveCommandPill.copy(
                        subStatusLabel = "🔔 Bell sounded ${V1900CommandSuite.nowClockLabel()}",
                    ),
                )
                val saved = repo.saveState(updated)
                EventTimerNotificationHelper.syncEventDayLiveCommandPill(context, saved)
                broadcastStateAndWatchSync(context, saved)
            }

            ACTION_LIVE_PILL_DISMISS -> {
                val updated = state.copy(
                    liveCommandPill = state.liveCommandPill.copy(isActive = false),
                )
                val saved = repo.saveState(updated)
                EventTimerNotificationHelper.syncEventDayLiveCommandPill(context, saved)
                broadcastStateAndWatchSync(context, saved)
            }
        }
    }

    private fun triggerHapticAndTone(context: Context, doubleChime: Boolean) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 95)
            tg.startTone(
                if (doubleChime) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_ACK,
                if (doubleChime) 420 else 220,
            )
        }
        runCatching {
            val vib: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vib?.vibrate(VibrationEffect.createOneShot(if (doubleChime) 280L else 140L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun broadcastStateAndWatchSync(context: Context, saved: com.chadgeist.frontieractivities.model.ActivitiesHubState) {
        context.sendBroadcast(
            Intent(PhoneWearSyncManager.ACTION_WATCH_STATE_UPDATED).setPackage(context.packageName),
        )
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { PhoneWearSyncManager.pushSnapshotToWatch(context.applicationContext, saved) }
        }
    }
}
