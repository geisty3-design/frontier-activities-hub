package com.chadgeist.frontieractivities.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.chadgeist.frontieractivities.MainActivity
import com.chadgeist.frontieractivities.R
import com.chadgeist.frontieractivities.data.ActivitiesRepository
import com.chadgeist.frontieractivities.model.ActivitiesDomainLogic
import com.chadgeist.frontieractivities.model.UnitParticipationStage
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit
import kotlin.math.*

data class FieldWeatherLocation(
    val id: String,
    val shortName: String,
    val lat: Double,
    val lon: Double,
)

data class FieldWeatherSnapshot(
    val locationId: String,
    val temperatureF: Int,
    val windSpeedMph: Int,
    val windLabel: String,
    val windChillF: Int,
    val shortForecast: String,
    val sunsetLabel: String,
    val activeAlert: String?,
)

object ActivitiesWeatherService {

    val LOC_FRONTIER = FieldWeatherLocation("frontier", "Frontier · Oley", 40.3621, -75.7457)
    val LOC_HMSR = FieldWeatherLocation("hmsr", "HMSR Camp", 40.6350, -76.0280)
    val LOC_HMC = FieldWeatherLocation("hmc", "HMC Reading", 40.4085, -75.9515)

    val ALL_LOCATIONS = listOf(LOC_FRONTIER, LOC_HMSR, LOC_HMC)
    private const val PREFS_NAME = "frontier_activities_nws_cache"

    fun computeWindChillF(tempF: Int, windMph: Int): Int {
        if (tempF > 50 || windMph <= 3) return tempF
        val p = windMph.toDouble().pow(0.16)
        val wc = 35.74 + 0.6215 * tempF - 35.75 * p + 0.4275 * tempF * p
        return wc.roundToInt()
    }

    fun computeOfflineSunsetLabel(
        lat: Double,
        lon: Double,
        date: LocalDate = LocalDate.now(),
    ): String {
        val dayOfYear = date.dayOfYear
        val rad = PI / 180.0
        val gamma = (2.0 * PI / 365.0) * (dayOfYear - 1)

        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2 * gamma) -
                0.040849 * sin(2 * gamma)
            )
        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2 * gamma) +
            0.000907 * sin(2 * gamma) -
            0.002697 * cos(3 * gamma) +
            0.00148 * sin(3 * gamma)

        val cosHa = (cos(90.833 * rad) / (cos(lat * rad) * cos(decl))) - tan(lat * rad) * tan(decl)
        val haDeg = acos(cosHa.coerceIn(-1.0, 1.0)) / rad
        val sunsetUtcMinutes = (720.0 - 4.0 * (lon - haDeg) - eqTime).roundToInt()

        val utcMidnight = date.atStartOfDay(ZoneId.of("UTC"))
        val localSunset = utcMidnight.plusMinutes(sunsetUtcMinutes.toLong())
            .withZoneSameInstant(ZoneId.systemDefault())
            .toLocalTime()
        return localSunset.format(DateTimeFormatter.ofPattern("h:mm a"))
    }

    fun loadCachedWeather(context: Context, loc: FieldWeatherLocation): FieldWeatherSnapshot? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("wx_${loc.id}", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val temp = o.optInt("tempF", 54)
            val wind = o.optInt("windMph", 5)
            FieldWeatherSnapshot(
                locationId = loc.id,
                temperatureF = temp,
                windSpeedMph = wind,
                windLabel = o.optString("windLabel", "5 mph"),
                windChillF = computeWindChillF(temp, wind),
                shortForecast = o.optString("shortForecast", "Clear"),
                sunsetLabel = computeOfflineSunsetLabel(loc.lat, loc.lon),
                activeAlert = o.optString("activeAlert", "").ifBlank { null },
            )
        }.getOrNull()
    }

    private fun httpGetJson(urlStr: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 6000
            setRequestProperty("User-Agent", "FrontierActivitiesHub/2.0 (HawkMountainCouncil)")
            setRequestProperty("Accept", "application/geo+json")
        }
        return try {
            conn.inputStream.bufferedReader().use { JSONObject(it.readText()) }
        } finally {
            conn.disconnect()
        }
    }

    fun fetchLiveNwsWeather(context: Context, loc: FieldWeatherLocation): FieldWeatherSnapshot? = runCatching {
        val coord = "%.4f,%.4f".format(loc.lat, loc.lon)
        val pt = httpGetJson("https://api.weather.gov/points/$coord")
        val props = pt.getJSONObject("properties")
        val fcUrl = props.optString("forecastHourly").ifBlank { props.getString("forecast") }
        val fc = httpGetJson(fcUrl)
        val first = fc.getJSONObject("properties").getJSONArray("periods").getJSONObject(0)

        val tempF = first.optInt("temperature", 54)
        val windSpeedStr = first.optString("windSpeed", "5 mph")
        val windDir = first.optString("windDirection", "")
        val windMph = Regex("\\d+").findAll(windSpeedStr)
            .mapNotNull { it.value.toIntOrNull() }
            .maxOrNull() ?: 5
        val windLabel = "$windSpeedStr $windDir".trim()
        val shortFc = first.optString("shortForecast", "Clear")

        val activeAlert = runCatching {
            val al = httpGetJson("https://api.weather.gov/alerts/active?point=$coord")
            val feats = al.optJSONArray("features")
            if (feats != null && feats.length() > 0) {
                feats.getJSONObject(0).getJSONObject("properties").optString("event", "").ifBlank { null }
            } else null
        }.getOrNull()

        val snap = FieldWeatherSnapshot(
            locationId = loc.id,
            temperatureF = tempF,
            windSpeedMph = windMph,
            windLabel = windLabel,
            windChillF = computeWindChillF(tempF, windMph),
            shortForecast = shortFc,
            sunsetLabel = computeOfflineSunsetLabel(loc.lat, loc.lon),
            activeAlert = activeAlert,
        )

        val cacheJson = JSONObject().apply {
            put("tempF", snap.temperatureF)
            put("windMph", snap.windSpeedMph)
            put("windLabel", snap.windLabel)
            put("shortForecast", snap.shortForecast)
            put("activeAlert", snap.activeAlert ?: "")
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("wx_${loc.id}", cacheJson.toString())
            .apply()
        snap
    }.getOrNull()

    private fun coordCacheKey(loc: FieldWeatherLocation): String =
        "wx_v9_${"%.3f_%.3f".format(loc.lat, loc.lon)}"

    fun loadCachedVenueWeatherAssessment(
        context: Context,
        loc: FieldWeatherLocation,
    ): VenueWeatherAssessment? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(coordCacheKey(loc), null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            V900CommandSuite.evaluateGtssWeatherSafety(
                venueLabel = o.optString("venueLabel", loc.shortName),
                lat = loc.lat,
                lon = loc.lon,
                temperatureF = o.optInt("tempF", 62),
                relativeHumidityPct = o.optInt("rhPct", 50),
                windSpeedMph = o.optInt("windMph", 5),
                windLabel = o.optString("windLabel", "5 mph"),
                precipChancePct = o.optInt("precipPct", 0),
                shortForecast = o.optString("shortForecast", "Clear"),
                sunsetLabel = computeOfflineSunsetLabel(loc.lat, loc.lon),
                activeAlert = o.optString("activeAlert", "").ifBlank { null },
            )
        }.getOrNull()
    }

    fun fetchLiveVenueWeatherAssessment(
        context: Context,
        loc: FieldWeatherLocation,
    ): VenueWeatherAssessment? = runCatching {
        val coord = "%.4f,%.4f".format(loc.lat, loc.lon)
        val pt = httpGetJson("https://api.weather.gov/points/$coord")
        val props = pt.getJSONObject("properties")
        val fcUrl = props.optString("forecastHourly").ifBlank { props.getString("forecast") }
        val fc = httpGetJson(fcUrl)
        val first = fc.getJSONObject("properties").getJSONArray("periods").getJSONObject(0)

        val tempF = first.optInt("temperature", 62)
        val rhPct = first.optJSONObject("relativeHumidity")?.optInt("value", 50) ?: 50
        val precipPct = first.optJSONObject("probabilityOfPrecipitation")?.optInt("value", 0) ?: 0
        val windSpeedStr = first.optString("windSpeed", "5 mph")
        val windDir = first.optString("windDirection", "")
        val windMph = Regex("\\d+").findAll(windSpeedStr)
            .mapNotNull { it.value.toIntOrNull() }
            .maxOrNull() ?: 5
        val windLabel = "$windSpeedStr $windDir".trim()
        val shortFc = first.optString("shortForecast", "Clear")

        val activeAlert = runCatching {
            val al = httpGetJson("https://api.weather.gov/alerts/active?point=$coord")
            val feats = al.optJSONArray("features")
            if (feats != null && feats.length() > 0) {
                feats.getJSONObject(0).getJSONObject("properties").optString("event", "").ifBlank { null }
            } else null
        }.getOrNull()

        val assessment = V900CommandSuite.evaluateGtssWeatherSafety(
            venueLabel = loc.shortName,
            lat = loc.lat,
            lon = loc.lon,
            temperatureF = tempF,
            relativeHumidityPct = rhPct,
            windSpeedMph = windMph,
            windLabel = windLabel,
            precipChancePct = precipPct,
            shortForecast = shortFc,
            sunsetLabel = computeOfflineSunsetLabel(loc.lat, loc.lon),
            activeAlert = activeAlert,
        )

        val cacheJson = JSONObject().apply {
            put("venueLabel", assessment.venueLabel)
            put("tempF", assessment.temperatureF)
            put("rhPct", assessment.relativeHumidityPct)
            put("windMph", assessment.windSpeedMph)
            put("windLabel", assessment.windLabel)
            put("precipPct", assessment.precipChancePct)
            put("shortForecast", assessment.shortForecast)
            put("activeAlert", assessment.activeAlert ?: "")
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(coordCacheKey(loc), cacheJson.toString())
            .apply()

        assessment
    }.getOrNull() ?: loadCachedVenueWeatherAssessment(context, loc)
}

/**
 * Pixel Lock-Screen & Status-Bar Live Countdown Chronometer Notification:
 * Displays a zero-CPU-wakeup native Android countdown chronometer while the
 * First Aid Meet Scenario Timer or 30-Minute GTSS Severe Weather Hold is running.
 */
object EventTimerNotificationHelper {

    private const val CHANNEL_LIVE = "frontier_activities_live_timer_channel"
    private const val NOTIF_ID_FIRST_AID = 9201
    private const val NOTIF_ID_WEATHER_HOLD = 9202

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_LIVE) == null) {
            val ch = NotificationChannel(
                CHANNEL_LIVE,
                "Event-Day Live Timers",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Lock-screen countdown clock for First Aid Meet scenarios & 30m Weather Holds"
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun postFirstAidProblemCountdown(
        context: Context,
        stationName: String,
        scenarioTitle: String,
        remainingSec: Int,
    ) {
        if (!hasNotificationPermission(context) || remainingSec <= 0) return
        ensureChannel(context)
        val endEpochMs = System.currentTimeMillis() + remainingSec * 1000L
        val endClock = Instant.ofEpochMilli(endEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm:ss a"))

        val openPi = PendingIntent.getActivity(
            context,
            9211,
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_EVENT_DAY
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_qs_event_day)
            .setContentTitle("$stationName • First Aid Meet Clock")
            .setContentText("$scenarioTitle (Ends $endClock)")
            .setWhen(endEpochMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID_FIRST_AID, notif)
    }

    fun cancelFirstAidProblemCountdown(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID_FIRST_AID)
    }

    fun syncWeatherHoldNotification(context: Context, lastHoldEpochMs: Long) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (lastHoldEpochMs <= 0L) {
            nm.cancel(NOTIF_ID_WEATHER_HOLD)
            return
        }
        val endEpochMs = lastHoldEpochMs + ActivitiesDomainLogic.WEATHER_HOLD_DURATION_MS
        if (System.currentTimeMillis() >= endEpochMs) {
            nm.cancel(NOTIF_ID_WEATHER_HOLD)
            return
        }
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val allClear = Instant.ofEpochMilli(endEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm a"))

        val openPi = PendingIntent.getActivity(
            context,
            9212,
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_EVENT_DAY
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_qs_weather_hold)
            .setContentTitle("⚡ 30-Min GTSS Weather Hold Active")
            .setContentText("All-Clear at $allClear if no new thunder/lightning")
            .setWhen(endEpochMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPi)
            .build()

        nm.notify(NOTIF_ID_WEATHER_HOLD, notif)
    }

    fun postRotationBellCountdown(
        context: Context,
        periodNumber: Int,
        windowLabel: String,
        remainingSec: Int,
    ) {
        if (!hasNotificationPermission(context) || remainingSec <= 0) return
        ensureChannel(context)
        val endEpochMs = System.currentTimeMillis() + remainingSec * 1000L
        val openPi = PendingIntent.getActivity(
            context,
            9213,
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_EVENT_DAY
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_qs_event_day)
            .setContentTitle("Period $periodNumber • Station Rotation Bell")
            .setContentText("Window $windowLabel • Horn sounds at 0:00")
            .setWhen(endEpochMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(9103, notif)
    }

    fun cancelRotationBellCountdown(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(9103)
    }

    private const val CHANNEL_LIVE_PILL = "frontier_live_command_pill_channel"
    private const val NOTIF_ID_LIVE_PILL = 9205

    private fun ensurePromotedPillChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_LIVE_PILL) == null) {
            val ch = NotificationChannel(
                CHANNEL_LIVE_PILL,
                "Android 16 Event-Day Live Command Pill",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Promoted lock-screen & status-bar Event-Day Command Pill with 1-tap Next Block & PA Bell"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        }
    }

    /**
     * Posts or cancels the Android 16 Promoted Ongoing ("Live Updates") Event-Day Command Pill
     * (`POST_PROMOTED_NOTIFICATIONS` + `android.requestPromotedOngoing`) with lock-screen
     * countdown chronometer and 1-tap `⏭ Next Block`, `🔔 PA Bell`, and `✕ End` actions.
     */
    fun syncEventDayLiveCommandPill(
        context: Context,
        state: com.chadgeist.frontieractivities.model.ActivitiesHubState,
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val pill = state.liveCommandPill
        if (!pill.isActive) {
            nm.cancel(NOTIF_ID_LIVE_PILL)
            return
        }
        if (!hasNotificationPermission(context)) return
        ensurePromotedPillChannel(context)

        val slots = V400CommandSuite.generateStationRotationGrid(state.rotationConfig)
        val totalPeriods = slots.size.coerceAtLeast(1)
        val curPeriod = state.rotationConfig.activePeriodNumber.coerceIn(1, totalPeriods)
        val activeSlot = slots.firstOrNull { it.periodNumber == curPeriod }
        val checkedUnits = state.derbyAndCheckIn.unitCheckIns.size
        val hydEval = V1830CommandSuite.evaluateHeatIndexHydrationTier(
            state.hydrationBellConfig.observedTempF,
            state.hydrationBellConfig.observedHumidityPct,
        )

        val now = System.currentTimeMillis()
        val baseStart = if (pill.startedEpochMs > 0L) pill.startedEpochMs else now
        val endEpochMs = baseStart + pill.countdownMinutes.coerceAtLeast(1) * 60_000L
        val headline = pill.headlineLabel.ifBlank { "Period $curPeriod/$totalPeriods Active" }
        val subLine = buildString {
            if (pill.subStatusLabel.isNotBlank()) {
                append(pill.subStatusLabel)
                append(" • ")
            } else if (activeSlot != null) {
                append("${activeSlot.startClock}–${activeSlot.endClock} • ")
            }
            append("$checkedUnits Units In • HI ${hydEval.heatIndexF}°F")
            if (state.hqCommandRoom.isLive && state.hqCommandRoom.roomCode.isNotBlank()) {
                append(" • ${state.hqCommandRoom.roomCode}")
            }
        }

        val openPi = PendingIntent.getActivity(
            context,
            9250,
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_EVENT_DAY
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val nextBlockPi = PendingIntent.getBroadcast(
            context,
            9251,
            Intent(context, com.chadgeist.frontieractivities.service.LiveCommandActionReceiver::class.java).apply {
                action = com.chadgeist.frontieractivities.service.LiveCommandActionReceiver.ACTION_LIVE_PILL_NEXT_PERIOD
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val ringBellPi = PendingIntent.getBroadcast(
            context,
            9252,
            Intent(context, com.chadgeist.frontieractivities.service.LiveCommandActionReceiver::class.java).apply {
                action = com.chadgeist.frontieractivities.service.LiveCommandActionReceiver.ACTION_LIVE_PILL_RING_BELL
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismissPi = PendingIntent.getBroadcast(
            context,
            9253,
            Intent(context, com.chadgeist.frontieractivities.service.LiveCommandActionReceiver::class.java).apply {
                action = com.chadgeist.frontieractivities.service.LiveCommandActionReceiver.ACTION_LIVE_PILL_DISMISS
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val promotedExtras = android.os.Bundle().apply {
            putBoolean("android.requestPromotedOngoing", true)
            putCharSequence("android.shortCriticalText", "P$curPeriod/$totalPeriods")
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_LIVE_PILL)
            .setSmallIcon(R.drawable.ic_qs_event_day)
            .setContentTitle("⛺ $headline")
            .setContentText(subLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subLine))
            .setWhen(if (endEpochMs > now) endEpochMs else now)
            .setUsesChronometer(endEpochMs > now)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPi)
            .addExtras(promotedExtras)
            .addAction(0, "⏭ Next Block", nextBlockPi)
            .addAction(0, "🔔 PA Bell", ringBellPi)
            .addAction(0, "✕ End", dismissPi)
            .build()

        nm.notify(NOTIF_ID_LIVE_PILL, notif)
    }
}

/**
 * 100% Offline 12-Hour Deadline & Pre-Roundtable Notification Worker:
 * Surfaces 60-day / 30-day / 14-day / 7-day activity milestone gates and
 * 2nd Wednesday afternoon Roundtable attendance-push reminders.
 */
class ActivitiesDeadlineWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!ActivitiesDeadlineScheduler.isEnabled(applicationContext)) {
            return Result.success()
        }
        if (!EventTimerNotificationHelper.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        val state = ActivitiesRepository(applicationContext).loadState()
        val prefs = applicationContext.getSharedPreferences(
            ActivitiesDeadlineScheduler.PREFS_NAME,
            Context.MODE_PRIVATE,
        )
        val today = LocalDate.now()

        // 1. 2nd Wednesday Afternoon Pre-Roundtable Activities & Attendance Digest
        val secondWed = today.withDayOfMonth(1)
            .with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.WEDNESDAY))
        if (today == secondWed && LocalTime.now().hour >= 13) {
            val monthKey = "${today.year}-${today.monthValue}"
            if (prefs.getString("last_rt_month", "") != monthKey) {
                val yrActs = state.activities.filter { it.cycleYear == state.selectedCycleYear }
                val totalReg = yrActs.sumOf { a ->
                    a.unitParticipation.values.count {
                        it == UnitParticipationStage.REGISTERED || it == UnitParticipationStage.CHECKED_IN
                    }
                }
                ActivitiesDeadlineScheduler.postReminderNotification(
                    context = applicationContext,
                    notifId = 9301,
                    title = "Tonight: Frontier Roundtable Activities Pitch",
                    body = "Review your 2-Min Activities Pitch, open Support Team asks & unit sign-ups ($totalReg registered).",
                )
                prefs.edit().putString("last_rt_month", monthKey).apply()
            }
        }

        // 2. v9.0.0 Proactive Milestone Gates & Overdue Gear Loan Alerts (100% User-Only Data)
        val alerts = V900CommandSuite.evaluateProactiveAlerts(
            state = state,
            today = today,
            upcomingWindowDays = 7L,
        )
        val epochDay = today.toEpochDay()
        val editor = prefs.edit()
        var postedCount = 0

        alerts.forEachIndexed { idx, alert ->
            if (postedCount >= 3) return@forEachIndexed
            val prefKey = "notified_${alert.dedupKey}"
            val lastNotifiedDay = prefs.getLong(prefKey, -9999L)
            val cooldownDays = if (alert.category == "GEAR_OVERDUE" && alert.daysDelta < 0L) 2L else 4L
            if (epochDay - lastNotifiedDay >= cooldownDays) {
                val baseId = if (alert.category == "GEAR_OVERDUE") 9320 else 9302
                ActivitiesDeadlineScheduler.postReminderNotification(
                    context = applicationContext,
                    notifId = baseId + (alert.dedupKey.hashCode() and 0x7FFF),
                    title = alert.title,
                    body = alert.detail,
                )
                editor.putLong(prefKey, epochDay)
                postedCount += 1
            }
        }
        editor.putLong("last_worker_run_epoch_ms", System.currentTimeMillis()).apply()

        return Result.success()
    }
}

object ActivitiesDeadlineScheduler {
    const val PREFS_NAME = "frontier_activities_deadlines"
    private const val WORK_NAME = "frontier_activities_offline_deadlines"
    private const val WORK_NOW_NAME = "frontier_activities_deadline_check_now"
    private const val CHANNEL_REMINDERS = "frontier_activities_reminders_channel"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean("deadlines_enabled", true)

    fun getLastRunEpochMs(context: Context): Long =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong("last_worker_run_epoch_ms", 0L)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("deadlines_enabled", enabled)
            .apply()
        syncSchedule(context, enabled)
    }

    fun syncSchedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        ensureChannel(context)
        val req = PeriodicWorkRequestBuilder<ActivitiesDeadlineWorker>(12, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun triggerImmediateCheck(context: Context) {
        ensureChannel(context)
        val req = OneTimeWorkRequestBuilder<ActivitiesDeadlineWorker>().build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WORK_NOW_NAME, ExistingWorkPolicy.REPLACE, req)
    }

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_REMINDERS) == null) {
            val ch = NotificationChannel(
                CHANNEL_REMINDERS,
                "Frontier Activities Deadlines & Roundtable",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "90/60/30/7-day activity milestone alerts & 2nd Wednesday Roundtable prep"
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun postReminderNotification(
        context: Context,
        notifId: Int,
        title: String,
        body: String,
    ) {
        ensureChannel(context)
        val openPi = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notifId, notif)
    }
}
