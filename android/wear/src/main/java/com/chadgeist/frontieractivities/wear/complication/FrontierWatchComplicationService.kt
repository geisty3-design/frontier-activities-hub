package com.chadgeist.frontieractivities.wear.complication

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.chadgeist.frontieractivities.wear.WatchStoreAndSync
import com.chadgeist.frontieractivities.wear.WearMainActivity

/**
 * Pixel Watch 4 Multi-Type Watch-Face Complication (`SHORT_TEXT`, `LONG_TEXT`, `RANGED_VALUE`) surfacing:
 * 1. Active 30-minute GTSS Severe Weather Hold countdown (`⚡ HOLD`, progress ring 0..30m), or
 * 2. Live NWS Venue Temperature / Wind-Chill / Heat-Index + Station Rotation / Preflight progress ring, or
 * 3. Countdown to Chad's next scheduled Frontier District Activity / 2nd-Wednesday Roundtable.
 */
class FrontierWatchComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        return buildComplication(
            type = type,
            shortTitle = "P3/6",
            shortVal = "92%",
            longVal = "HMSR Camp: Period 3/6 • Preflight 92% GO",
            rangeValue = 92f,
            rangeMin = 0f,
            rangeMax = 100f,
            tapIntent = null,
        )
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val snapshot = WatchStoreAndSync.loadCachedSnapshot(applicationContext)
        val wxHold = WatchStoreAndSync.formatWeatherHoldRemaining(snapshot.weatherHoldEpochMs)
        val (badge, title) = WatchStoreAndSync.nextUpcomingActivitySummary(snapshot)
        val v19 = snapshot.v19Command

        val tapPendingIntent = PendingIntent.getActivity(
            applicationContext,
            600,
            Intent(applicationContext, WearMainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (wxHold != null) {
            val remMin = ((snapshot.weatherHoldEpochMs + 30L * 60_000L - System.currentTimeMillis()) / 60_000f)
                .coerceIn(0f, 30f)
            return buildComplication(
                type = request.complicationType,
                shortTitle = "⚡ HOLD",
                shortVal = wxHold.substringBefore(" "),
                longVal = "⚡ Hold: $wxHold",
                rangeValue = remMin,
                rangeMin = 0f,
                rangeMax = 30f,
                tapIntent = tapPendingIntent,
            )
        }

        val totalPeriods = snapshot.rotation.totalPeriods.coerceAtLeast(1)
        val curPeriod = snapshot.rotation.activePeriodNumber.coerceIn(1, totalPeriods)
        val progressPct = if (v19.livePillActive || v19.checkedInUnitCount > 0) {
            (curPeriod.toFloat() / totalPeriods.toFloat()) * 100f
        } else if (v19.dressRehearsalScorePct > 0) {
            v19.dressRehearsalScorePct.toFloat()
        } else {
            (curPeriod.toFloat() / totalPeriods.toFloat()) * 100f
        }

        return if (snapshot.venueWeather.hasData) {
            val (shortT, shortV, longV) = WatchStoreAndSync.formatVenueWeatherComplicationSummary(
                wx = snapshot.venueWeather,
                fallbackBadge = badge,
                fallbackTitle = title,
            )
            buildComplication(
                type = request.complicationType,
                shortTitle = shortT,
                shortVal = shortV,
                longVal = "$longV • P$curPeriod/$totalPeriods",
                rangeValue = progressPct,
                rangeMin = 0f,
                rangeMax = 100f,
                tapIntent = tapPendingIntent,
            )
        } else {
            val shortTitle = if (v19.livePillActive) "P$curPeriod/$totalPeriods" else "Frontier"
            val shortVal = if (v19.dressRehearsalScorePct > 0 && !v19.livePillActive) {
                "${v19.dressRehearsalScorePct}%"
            } else {
                badge.take(7)
            }
            buildComplication(
                type = request.complicationType,
                shortTitle = shortTitle,
                shortVal = shortVal,
                longVal = "$badge • $title • P$curPeriod/$totalPeriods",
                rangeValue = progressPct,
                rangeMin = 0f,
                rangeMax = 100f,
                tapIntent = tapPendingIntent,
            )
        }
    }

    private fun buildComplication(
        type: ComplicationType,
        shortTitle: String,
        shortVal: String,
        longVal: String,
        rangeValue: Float,
        rangeMin: Float,
        rangeMax: Float,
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

            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = rangeValue.coerceIn(rangeMin, rangeMax),
                min = rangeMin,
                max = rangeMax,
                contentDescription = desc,
            )
                .setText(PlainComplicationText.Builder(shortVal).build())
                .setTitle(PlainComplicationText.Builder(shortTitle).build())
                .setTapAction(tapIntent)
                .build()

            else -> null
        }
    }
}
