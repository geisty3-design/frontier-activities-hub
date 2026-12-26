package com.chadgeist.frontieractivities.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.chadgeist.frontieractivities.MainActivity
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.data.ActivitiesRepository
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.model.ActivitiesHubState
import com.chadgeist.frontieractivities.model.ActivityTrack
import com.chadgeist.frontieractivities.model.DateLockStatus
import com.chadgeist.frontieractivities.model.TeamMemberStage
import com.chadgeist.frontieractivities.util.V900CommandSuite
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class ActivitiesWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        renderWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        renderWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_WEATHER_HOLD) {
            runCatching {
                val now = System.currentTimeMillis()
                val repo = ActivitiesRepository(context)
                val cur = repo.loadState()
                val saved = repo.saveState(
                    cur.copy(
                        derbyAndCheckIn = cur.derbyAndCheckIn.copy(
                            lastWeatherHoldEpochMs = now
                        )
                    )
                )
                com.chadgeist.frontieractivities.util.EventTimerNotificationHelper.syncWeatherHoldNotification(
                    context,
                    now,
                )
                refreshAllWidgets(context, saved)
            }
        }
    }

    companion object {
        const val ACTION_WIDGET_WEATHER_HOLD = "com.chadgeist.frontieractivities.ACTION_WIDGET_WEATHER_HOLD"

        fun refreshAllWidgets(context: Context, preloadedState: ActivitiesHubState? = null) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, ActivitiesWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    renderWidgets(context, mgr, ids, preloadedState)
                }
            }
        }

        private fun renderWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            preloadedState: ActivitiesHubState? = null,
        ) {
            val state = preloadedState ?: runCatching { ActivitiesRepository(context).loadState() }.getOrNull()
            val today = LocalDate.now()

            var countdownBadge = "READY"
            var headlineText = "Frontier District Command"
            var sublineText = "Tap + Event or sync Google Calendar"
            var expandedQueueText = ""

            if (state != null) {
                val districtEvents = state.activities.filter {
                    it.cycleYear == state.selectedCycleYear && it.track != ActivityTrack.DAY_CAMP
                }
                val locked = districtEvents.count { it.dateLockStatus == DateLockStatus.COUNCIL_LOCKED }
                val confirmedTeam = state.teamMembers.count {
                    it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
                }
                val activeHold = ActivitiesDomainLogic.formatActiveWeatherHold(
                    state.derbyAndCheckIn.lastWeatherHoldEpochMs
                )

                val upcomingSorted = state.activities
                    .mapNotNull { act ->
                        ActivitiesDomainLogic.parseIsoDate(act.targetDate)?.let { d ->
                            act to ChronoUnit.DAYS.between(today, d)
                        }
                    }
                    .filter { it.second >= 0L }
                    .sortedBy { it.second }

                val nextUpcoming = upcomingSorted.firstOrNull()
                val alerts = V900CommandSuite.evaluateProactiveAlerts(state, today)

                if (activeHold != null) {
                    countdownBadge = "⚡ HOLD"
                    headlineText = activeHold
                    sublineText = nextUpcoming?.let { "${it.first.title} • ${it.first.venue.ifBlank { "On-Site" }}" }
                        ?: "${state.activities.size} event(s) • $confirmedTeam confirmed team"
                } else if (nextUpcoming != null) {
                    val days = nextUpcoming.second
                    countdownBadge = when (days) {
                        0L -> "TODAY!"
                        1L -> "TOMORROW"
                        else -> "IN ${days}D"
                    }
                    headlineText = nextUpcoming.first.title
                    val venuePart = nextUpcoming.first.venue.takeIf { it.isNotBlank() }?.let { " @ $it" }.orEmpty()
                    sublineText = "${nextUpcoming.first.targetDate}$venuePart • $locked/${districtEvents.size} 18m locked"
                } else if (state.activities.isNotEmpty()) {
                    countdownBadge = "${state.activities.size} EVTS"
                    headlineText = "$locked/${districtEvents.size} 18m Locked • $confirmedTeam Team"
                    sublineText = "Set a YYYY-MM-DD Target Date for live countdowns"
                } else {
                    countdownBadge = "CLEAN"
                    headlineText = "0 Events • $confirmedTeam Support Team"
                    sublineText = "Tap + Event or sync your Google Calendar"
                }

                val extraLines = mutableListOf<String>()
                upcomingSorted.drop(1).take(2).forEach { (act, d) ->
                    val tag = if (d == 0L) "Today" else "${d}d"
                    extraLines += "• Next (+$tag): ${act.title} (${act.targetDate})"
                }
                if (alerts.isNotEmpty()) {
                    extraLines += "🔔 ${alerts.size} active milestone / gear alert(s)"
                }
                expandedQueueText = extraLines.joinToString("\n")
            }

            val openAppPi = PendingIntent.getActivity(
                context,
                8100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val quickAddEventPi = PendingIntent.getActivity(
                context,
                8104,
                Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_QUICK_ADD_EVENT
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val voiceNotePi = PendingIntent.getActivity(
                context,
                8105,
                Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_VOICE_NOTE
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val speakBriefingPi = PendingIntent.getActivity(
                context,
                8106,
                Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_SPEAK_BRIEFING
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val weatherPi = PendingIntent.getBroadcast(
                context,
                8103,
                Intent(context, ActivitiesWidgetProvider::class.java).apply {
                    action = ACTION_WIDGET_WEATHER_HOLD
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            appWidgetIds.forEach { widgetId ->
                val opts = appWidgetManager.getAppWidgetOptions(widgetId)
                val minHeightDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                val minWidthDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)

                val views = RemoteViews(context.packageName, R.layout.widget_activities)
                views.setTextViewText(R.id.widget_countdown_badge, countdownBadge)
                views.setTextViewText(R.id.widget_headline, headlineText)
                views.setTextViewText(R.id.widget_subline, sublineText)
                views.setTextViewText(R.id.widget_expanded_queue, expandedQueueText)

                // Responsive visibility as user resizes the Material You widget horizontally or vertically
                views.setViewVisibility(
                    R.id.widget_top_row,
                    if (minHeightDp >= 96) View.VISIBLE else View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_expanded_queue,
                    if (minHeightDp >= 155 && expandedQueueText.isNotBlank()) View.VISIBLE else View.GONE,
                )
                views.setViewVisibility(
                    R.id.widget_btn_weather,
                    if (minWidthDp >= 210) View.VISIBLE else View.GONE,
                )

                views.setOnClickPendingIntent(R.id.widget_root, openAppPi)
                views.setOnClickPendingIntent(R.id.widget_btn_add_event, quickAddEventPi)
                views.setOnClickPendingIntent(R.id.widget_btn_voice_note, voiceNotePi)
                views.setOnClickPendingIntent(R.id.widget_btn_briefing, speakBriefingPi)
                views.setOnClickPendingIntent(R.id.widget_btn_weather, weatherPi)
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
