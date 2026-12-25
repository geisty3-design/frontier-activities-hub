package com.chadgeist.frontieractivities.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.chadgeist.frontieractivities.MainActivity
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.data.ActivitiesRepository
import com.chadgeist.frontieractivities.model.*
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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_WIDGET_WEATHER_HOLD) {
            runCatching {
                val now = System.currentTimeMillis()
                val repo = ActivitiesRepository(context)
                val cur = repo.loadState()
                repo.saveState(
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
            }
            refreshAllWidgets(context)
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

            var headlineText = "Frontier Activities Horizon"
            var sublineText = "Cubs (3) • First Aid Meet • Day Camp Support"

            if (state != null) {
                val districtEvents = state.activities.filter {
                    it.cycleYear == state.selectedCycleYear && it.track != ActivityTrack.DAY_CAMP
                }
                val locked = districtEvents.count { it.dateLockStatus == DateLockStatus.COUNCIL_LOCKED }
                val confirmedTeam = state.teamMembers.count {
                    it.stage == TeamMemberStage.CONFIRMED || it.stage == TeamMemberStage.APPOINTED
                }
                headlineText = "$locked/${districtEvents.size} 18m Locked • $confirmedTeam Team"

                val activeHold = ActivitiesDomainLogic.formatActiveWeatherHold(
                    state.derbyAndCheckIn.lastWeatherHoldEpochMs
                )
                if (activeHold != null) {
                    sublineText = activeHold
                } else {
                    val upcoming = state.activities
                        .mapNotNull { act ->
                            ActivitiesDomainLogic.parseIsoDate(act.targetDate)?.let { d ->
                                act to ChronoUnit.DAYS.between(today, d)
                            }
                        }
                        .filter { it.second >= 0L }
                        .minByOrNull { it.second }

                    if (upcoming != null) {
                        val dayTag = if (upcoming.second == 0L) "Today" else "In ${upcoming.second}d"
                        sublineText = "$dayTag: ${upcoming.first.title}"
                    } else {
                        val pending = districtEvents.size - locked
                        sublineText = if (pending > 0) {
                            "$pending activity date(s) need 18m Council lock"
                        } else {
                            "All ${state.selectedCycleYear} Frontier dates Council-locked ✓"
                        }
                    }
                }
            }

            val openAppPi = PendingIntent.getActivity(
                context,
                8100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val recruitPi = PendingIntent.getActivity(
                context,
                8101,
                Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_RECRUIT_TEAM
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val eventDayPi = PendingIntent.getActivity(
                context,
                8102,
                Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_EVENT_DAY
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
                val views = RemoteViews(context.packageName, R.layout.widget_activities)
                views.setTextViewText(R.id.widget_headline, headlineText)
                views.setTextViewText(R.id.widget_subline, sublineText)
                views.setOnClickPendingIntent(R.id.widget_root, openAppPi)
                views.setOnClickPendingIntent(R.id.widget_btn_recruit, recruitPi)
                views.setOnClickPendingIntent(R.id.widget_btn_event_day, eventDayPi)
                views.setOnClickPendingIntent(R.id.widget_btn_weather, weatherPi)
                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
