package com.chadgeist.frontieractivities.wear.complication

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.chadgeist.frontieractivities.wear.WatchStoreAndSync
import com.chadgeist.frontieractivities.wear.WearMainActivity

/**
 * Pixel Watch 4 Watch-Face Complication surfacing:
 * 1. Active 30-minute GTSS Severe Weather Hold countdown (`⚡ HOLD`), or
 * 2. Live NWS Venue Temperature, Wind-Chill / Heat-Index & Severe Alert badge (`WC 18°` / `⚠️ NWS`), or
 * 3. Countdown to Chad's next scheduled Frontier District Activity / 2nd-Wednesday Roundtable.
 */
class FrontierWatchComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        return buildComplication(
            type = type,
            shortTitle = "WC 24°",
            shortVal = "🥶32°F",
            longVal = "HMSR Camp: 32°F (WC 24°F) • Clear",
            tapIntent = null,
        )
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val snapshot = WatchStoreAndSync.loadCachedSnapshot(applicationContext)
        val wxHold = WatchStoreAndSync.formatWeatherHoldRemaining(snapshot.weatherHoldEpochMs)
        val (badge, title) = WatchStoreAndSync.nextUpcomingActivitySummary(snapshot)

        val tapPendingIntent = PendingIntent.getActivity(
            applicationContext,
            600,
            Intent(applicationContext, WearMainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return if (wxHold != null) {
            buildComplication(
                type = request.complicationType,
                shortTitle = "⚡ HOLD",
                shortVal = wxHold.substringBefore(" "),
                longVal = "⚡ Hold: $wxHold",
                tapIntent = tapPendingIntent,
            )
        } else if (snapshot.venueWeather.hasData) {
            val (shortT, shortV, longV) = WatchStoreAndSync.formatVenueWeatherComplicationSummary(
                wx = snapshot.venueWeather,
                fallbackBadge = badge,
                fallbackTitle = title,
            )
            buildComplication(
                type = request.complicationType,
                shortTitle = shortT,
                shortVal = shortV,
                longVal = "$longV • $badge",
                tapIntent = tapPendingIntent,
            )
        } else {
            buildComplication(
                type = request.complicationType,
                shortTitle = "Frontier",
                shortVal = badge.take(7),
                longVal = "$badge • $title",
                tapIntent = tapPendingIntent,
            )
        }
    }

    private fun buildComplication(
        type: ComplicationType,
        shortTitle: String,
        shortVal: String,
        longVal: String,
        tapIntent: PendingIntent?,
    ): ComplicationData? {
        val desc = PlainComplicationText.Builder("Frontier Activities Hub: $longVal").build()
        return when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
                text = PlainComplicationText.Builder(shortVal).build(),
                contentDescription = desc,
            )
                .setTitle(PlainComplicationText.Builder(shortTitle).build())
                .setTapAction(tapIntent)
                .build()

            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
                text = PlainComplicationText.Builder(longVal).build(),
                contentDescription = desc,
            )
                .setTitle(PlainComplicationText.Builder(shortTitle).build())
                .setTapAction(tapIntent)
                .build()

            else -> null
        }
    }
}
