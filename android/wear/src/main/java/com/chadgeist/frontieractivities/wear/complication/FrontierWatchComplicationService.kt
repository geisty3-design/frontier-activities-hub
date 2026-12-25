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
 * Pixel Watch 4 Watch-Face Complication surfacing active 30m Weather Hold or countdown to
 * Chad's next scheduled Frontier District Activity / 2nd Wednesday Roundtable.
 */
class FrontierWatchComplicationService : SuspendingComplicationDataSourceService() {

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        return buildComplication(
            type = type,
            shortTitle = "Frontier",
            shortVal = "RT 14d",
            longVal = "Frontier Roundtable in 14d",
            tapIntent = null,
        )
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val snapshot = WatchStoreAndSync.loadCachedSnapshot(applicationContext)
        val wx = WatchStoreAndSync.formatWeatherHoldRemaining(snapshot.weatherHoldEpochMs)
        val (badge, title) = WatchStoreAndSync.nextUpcomingActivitySummary(snapshot)

        val tapPendingIntent = PendingIntent.getActivity(
            applicationContext,
            600,
            Intent(applicationContext, WearMainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return if (wx != null) {
            buildComplication(
                type = request.complicationType,
                shortTitle = "⚡ HOLD",
                shortVal = wx.substringBefore(" "),
                longVal = "⚡ Hold: $wx",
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
