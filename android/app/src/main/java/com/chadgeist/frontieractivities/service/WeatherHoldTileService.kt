package com.chadgeist.frontieractivities.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.chadgeist.frontieractivities.data.ActivitiesRepository
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.widget.ActivitiesWidgetProvider

class WeatherHoldTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        runCatching {
            val now = System.currentTimeMillis()
            val repo = ActivitiesRepository(applicationContext)
            val current = repo.loadState()
            val updated = current.copy(
                derbyAndCheckIn = current.derbyAndCheckIn.copy(
                    lastWeatherHoldEpochMs = now
                )
            )
            repo.saveState(updated)
            com.chadgeist.frontieractivities.util.EventTimerNotificationHelper.syncWeatherHoldNotification(
                applicationContext,
                now,
            )
            ActivitiesWidgetProvider.refreshAllWidgets(applicationContext)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        runCatching {
            val state = ActivitiesRepository(applicationContext).loadState()
            val activeHold = ActivitiesDomainLogic.formatActiveWeatherHold(
                state.derbyAndCheckIn.lastWeatherHoldEpochMs
            )
            if (activeHold != null) {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "30m Weather Hold"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = activeHold.removePrefix("⚡ ")
                }
            } else {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "30m Weather Hold"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Tap on Thunder"
                }
            }
            tile.updateTile()
        }
    }
}
