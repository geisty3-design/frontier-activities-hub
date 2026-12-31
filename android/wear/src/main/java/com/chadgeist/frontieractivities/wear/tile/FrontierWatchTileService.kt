package com.chadgeist.frontieractivities.wear.tile

import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.chadgeist.frontieractivities.wear.WatchStoreAndSync
import com.chadgeist.frontieractivities.wear.WearMainActivity
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Swipeable Pixel Watch 4 Tile surfacing active 30m Weather Hold or Next Frontier District
 * Activity / 2nd-Wednesday Roundtable countdown, Active Rotation Period, and Pinewood Heat status.
 */
class FrontierWatchTileService : TileService() {

    companion object {
        private const val RESOURCES_VERSION = "6"
    }

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest,
    ): ListenableFuture<TileBuilders.Tile> {
        val snapshot = WatchStoreAndSync.loadCachedSnapshot(applicationContext)
        val wxHold = WatchStoreAndSync.formatWeatherHoldRemaining(snapshot.weatherHoldEpochMs)
        val (headlineBadge, headlineSub) = WatchStoreAndSync.nextUpcomingActivitySummary(snapshot)

        val launchClickable = ModifiersBuilders.Clickable.Builder()
            .setId("open_frontier_watch_hq")
            .setOnClick(
                ActionBuilders.LaunchAction.Builder()
                    .setAndroidActivity(
                        ActionBuilders.AndroidActivity.Builder()
                            .setPackageName(packageName)
                            .setClassName(WearMainActivity::class.java.name)
                            .build()
                    )
                    .build()
            )
            .build()

        val cardBg = ModifiersBuilders.Background.Builder()
            .setColor(ColorBuilders.argb(0xFF0F242D.toInt()))
            .setCorner(
                ModifiersBuilders.Corner.Builder()
                    .setRadius(DimensionBuilders.dp(22f))
                    .build()
            )
            .build()

        val rootModifiers = ModifiersBuilders.Modifiers.Builder()
            .setClickable(launchClickable)
            .setBackground(
                ModifiersBuilders.Background.Builder()
                    .setColor(ColorBuilders.argb(0xFF050E12.toInt()))
                    .build()
            )
            .setPadding(
                ModifiersBuilders.Padding.Builder()
                    .setAll(DimensionBuilders.dp(14f))
                    .build()
            )
            .build()

        val wx = snapshot.venueWeather
        val primaryHeadline = when {
            wxHold != null -> "⚡ WEATHER HOLD"
            wx.hasData && (wx.activeAlert.isNotBlank() || wx.recommendHold) -> "⚠️ ${wx.activeAlert.ifBlank { "STORM ALERT" }.take(18).uppercase()}"
            else -> "FRONTIER HQ • $headlineBadge"
        }
        val primaryColor = if (wxHold != null || wx.recommendHold || wx.activeAlert.isNotBlank()) {
            0xFFF87171.toInt()
        } else {
            0xFFFBBF24.toInt()
        }
        val middleLine = wxHold ?: headlineSub
        val wxBadge = if (wx.hasData) {
            val feels = when {
                wx.feelsLikeKind == "WIND_CHILL" && wx.windChillF < wx.tempF -> " (WC ${wx.windChillF}°)"
                wx.feelsLikeKind == "HEAT_INDEX" && wx.heatIndexF > wx.tempF -> " (HI ${wx.heatIndexF}°)"
                else -> ""
            }
            "${wx.tempF}°F$feels • "
        } else ""
        val opsLine = if (snapshot.derby.onTrackHeatNumber > 0) {
            "${wxBadge}H#${snapshot.derby.onTrackHeatNumber} • P${snapshot.rotation.activePeriodNumber}"
        } else {
            "${wxBadge}P${snapshot.rotation.activePeriodNumber}/${snapshot.rotation.totalPeriods} • ${snapshot.firstAid.stationName}"
        }

        val innerColumn = LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.wrap())
            .setHeight(DimensionBuilders.wrap())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(cardBg)
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setAll(DimensionBuilders.dp(12f))
                            .build()
                    )
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(primaryHeadline)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(11f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(ColorBuilders.argb(primaryColor))
                            .build()
                    )
                    .build()
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(4f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(middleLine.take(28))
                    .setMaxLines(2)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(14f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(ColorBuilders.argb(0xFFF1F8FA.toInt()))
                            .build()
                    )
                    .build()
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(4f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(opsLine)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(11f))
                            .setColor(ColorBuilders.argb(0xFF34D399.toInt()))
                            .build()
                    )
                    .build()
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(6f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("Tap for Timers & PA →")
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(10f))
                            .setColor(ColorBuilders.argb(0xFFA7C4CE.toInt()))
                            .build()
                    )
                    .build()
            )
            .build()

        val rootBox = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(rootModifiers)
            .addContent(innerColumn)
            .build()

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(60_000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(rootBox))
            .build()

        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest,
    ): ListenableFuture<ResourceBuilders.Resources> {
        return Futures.immediateFuture(
            ResourceBuilders.Resources.Builder()
                .setVersion(RESOURCES_VERSION)
                .build()
        )
    }
}
