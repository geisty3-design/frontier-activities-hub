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
 * Pixel Watch 4 Glanceable Wear OS Tile v19.0 surfacing:
 * - Active 30m Weather Hold / NWS Storm Alert / Next Frontier District Event or Roundtable
 * - Live Checked-In Units & Youth Headcount + Active Station Rotation Period / Derby Heat
 * - Offline Trail Wayfinder Magnetic Compass Bearing (11.5°W) or 25-Pt Dress Rehearsal Score
 * - Direct 1-tap `⏭ Next` & `🔔 Bell` Tile Action Chips
 */
class FrontierWatchTileService : TileService() {

    companion object {
        private const val RESOURCES_VERSION = "19"
    }

    private fun buildActivityClickable(id: String, quickAction: String? = null): ModifiersBuilders.Clickable {
        val actBuilder = ActionBuilders.AndroidActivity.Builder()
            .setPackageName(packageName)
            .setClassName(WearMainActivity::class.java.name)
        if (!quickAction.isNullOrBlank()) {
            actBuilder.addKeyToExtraMapping(
                WearMainActivity.EXTRA_TILE_QUICK_ACTION,
                ActionBuilders.stringExtra(quickAction),
            )
        }
        return ModifiersBuilders.Clickable.Builder()
            .setId(id)
            .setOnClick(
                ActionBuilders.LaunchAction.Builder()
                    .setAndroidActivity(actBuilder.build())
                    .build(),
            )
            .build()
    }

    private fun buildActionPill(
        id: String,
        label: String,
        bgArgb: Int,
        fgArgb: Int,
        quickAction: String,
    ): LayoutElementBuilders.LayoutElement {
        val pillBg = ModifiersBuilders.Background.Builder()
            .setColor(ColorBuilders.argb(bgArgb))
            .setCorner(
                ModifiersBuilders.Corner.Builder()
                    .setRadius(DimensionBuilders.dp(14f))
                    .build(),
            )
            .build()
        return LayoutElementBuilders.Box.Builder()
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setClickable(buildActivityClickable(id, quickAction))
                    .setBackground(pillBg)
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(DimensionBuilders.dp(9f))
                            .setEnd(DimensionBuilders.dp(9f))
                            .setTop(DimensionBuilders.dp(4f))
                            .setBottom(DimensionBuilders.dp(4f))
                            .build(),
                    )
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(label)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(10f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(ColorBuilders.argb(fgArgb))
                            .build(),
                    )
                    .build(),
            )
            .build()
    }

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest,
    ): ListenableFuture<TileBuilders.Tile> {
        val snapshot = WatchStoreAndSync.loadCachedSnapshot(applicationContext)
        val wxHold = WatchStoreAndSync.formatWeatherHoldRemaining(snapshot.weatherHoldEpochMs)
        val (headlineBadge, headlineSub) = WatchStoreAndSync.nextUpcomingActivitySummary(snapshot)
        val v19 = snapshot.v19Command

        val cardBg = ModifiersBuilders.Background.Builder()
            .setColor(ColorBuilders.argb(0xFF0F242D.toInt()))
            .setCorner(
                ModifiersBuilders.Corner.Builder()
                    .setRadius(DimensionBuilders.dp(22f))
                    .build(),
            )
            .build()

        val rootModifiers = ModifiersBuilders.Modifiers.Builder()
            .setClickable(buildActivityClickable("open_frontier_watch_hq"))
            .setBackground(
                ModifiersBuilders.Background.Builder()
                    .setColor(ColorBuilders.argb(0xFF050E12.toInt()))
                    .build(),
            )
            .setPadding(
                ModifiersBuilders.Padding.Builder()
                    .setAll(DimensionBuilders.dp(10f))
                    .build(),
            )
            .build()

        val wx = snapshot.venueWeather
        val primaryHeadline = when {
            wxHold != null -> "⚡ WEATHER HOLD"
            wx.hasData && (wx.activeAlert.isNotBlank() || wx.recommendHold) ->
                "⚠️ ${wx.activeAlert.ifBlank { "STORM ALERT" }.take(16).uppercase()}"
            v19.hqRoomLive && v19.hqRoomCode.isNotBlank() ->
                "📡 ${v19.hqRoomCode} • ${v19.hqPeerCount}P"
            else -> "FRONTIER HQ • $headlineBadge"
        }
        val primaryColor = if (wxHold != null || wx.recommendHold || wx.activeAlert.isNotBlank()) {
            0xFFF87171.toInt()
        } else {
            0xFFFBBF24.toInt()
        }
        val middleLine = wxHold ?: headlineSub

        val wxBadge = if (wx.hasData) "${wx.tempF}°F • " else ""
        val unitsTag = if (v19.checkedInUnitCount > 0) " • ${v19.checkedInUnitCount}U/${v19.checkedInYouthTotal}Y" else ""
        val opsLine = if (snapshot.derby.onTrackHeatNumber > 0) {
            "${wxBadge}H#${snapshot.derby.onTrackHeatNumber} • P${snapshot.rotation.activePeriodNumber}$unitsTag"
        } else {
            "${wxBadge}P${snapshot.rotation.activePeriodNumber}/${snapshot.rotation.totalPeriods}$unitsTag"
        }

        val wayfinderOrPreflightLine = when {
            v19.wayfinderTargetName.isNotBlank() ->
                "🧭 ${v19.wayfinderTargetName.take(12)}: ${v19.wayfinderMagneticDeg}°M ${v19.wayfinderCardinal} • ${v19.wayfinderYards}yd"
            v19.dressRehearsalScorePct > 0 ->
                "🛫 Preflight ${v19.dressRehearsalScorePct}% (${v19.dressRehearsalVerdict})"
            else -> "Tap actions or open Watch HQ"
        }

        val actionRow = LayoutElementBuilders.Row.Builder()
            .setWidth(DimensionBuilders.wrap())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(
                buildActionPill(
                    id = "tile_next_period",
                    label = "⏭ Next P",
                    bgArgb = 0xFF34D399.toInt(),
                    fgArgb = 0xFF031812.toInt(),
                    quickAction = "NEXT_PERIOD",
                ),
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(DimensionBuilders.dp(6f)).build())
            .addContent(
                buildActionPill(
                    id = "tile_ring_bell",
                    label = "🔔 Bell",
                    bgArgb = 0xFF16333F.toInt(),
                    fgArgb = 0xFFFBBF24.toInt(),
                    quickAction = "RING_BELL",
                ),
            )
            .build()

        val innerColumn = LayoutElementBuilders.Column.Builder()
            .setWidth(DimensionBuilders.wrap())
            .setHeight(DimensionBuilders.wrap())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(cardBg)
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setAll(DimensionBuilders.dp(10f))
                            .build(),
                    )
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(primaryHeadline)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(10.5f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(ColorBuilders.argb(primaryColor))
                            .build(),
                    )
                    .build(),
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(3f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(middleLine.take(26))
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(13f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(ColorBuilders.argb(0xFFF1F8FA.toInt()))
                            .build(),
                    )
                    .build(),
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(2f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(opsLine.take(28))
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(10.5f))
                            .setColor(ColorBuilders.argb(0xFF34D399.toInt()))
                            .build(),
                    )
                    .build(),
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(2f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(wayfinderOrPreflightLine.take(30))
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(9.5f))
                            .setColor(ColorBuilders.argb(0xFFA7C4CE.toInt()))
                            .build(),
                    )
                    .build(),
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(5f)).build())
            .addContent(actionRow)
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
                .build(),
        )
    }
}
