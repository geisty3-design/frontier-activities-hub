package com.chadgeist.frontieractivities.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chadgeist.frontieractivities.model.*
import com.chadgeist.frontieractivities.ui.components.StatusPill
import com.chadgeist.frontieractivities.util.CleanCoverPhotoCatalog
import com.chadgeist.frontieractivities.util.EventTimerNotificationHelper
import com.chadgeist.frontieractivities.util.FieldIntents
import com.chadgeist.frontieractivities.util.V500CommandSuite
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ============================================================================
// TAB 1: CLEAN GOOGLE-CALENDAR-STYLE HOME & EVENTS SCREEN
// ============================================================================

@Composable
fun PixelEventsHomeScreen(
    state: ActivitiesHubState,
    focusedActivityId: String?,
    onSelectActivity: (String?) -> Unit,
    onOpenGoogleCalendarSync: () -> Unit,
    onOpenToolById: (String) -> Unit,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var trackFilter by remember { mutableStateOf("ALL") }
    var showAddEventDialog by remember { mutableStateOf(false) }

    val selectedActivity = remember(state.activities, focusedActivityId) {
        focusedActivityId?.let { id -> state.activities.firstOrNull { it.id == id } }
    }

    if (selectedActivity != null) {
        PixelEventDetailScreen(
            state = state,
            activity = selectedActivity,
            onBack = { onSelectActivity(null) },
            onOpenToolById = onOpenToolById,
            onUpdateState = onUpdateState,
            onShowToast = onShowToast,
        )
        return
    }

    val yearActivities = remember(state.activities, state.selectedCycleYear) {
        state.activities
            .filter { it.cycleYear == state.selectedCycleYear }
            .sortedWith(
                compareBy<DistrictActivity>(
                    { it.targetDate.isBlank() },
                    { it.targetDate },
                    { it.title },
                )
            )
    }
    val visibleActivities = remember(yearActivities, trackFilter) {
        if (trackFilter == "ALL") yearActivities
        else yearActivities.filter { it.track == trackFilter }
    }

    val districtTrackYear = yearActivities.filter { it.track != ActivityTrack.DAY_CAMP }
    val lockedYear = districtTrackYear.count { it.dateLockStatus == DateLockStatus.COUNCIL_LOCKED }
    val rtSchedule = remember(today) { V500CommandSuite.computeRoundtableSchedule(today) }

    // Only render Weather Hold alert if actively running right now
    val nowMs = System.currentTimeMillis()
    val holdStart = state.derbyAndCheckIn.lastWeatherHoldEpochMs
    val holdRemainMin = if (holdStart > 0L) {
        val elapsedMin = (nowMs - holdStart) / 60_000L
        if (elapsedMin in 0..29) (30 - elapsedMin) else null
    } else null

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (holdRemainMin != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Weather hold active ($holdRemainMin min remaining)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "Tap Shelter Roll-Call or Clear when all-clear.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                        )
                    }
                    TextButton(
                        onClick = { onOpenToolById("war_room_shelter") },
                    ) {
                        Text("Roll-Call")
                    }
                    TextButton(
                        onClick = {
                            onUpdateState(
                                state.copy(
                                    derbyAndCheckIn = state.derbyAndCheckIn.copy(lastWeatherHoldEpochMs = 0L)
                                )
                            )
                            EventTimerNotificationHelper.syncWeatherHoldNotification(context, 0L)
                            onShowToast("Weather hold cleared")
                        },
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        // Clean At-a-Glance Summary Card (with optional unobstructed seasonal header photo)
        val seasonalBanner = remember(today) { CleanCoverPhotoCatalog.inferSeasonalBannerKey(today) }
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (state.showCleanEventPhotos && seasonalBanner.drawableRes != null) {
                    Image(
                        painter = painterResource(id = seasonalBanner.drawableRes),
                        contentDescription = seasonalBanner.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(118.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${state.selectedCycleYear} Schedule",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Frontier District • Hawk Mountain Council",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = {
                                val next = !state.showCleanEventPhotos
                                onUpdateState(state.copy(showCleanEventPhotos = next))
                                onShowToast(if (next) "Clean photo cards enabled" else "Compact text view enabled")
                            },
                        ) {
                            Icon(
                                imageVector = if (state.showCleanEventPhotos) Icons.Outlined.Photo else Icons.Outlined.ViewHeadline,
                                contentDescription = "Toggle event photos",
                                tint = if (state.showCleanEventPhotos) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                val prevYr = (state.selectedCycleYear - 1).coerceAtLeast(2025)
                                onUpdateState(state.copy(selectedCycleYear = prevYr))
                            },
                        ) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous Year")
                        }
                        IconButton(
                            onClick = {
                                val nextYr = (state.selectedCycleYear + 1).coerceAtMost(2035)
                                onUpdateState(state.copy(selectedCycleYear = nextYr))
                            },
                        ) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Next Year")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PixelSummaryMetricTile(
                        label = "Events",
                        value = "${yearActivities.size}",
                        modifier = Modifier.weight(1f),
                    )
                    PixelSummaryMetricTile(
                        label = "18m Locked",
                        value = "${lockedYear}/${districtTrackYear.size}",
                        modifier = Modifier.weight(1f),
                    )
                    PixelSummaryMetricTile(
                        label = "Roundtable",
                        value = if (rtSchedule.daysUntil == 0L) "Tonight" else "In ${rtSchedule.daysUntil}d",
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { showAddEventDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("New Event")
                    }
                    FilledTonalButton(
                        onClick = onOpenGoogleCalendarSync,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Sync Calendar")
                    }
                }
            }
        }

        // Clean Organization Track Filter Chips + Photos/Compact Toggle Chip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "ALL" to "All (${yearActivities.size})",
                ActivityTrack.CUB_SCOUTS to "Cub Scouts",
                ActivityTrack.SCOUTS_BSA to "Scouts BSA",
                ActivityTrack.DAY_CAMP to "Day Camp",
            ).forEach { (key, label) ->
                FilterChip(
                    selected = trackFilter == key,
                    onClick = { trackFilter = key },
                    label = { Text(label) },
                )
            }
            FilterChip(
                selected = state.showCleanEventPhotos,
                onClick = {
                    val next = !state.showCleanEventPhotos
                    onUpdateState(state.copy(showCleanEventPhotos = next))
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Photo,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = { Text(if (state.showCleanEventPhotos) "Photos" else "Compact") },
            )
        }

        // Event List (Google Calendar Agenda Style)
        if (visibleActivities.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EventAvailable,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Text(
                        text = if (trackFilter == "ALL") {
                            "No events in ${state.selectedCycleYear} yet"
                        } else {
                            "No ${ActivityTrack.label(trackFilter)} events in ${state.selectedCycleYear}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Tap New Event to add an activity or Sync Calendar to pull from your Google Calendar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visibleActivities.forEach { act ->
                    PixelCleanEventRowCard(
                        activity = act,
                        today = today,
                        showCleanPhoto = state.showCleanEventPhotos,
                        onClick = { onSelectActivity(act.id) },
                    )
                }
            }
        }
    }

    if (showAddEventDialog) {
        PixelAddEventDialog(
            defaultYear = state.selectedCycleYear,
            defaultTrack = if (trackFilter == "ALL") ActivityTrack.CUB_SCOUTS else trackFilter,
            onDismiss = { showAddEventDialog = false },
            onCreate = { created ->
                onUpdateState(state.copy(activities = state.activities + created))
                showAddEventDialog = false
                onSelectActivity(created.id)
                onShowToast("Added ${created.title}")
            },
        )
    }
}

@Composable
private fun PixelSummaryMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PixelCleanActivityCoverImage(
    activity: DistrictActivity,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
) {
    val customBitmap = remember(activity.coverPhotoKey, activity.coverPhotoDataUrl) {
        if (activity.coverPhotoKey == CleanCoverPhotoCatalog.CUSTOM && activity.coverPhotoDataUrl.isNotBlank()) {
            CleanCoverPhotoCatalog.decodeDataUrlBitmap(activity.coverPhotoDataUrl)
        } else null
    }
    val drawableRes = remember(activity.id, activity.title, activity.track, activity.seasonLabel, activity.targetDate, activity.coverPhotoKey) {
        if (customBitmap != null) null else CleanCoverPhotoCatalog.resolveDrawableRes(activity)
    }

    if (customBitmap != null) {
        Image(
            bitmap = customBitmap.asImageBitmap(),
            contentDescription = "${activity.title} cover photo",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(cornerRadius)),
        )
    } else if (drawableRes != null) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = "${activity.title} cover photo",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(cornerRadius)),
        )
    }
}

@Composable
private fun PixelCleanEventRowCard(
    activity: DistrictActivity,
    today: LocalDate,
    showCleanPhoto: Boolean,
    onClick: () -> Unit,
) {
    val parsedDate = remember(activity.targetDate) {
        ActivitiesDomainLogic.parseIsoDate(activity.targetDate)
    }
    val monthShort = remember(parsedDate) {
        parsedDate?.format(DateTimeFormatter.ofPattern("MMM", Locale.US))?.uppercase(Locale.US) ?: "DATE"
    }
    val dayNum = remember(parsedDate) {
        parsedDate?.dayOfMonth?.toString() ?: "TBD"
    }
    val horizon = remember(activity, today) {
        ActivitiesDomainLogic.evaluateEighteenMonthRule(activity, today)
    }
    val doneTasks = activity.checklist.count { it.done }
    val totalTasks = activity.checklist.size
    val hasCover = showCleanPhoto && activity.coverPhotoKey != CleanCoverPhotoCatalog.NONE

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Google Calendar–style Date Tile
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (parsedDate != null) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.size(width = 52.dp, height = 58.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = monthShort,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (parsedDate != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = dayNum,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (parsedDate != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = buildString {
                        append(ActivityTrack.label(activity.track))
                        if (activity.venue.isNotBlank()) {
                            append(" • ")
                            append(activity.venue)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(label = horizon.badge, tone = horizon.tone)
                    if (totalTasks > 0) {
                        Text(
                            text = "$doneTasks/$totalTasks tasks",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (hasCover) {
                PixelCleanActivityCoverImage(
                    activity = activity,
                    modifier = Modifier.size(width = 58.dp, height = 58.dp),
                    cornerRadius = 12.dp,
                )
            }

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Open event",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PixelAddEventDialog(
    defaultYear: Int,
    defaultTrack: String,
    onDismiss: () -> Unit,
    onCreate: (DistrictActivity) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }
    var venue by remember { mutableStateOf("") }
    var track by remember { mutableStateOf(defaultTrack) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        ActivityTrack.CUB_SCOUTS to "Cub Scouts",
                        ActivityTrack.SCOUTS_BSA to "Scouts BSA",
                        ActivityTrack.DAY_CAMP to "Day Camp",
                    ).forEach { (tk, lbl) ->
                        FilterChip(
                            selected = track == tk,
                            onClick = { track = tk },
                            label = { Text(lbl) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event name") },
                    placeholder = { Text("e.g., Frontier Pinewood Derby") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Date (YYYY-MM-DD, optional)") },
                    placeholder = { Text("$defaultYear-10-16") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = venue,
                    onValueChange = { venue = it },
                    label = { Text("Location / Venue (optional)") },
                    placeholder = { Text("Hawk Mountain Scout Reservation") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    val cleanDate = targetDate.trim()
                    val parsedYear = ActivitiesDomainLogic.parseIsoDate(cleanDate)?.year ?: defaultYear
                    onCreate(
                        DistrictActivity(
                            id = "act-${System.currentTimeMillis()}",
                            title = title.trim(),
                            track = track,
                            categoryKey = "CUSTOM",
                            cycleYear = parsedYear,
                            seasonLabel = "Scheduled",
                            targetDate = cleanDate,
                            venue = venue.trim(),
                            dateLockStatus = if (track == ActivityTrack.DAY_CAMP) {
                                DateLockStatus.DAY_CAMP_COUNCIL
                            } else {
                                DateLockStatus.NEEDS_DATE
                            },
                        )
                    )
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

// ============================================================================
// FOCUSED SINGLE-EVENT DETAIL SCREEN (OVERVIEW, CHECKLIST, SCHEDULE, TOOLS)
// ============================================================================

@Composable
private fun PixelEventDetailScreen(
    state: ActivitiesHubState,
    activity: DistrictActivity,
    onBack: () -> Unit,
    onOpenToolById: (String) -> Unit,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var subTab by remember { mutableStateOf("OVERVIEW") }
    var showGcalPushDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun saveActivity(updated: DistrictActivity) {
        onUpdateState(
            state.copy(
                activities = state.activities.map { if (it.id == activity.id) updated else it }
            )
        )
    }

    var titleDraft by remember(activity.id, activity.title) { mutableStateOf(activity.title) }
    var dateDraft by remember(activity.id, activity.targetDate) { mutableStateOf(activity.targetDate) }
    var venueDraft by remember(activity.id, activity.venue) { mutableStateOf(activity.venue) }
    var regUrlDraft by remember(activity.id, activity.registrationUrl) { mutableStateOf(activity.registrationUrl) }
    var feeDraft by remember(activity.id, activity.feePerYouth) {
        mutableStateOf(if (activity.feePerYouth == 0.0) "" else "%.2f".format(Locale.US, activity.feePerYouth))
    }

    var newChecklistText by remember { mutableStateOf("") }
    var newRosTime by remember { mutableStateOf("") }
    var newRosTitle by remember { mutableStateOf("") }

    val customCoverLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            val cleanDataUrl = CleanCoverPhotoCatalog.importExifStrippedCoverDataUrl(context, uri)
            if (cleanDataUrl != null) {
                saveActivity(
                    activity.copy(
                        coverPhotoKey = CleanCoverPhotoCatalog.CUSTOM,
                        coverPhotoDataUrl = cleanDataUrl,
                    )
                )
                onShowToast("Cover photo updated (EXIF/GPS stripped)")
            } else {
                onShowToast("Could not load selected image")
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Clean Back Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("All Events")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { showGcalPushDialog = true }) {
                    Icon(Icons.Outlined.CalendarMonth, contentDescription = "Save to Google Calendar")
                }
                IconButton(
                    onClick = {
                        FieldIntents.shareIcsFile(context, activity)
                            .onFailure { onShowToast("Could not share calendar invite") }
                    },
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share .ics")
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete Event")
                }
            }
        }

        // Event Header (with clean unobstructed Google-Calendar-style cover photo)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.showCleanEventPhotos && activity.coverPhotoKey != CleanCoverPhotoCatalog.NONE) {
                    PixelCleanActivityCoverImage(
                        activity = activity,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp),
                        cornerRadius = 16.dp,
                    )
                }
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = buildString {
                        append(ActivityTrack.label(activity.track))
                        append(" • ")
                        append(activity.targetDate.ifBlank { "Date TBD" })
                        if (activity.venue.isNotBlank()) {
                            append(" • ")
                            append(activity.venue)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val horizon = ActivitiesDomainLogic.evaluateEighteenMonthRule(activity)
                StatusPill(label = horizon.badge, tone = horizon.tone)
            }
        }

        // 4 Clean Section Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "OVERVIEW" to "Details",
                "CHECKLIST" to "Checklist (${activity.checklist.count { it.done }}/${activity.checklist.size})",
                "SCHEDULE" to "Schedule (${activity.runOfShow.size})",
                "TOOLS" to "Event Tools",
            ).forEach { (k, label) ->
                FilterChip(
                    selected = subTab == k,
                    onClick = { subTab = k },
                    label = { Text(label) },
                )
            }
        }

        when (subTab) {
            "OVERVIEW" -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Cover Photo",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val currentPhotoKey = activity.coverPhotoKey.ifBlank { CleanCoverPhotoCatalog.AUTO }
                            CleanCoverPhotoCatalog.presets.forEach { opt ->
                                FilterChip(
                                    selected = currentPhotoKey == opt.key,
                                    onClick = {
                                        saveActivity(activity.copy(coverPhotoKey = opt.key))
                                    },
                                    label = { Text(opt.label) },
                                )
                            }
                            FilterChip(
                                selected = currentPhotoKey == CleanCoverPhotoCatalog.CUSTOM && activity.coverPhotoDataUrl.isNotBlank(),
                                onClick = { customCoverLauncher.launch("image/*") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("Custom Photo") },
                            )
                        }

                        Text(
                            text = "Organization Track",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                ActivityTrack.CUB_SCOUTS to "Cub Scouts",
                                ActivityTrack.SCOUTS_BSA to "Scouts BSA",
                                ActivityTrack.DAY_CAMP to "Day Camp",
                            ).forEach { (tk, lbl) ->
                                FilterChip(
                                    selected = activity.track == tk,
                                    onClick = { saveActivity(activity.copy(track = tk)) },
                                    label = { Text(lbl) },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = titleDraft,
                            onValueChange = { titleDraft = it },
                            label = { Text("Event title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = dateDraft,
                                onValueChange = { dateDraft = it },
                                label = { Text("Target date (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.1f),
                            )
                            OutlinedTextField(
                                value = feeDraft,
                                onValueChange = { feeDraft = it },
                                label = { Text("Youth fee ($)") },
                                singleLine = true,
                                modifier = Modifier.weight(0.9f),
                            )
                        }

                        OutlinedTextField(
                            value = venueDraft,
                            onValueChange = { venueDraft = it },
                            label = { Text("Venue / Camp") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = regUrlDraft,
                            onValueChange = { regUrlDraft = it },
                            label = { Text("Council registration link (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (activity.track != ActivityTrack.DAY_CAMP) {
                            Text(
                                text = "Council 18-Month Date Lock",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    DateLockStatus.NEEDS_DATE to "Date Needed",
                                    DateLockStatus.PROPOSED_TO_COUNCIL to "Proposed to Council",
                                    DateLockStatus.COUNCIL_LOCKED to "Council Locked",
                                ).forEach { (st, lbl) ->
                                    FilterChip(
                                        selected = activity.dateLockStatus == st,
                                        onClick = {
                                            val subDate = if (st != DateLockStatus.NEEDS_DATE && activity.councilSubmittedDate.isBlank()) {
                                                LocalDate.now().toString()
                                            } else activity.councilSubmittedDate
                                            saveActivity(activity.copy(dateLockStatus = st, councilSubmittedDate = subDate))
                                        },
                                        label = { Text(lbl) },
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val cleanDate = dateDraft.trim()
                                val yr = ActivitiesDomainLogic.parseIsoDate(cleanDate)?.year ?: activity.cycleYear
                                saveActivity(
                                    activity.copy(
                                        title = titleDraft.trim().ifBlank { activity.title },
                                        targetDate = cleanDate,
                                        cycleYear = yr,
                                        venue = venueDraft.trim(),
                                        registrationUrl = regUrlDraft.trim(),
                                        feePerYouth = feeDraft.toDoubleOrNull()?.coerceAtLeast(0.0) ?: activity.feePerYouth,
                                    )
                                )
                                onShowToast("Saved event details")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Save Details")
                        }
                    }
                }
            }

            "CHECKLIST" -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = newChecklistText,
                                onValueChange = { newChecklistText = it },
                                label = { Text("Add checklist task") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                enabled = newChecklistText.isNotBlank(),
                                onClick = {
                                    val task = ChecklistTask(
                                        id = "chk-${System.currentTimeMillis()}",
                                        title = newChecklistText.trim(),
                                        done = false,
                                    )
                                    newChecklistText = ""
                                    saveActivity(activity.copy(checklist = activity.checklist + task))
                                },
                            ) {
                                Text("Add")
                            }
                        }

                        V800PlaybookTemplateRow(
                            activity = activity,
                            onApplyUpdatedActivity = { updatedAct, msg ->
                                saveActivity(updatedAct)
                                onShowToast(msg)
                            },
                        )

                        if (activity.checklist.isEmpty()) {
                            Text(
                                text = "No checklist tasks yet. Add your own above or tap a playbook template.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            activity.checklist.forEach { task ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = task.done,
                                        onCheckedChange = { checked ->
                                            saveActivity(
                                                activity.copy(
                                                    checklist = activity.checklist.map {
                                                        if (it.id == task.id) it.copy(done = checked) else it
                                                    }
                                                )
                                            )
                                        },
                                    )
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (task.done) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            saveActivity(
                                                activity.copy(
                                                    checklist = activity.checklist.filterNot { it.id == task.id }
                                                )
                                            )
                                        },
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "Remove task",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "SCHEDULE" -> {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = newRosTime,
                                onValueChange = { newRosTime = it },
                                label = { Text("Time") },
                                placeholder = { Text("8:30 AM") },
                                singleLine = true,
                                modifier = Modifier.weight(0.42f),
                            )
                            OutlinedTextField(
                                value = newRosTitle,
                                onValueChange = { newRosTitle = it },
                                label = { Text("Schedule block") },
                                placeholder = { Text("Check-in & Opening Flags") },
                                singleLine = true,
                                modifier = Modifier.weight(0.58f),
                            )
                        }
                        Button(
                            enabled = newRosTitle.isNotBlank(),
                            onClick = {
                                val blk = RunOfShowBlock(
                                    id = "ros-${System.currentTimeMillis()}",
                                    timeLabel = newRosTime.trim().ifBlank { "TBD" },
                                    title = newRosTitle.trim(),
                                )
                                newRosTime = ""
                                newRosTitle = ""
                                saveActivity(activity.copy(runOfShow = activity.runOfShow + blk))
                            },
                        ) {
                            Text("Add Schedule Block")
                        }

                        if (activity.runOfShow.isEmpty()) {
                            Text(
                                text = "No day-of schedule blocks yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            activity.runOfShow.forEach { blk ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = blk.done,
                                        onCheckedChange = { checked ->
                                            saveActivity(
                                                activity.copy(
                                                    runOfShow = activity.runOfShow.map {
                                                        if (it.id == blk.id) it.copy(done = checked) else it
                                                    }
                                                )
                                            )
                                        },
                                    )
                                    Text(
                                        text = "${blk.timeLabel} — ${blk.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (blk.done) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (blk.done) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            saveActivity(
                                                activity.copy(
                                                    runOfShow = activity.runOfShow.filterNot { it.id == blk.id }
                                                )
                                            )
                                        },
                                    ) {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "Remove block",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "TOOLS" -> {
                val quickTools = remember(activity.track) {
                    when (activity.track) {
                        ActivityTrack.CUB_SCOUTS -> listOf(
                            Triple("pinewood_derby", "Pinewood Derby & Track Timer", "5.00 oz inspection, Perfect-N heats, USB timer & pit queue"),
                            Triple("rata_range_command", "RATA Range, Relays & Armorer", "BB, Archery & Slingshot ratios, relay tickets, ammo lots & postal shoot"),
                            Triple("regatta_space", "Raingutter Regatta & Space Derby", "Double-elimination craft brackets & spring scoring"),
                            Triple("qr_gate_scanner", "QR Check-In & Car Inspection Tags", "Camera QR gate scanner, Express Passes & Avery 5160 stickers"),
                            Triple("leader_family_guides", "Leader & Bilingual Family Guides", "2-page Cubmaster guide & English/Spanish family packing PDF"),
                            Triple("federation_portal", "Public Event Micro-Site & Split", "Publish read-only ?portal= QR page & multi-district split"),
                            Triple("budget_deposits", "Budget, Break-Even & Gate Deposit", "What-if fee simulator, cash/check deposit & Beaver worksheets"),
                        )
                        ActivityTrack.DAY_CAMP -> listOf(
                            Triple("day_camp_5day", "5-Day Day Camp Plan & Camp Crier", "Mon-Fri themes, Den Walkers, daily rations & staff briefing PDF"),
                            Triple("rata_range_command", "RATA Range, Relays & Armorer", "BB, Archery & Slingshot ratios, relay tickets, ammo lots & postal shoot"),
                            Triple("day_camp_safety", "Den Headcount Parity & Hydration Bell", "Morning/dismissal parity check, Heat-Index bell & NCAP vault"),
                            Triple("safe_range", "Shooting Sports & Range Preflight", "BB, Archery & Slingshot Rangemaster ratios & throughput"),
                            Triple("qr_gate_scanner", "QR Gate Scanner & Volunteer Clock", "Camera QR check-in & volunteer arrival/departure hours"),
                            Triple("federation_portal", "Public Family Micro-Site", "Publish ?portal= QR with packing list, parking & weather status"),
                        )
                        else -> listOf(
                            Triple("first_aid_meet", "First Aid Meet & Judge Stopwatch", "100-pt patrol scenarios, countdown timer & chief judge tie-breaker"),
                            Triple("rata_range_command", "RATA Range, Relays & Armorer", "Archery, .22 Rifle, Shotgun, Chalkball & Tomahawk ratios, relays & lots"),
                            Triple("klondike_orienteering", "Klondike Derby & Timed Orienteering", "Yukon town sled scoring, timed waves & custom competitions"),
                            Triple("trail_map_gps", "Offline Trail Map & Venue GPS", "GeoJSON/GPX camp map, compass bearings & Watch 4 Wayfinder"),
                            Triple("safe_range", "SAFE Preflight, Range & Dress Rehearsal", "25-point readiness audit, range ratios & Emergency Action Plan"),
                            Triple("leader_family_guides", "2-Page Scoutmaster & Patrol Guide", "Printable 2-page patrol leader packet, packing list & schedule"),
                            Triple("federation_portal", "Joint-Camporee Split & Public Portal", "Frontier + Black Rock cost split, Council Cup & ?portal= QR"),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    quickTools.forEach { (toolId, title, desc) ->
                        PixelCleanLinkCard(
                            icon = Icons.Outlined.Construction,
                            title = title,
                            subtitle = desc,
                            onClick = { onOpenToolById(toolId) },
                        )
                    }
                }
            }
        }
    }

    if (showGcalPushDialog) {
        V800GoogleCalendarPushDialog(
            activity = activity,
            routing = state.orgCalendarRouting,
            onDismiss = { showGcalPushDialog = false },
            onActivityUpdated = { updatedAct, msg ->
                saveActivity(updatedAct)
                showGcalPushDialog = false
                onShowToast(msg)
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete event?") },
            text = { Text("Remove \"${activity.title}\" from your schedule?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    onClick = {
                        onUpdateState(
                            state.copy(
                                activities = state.activities.filterNot { it.id == activity.id },
                                deletedActivityIds = (state.deletedActivityIds + activity.id).distinct(),
                            )
                        )
                        showDeleteConfirm = false
                        onBack()
                        onShowToast("Removed ${activity.title}")
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

// ============================================================================
// TAB 2: CLEAN GOOGLE-TASKS-STYLE TASKS, SUPPORT TEAM & UNITS SCREEN
// ============================================================================

@Composable
fun PixelTasksAndTeamScreen(
    state: ActivitiesHubState,
    openAddMemberOnLaunch: Boolean,
    onConsumeAddMemberLaunch: () -> Unit,
    onOpenToolById: (String) -> Unit,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var section by remember { mutableStateOf("TASKS") }
    var newTaskTitle by remember { mutableStateOf("") }
    var showCompletedTasks by remember { mutableStateOf(false) }
    var showTermMilestones by remember { mutableStateOf(false) }

    var showAddMemberDialog by remember { mutableStateOf(false) }
    var teamTrackFilter by remember { mutableStateOf("ALL") }

    var showAddUnitDialog by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openAddMemberOnLaunch) {
        if (openAddMemberOnLaunch) {
            section = "TEAM"
            showAddMemberDialog = true
            onConsumeAddMemberLaunch()
        }
    }

    val openActions = remember(state.actionItems) { state.actionItems.filter { !it.done } }
    val doneActions = remember(state.actionItems) { state.actionItems.filter { it.done } }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Clean Section Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = section == "TASKS",
                onClick = { section = "TASKS" },
                label = { Text("My Tasks (${openActions.size})") },
                leadingIcon = { Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
            FilterChip(
                selected = section == "TEAM",
                onClick = { section = "TEAM" },
                label = { Text("Support Team (${state.teamMembers.size})") },
                leadingIcon = { Icon(Icons.Outlined.Groups, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
            FilterChip(
                selected = section == "UNITS_NOTES",
                onClick = { section = "UNITS_NOTES" },
                label = { Text("Units & Notes") },
                leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }

        when (section) {
            "TASKS" -> {
                // Quick-Add Task Card (Google Tasks style)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "To-Dos & Action Items",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OutlinedTextField(
                                value = newTaskTitle,
                                onValueChange = { newTaskTitle = it },
                                label = { Text("Add a task") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                enabled = newTaskTitle.isNotBlank(),
                                onClick = {
                                    val item = CommitteeActionItem(
                                        id = "ai-${System.currentTimeMillis()}",
                                        title = newTaskTitle.trim(),
                                        ownerLabel = state.profile.name,
                                    )
                                    newTaskTitle = ""
                                    onUpdateState(state.copy(actionItems = listOf(item) + state.actionItems))
                                },
                            ) {
                                Text("Add")
                            }
                        }

                        if (openActions.isEmpty()) {
                            Text(
                                text = "All caught up — no open action items.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            openActions.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = false,
                                        onCheckedChange = {
                                            onUpdateState(
                                                state.copy(
                                                    actionItems = state.actionItems.map {
                                                        if (it.id == item.id) it.copy(done = true) else it
                                                    }
                                                )
                                            )
                                        },
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        if (item.dueDate.isNotBlank()) {
                                            Text(
                                                text = "Due ${item.dueDate}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            onUpdateState(
                                                state.copy(
                                                    actionItems = state.actionItems.filterNot { it.id == item.id }
                                                )
                                            )
                                        },
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        if (doneActions.isNotEmpty()) {
                            TextButton(onClick = { showCompletedTasks = !showCompletedTasks }) {
                                Text(
                                    if (showCompletedTasks) "Hide completed (${doneActions.size})"
                                    else "Completed (${doneActions.size})"
                                )
                            }
                            if (showCompletedTasks) {
                                doneActions.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = true,
                                            onCheckedChange = {
                                                onUpdateState(
                                                    state.copy(
                                                        actionItems = state.actionItems.map {
                                                            if (it.id == item.id) it.copy(done = false) else it
                                                        }
                                                    )
                                                )
                                            },
                                        )
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            textDecoration = TextDecoration.LineThrough,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Upcoming Event Checklist Items (unified glance)
                val openEventTasks = remember(state.activities, state.selectedCycleYear) {
                    state.activities
                        .filter { it.cycleYear == state.selectedCycleYear }
                        .flatMap { act -> act.checklist.filter { !it.done }.map { act to it } }
                        .take(10)
                }
                if (openEventTasks.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Event Prep Tasks (${state.selectedCycleYear})",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            openEventTasks.forEach { (act, task) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = false,
                                        onCheckedChange = {
                                            val nextActs = state.activities.map { a ->
                                                if (a.id != act.id) a
                                                else a.copy(
                                                    checklist = a.checklist.map { t ->
                                                        if (t.id == task.id) t.copy(done = true) else t
                                                    }
                                                )
                                            }
                                            onUpdateState(state.copy(activities = nextActs))
                                        },
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = task.title, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = act.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Annual Chair Term Checklist (Quiet collapsible card)
                if (state.termChecklist.isNotEmpty()) {
                    val termDone = state.termChecklist.count { it.done }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showTermMilestones = !showTermMilestones },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Annual Chair Term Milestones",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "$termDone of ${state.termChecklist.size} completed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = if (showTermMilestones) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = "Toggle milestones",
                                )
                            }
                            if (showTermMilestones) {
                                state.termChecklist.forEach { tm ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = tm.done,
                                            onCheckedChange = { checked ->
                                                onUpdateState(
                                                    state.copy(
                                                        termChecklist = state.termChecklist.map {
                                                            if (it.id == tm.id) it.copy(done = checked) else it
                                                        }
                                                    )
                                                )
                                            },
                                        )
                                        Text(
                                            text = tm.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            textDecoration = if (tm.done) TextDecoration.LineThrough else TextDecoration.None,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "TEAM" -> {
                val visibleTeam = remember(state.teamMembers, teamTrackFilter) {
                    if (teamTrackFilter == "ALL") state.teamMembers
                    else state.teamMembers.filter { it.focusTrack == teamTrackFilter }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Activities Support Team",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Ad-hoc event leads & volunteers across Cub, Scouts BSA & Day Camp",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(onClick = { showAddMemberDialog = true }) {
                                Text("Add Member")
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "ALL" to "All (${state.teamMembers.size})",
                                ActivityTrack.CUB_SCOUTS to "Cub Scouts",
                                ActivityTrack.SCOUTS_BSA to "Scouts BSA",
                                ActivityTrack.DAY_CAMP to "Day Camp",
                            ).forEach { (tk, lbl) ->
                                FilterChip(
                                    selected = teamTrackFilter == tk,
                                    onClick = { teamTrackFilter = tk },
                                    label = { Text(lbl) },
                                )
                            }
                        }
                    }
                }

                if (visibleTeam.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("No support team members added yet", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Tap Add Member to track single-event volunteers and Nominating Committee appointments.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    visibleTeam.forEach { m ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PixelMonogramAvatar(name = m.name)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(text = m.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${m.roleTitle} • ${ActivityTrack.label(m.focusTrack)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    StatusPill(
                                        label = TeamMemberStage.label(m.stage),
                                        tone = if (m.stage == TeamMemberStage.CONFIRMED || m.stage == TeamMemberStage.APPOINTED) {
                                            HorizonVerdictTone.GOOD
                                        } else {
                                            HorizonVerdictTone.NEUTRAL
                                        },
                                        onClick = {
                                            val nextStage = TeamMemberStage.next(m.stage)
                                            onUpdateState(
                                                state.copy(
                                                    teamMembers = state.teamMembers.map {
                                                        if (it.id == m.id) it.copy(stage = nextStage) else it
                                                    }
                                                )
                                            )
                                            onShowToast("${m.name}: ${TeamMemberStage.label(nextStage)}")
                                        },
                                    )
                                }
                                if (m.phone.isNotBlank()) {
                                    IconButton(onClick = { FieldIntents.dialPhone(context, m.phone) }) {
                                        Icon(Icons.Outlined.Call, contentDescription = "Call ${m.name}")
                                    }
                                }
                                if (m.email.isNotBlank()) {
                                    IconButton(
                                        onClick = {
                                            FieldIntents.sendEmail(
                                                context,
                                                m.email,
                                                "Frontier District Activities — ${m.roleTitle}",
                                                "",
                                            )
                                        },
                                    ) {
                                        Icon(Icons.Outlined.Email, contentDescription = "Email ${m.name}")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        onUpdateState(
                                            state.copy(
                                                teamMembers = state.teamMembers.filterNot { it.id == m.id }
                                            )
                                        )
                                        onShowToast("Removed ${m.name}")
                                    },
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                PixelCleanLinkCard(
                    icon = Icons.Outlined.VolunteerActivism,
                    title = "Volunteer Shift Signup Board & Briefings",
                    subtitle = "Publish volunteer QR shift slots, radio channel blasts & 1-page station briefings",
                    onClick = { onOpenToolById("volunteer_shifts_comms") },
                )
            }

            "UNITS_NOTES" -> {
                // Frontier Units Directory
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Frontier Packs & Troops (${state.frontierUnits.size})", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Units tracked across district events",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(onClick = { showAddUnitDialog = true }) {
                                Text("Add Unit")
                            }
                        }

                        if (state.frontierUnits.isEmpty()) {
                            Text(
                                "No units added yet. Tap Add Unit to register Frontier Packs and Troops.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.frontierUnits.forEach { u ->
                                    AssistChip(
                                        onClick = {},
                                        label = { Text(u.unitLabel) },
                                    )
                                }
                            }
                        }
                    }
                }

                // Meeting Notes
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Meeting Notes (${state.meetingNotes.size})", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Committee, Roundtable & Council Activities notes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(onClick = { showAddNoteDialog = true }) {
                                Text("New Note")
                            }
                        }

                        if (state.meetingNotes.isEmpty()) {
                            Text(
                                "No meeting notes logged yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            state.meetingNotes.take(15).forEach { note ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "${MeetingCadence.label(note.cadenceType)} • ${note.date}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(text = note.summary, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddMemberDialog) {
        var name by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var track by remember { mutableStateOf(ActivityTrack.CUB_SCOUTS) }

        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add Support Team Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            ActivityTrack.CUB_SCOUTS to "Cub Scouts",
                            ActivityTrack.SCOUTS_BSA to "Scouts BSA",
                            ActivityTrack.DAY_CAMP to "Day Camp",
                        ).forEach { (tk, lbl) ->
                            FilterChip(
                                selected = track == tk,
                                onClick = { track = tk },
                                label = { Text(lbl) },
                            )
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full name") }, singleLine = true)
                    OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Event role (e.g., Derby Pit Lead)") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone (optional)") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val member = SupportTeamMember(
                            id = "tm-${System.currentTimeMillis()}",
                            name = name.trim(),
                            focusTrack = track,
                            roleTitle = role.trim().ifBlank { "Activities Support" },
                            phone = phone.trim(),
                            email = email.trim(),
                        )
                        onUpdateState(state.copy(teamMembers = state.teamMembers + member))
                        showAddMemberDialog = false
                        onShowToast("Added ${member.name}")
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showAddUnitDialog) {
        var unitLabel by remember { mutableStateOf("") }
        var unitType by remember { mutableStateOf("PACK") }
        AlertDialog(
            onDismissRequest = { showAddUnitDialog = false },
            title = { Text("Add Frontier Unit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = unitType == "PACK", onClick = { unitType = "PACK" }, label = { Text("Cub Pack") })
                        FilterChip(selected = unitType == "TROOP", onClick = { unitType = "TROOP" }, label = { Text("Scouts BSA Troop") })
                    }
                    OutlinedTextField(
                        value = unitLabel,
                        onValueChange = { unitLabel = it },
                        label = { Text("Unit name (e.g., Pack 412)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = unitLabel.isNotBlank(),
                    onClick = {
                        val entry = DistrictUnitEntry(
                            id = "unit-${System.currentTimeMillis()}",
                            unitLabel = unitLabel.trim(),
                            unitType = unitType,
                        )
                        onUpdateState(state.copy(frontierUnits = state.frontierUnits + entry))
                        showAddUnitDialog = false
                        onShowToast("Added ${entry.unitLabel}")
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddUnitDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showAddNoteDialog) {
        var cadence by remember { mutableStateOf(MeetingCadence.DISTRICT_RT) }
        var summary by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddNoteDialog = false },
            title = { Text("Log Meeting Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MeetingCadence.ordered.forEach { cad ->
                            FilterChip(
                                selected = cadence == cad,
                                onClick = { cadence = cad },
                                label = { Text(MeetingCadence.label(cad)) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = summary,
                        onValueChange = { summary = it },
                        label = { Text("Notes & takeaways") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = summary.isNotBlank(),
                    onClick = {
                        val note = MeetingNote(
                            id = "mn-${System.currentTimeMillis()}",
                            cadenceType = cadence,
                            date = LocalDate.now().toString(),
                            summary = summary.trim(),
                        )
                        onUpdateState(state.copy(meetingNotes = listOf(note) + state.meetingNotes))
                        showAddNoteDialog = false
                        onShowToast("Saved meeting note")
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddNoteDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// ============================================================================
// TAB 3: CLEAN GOOGLE-CONTACTS-STYLE DIRECTORY (FRONTIER & BEAVER CENTER)
// ============================================================================

@Composable
fun PixelContactsDirectoryScreen(
    state: ActivitiesHubState,
    onUpdateState: (ActivitiesHubState) -> Unit,
    onShowToast: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var orgFilter by remember { mutableStateOf("ALL") }
    var editingContact by remember { mutableStateOf<LeadershipContact?>(null) }
    var showAddContact by remember { mutableStateOf(false) }

    fun isCouncilContact(c: LeadershipContact): Boolean {
        return c.relationship.contains("Council", ignoreCase = true) ||
            c.relationship.contains("Beaver", ignoreCase = true) ||
            c.phone.contains("926-3406")
    }

    val filtered = remember(state.leadershipContacts, query, orgFilter) {
        state.leadershipContacts.filter { c ->
            val matchesOrg = when (orgFilter) {
                "DISTRICT" -> !isCouncilContact(c)
                "COUNCIL" -> isCouncilContact(c)
                else -> true
            }
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                c.personName.contains(q, ignoreCase = true) ||
                c.roleTitle.contains(q, ignoreCase = true) ||
                c.phone.contains(q, ignoreCase = true) ||
                c.email.contains(q, ignoreCase = true)
            matchesOrg && matchesQuery
        }
    }

    val districtContacts = remember(filtered) { filtered.filterNot(::isCouncilContact) }
    val councilContacts = remember(filtered) { filtered.filter(::isCouncilContact) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Search Bar
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search contacts or extensions...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                "ALL" to "All (${state.leadershipContacts.size})",
                "DISTRICT" to "Frontier District",
                "COUNCIL" to "Beaver Service Center",
            ).forEach { (k, lbl) ->
                FilterChip(
                    selected = orgFilter == k,
                    onClick = { orgFilter = k },
                    label = { Text(lbl) },
                )
            }
            AssistChip(
                onClick = { showAddContact = true },
                leadingIcon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Add Contact") },
            )
        }

        // Beaver Family Service Center Quick Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Beaver Family Service Center",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "5027 Pottsville Pike, Reading, PA 19605 • (610) 926-3406",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { FieldIntents.dialPhone(context, "(610) 926-3406") },
                ) {
                    Icon(Icons.Outlined.Call, contentDescription = "Call Beaver Service Center")
                }
                IconButton(
                    onClick = {
                        runCatching {
                            val mapUri = Uri.parse("geo:0,0?q=5027+Pottsville+Pike+Reading+PA+19605")
                            context.startActivity(Intent(Intent.ACTION_VIEW, mapUri))
                        }
                    },
                ) {
                    Icon(Icons.Outlined.Place, contentDescription = "Directions")
                }
            }
        }

        if (districtContacts.isNotEmpty()) {
            Text(
                text = "Frontier District Committee",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                districtContacts.forEach { contact ->
                    PixelContactRowCard(
                        contact = contact,
                        onEdit = { editingContact = contact },
                    )
                }
            }
        }

        if (councilContacts.isNotEmpty()) {
            Text(
                text = "Hawk Mountain Council Staff",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                councilContacts.forEach { contact ->
                    PixelContactRowCard(
                        contact = contact,
                        onEdit = { editingContact = contact },
                    )
                }
            }
        }
    }

    if (editingContact != null || showAddContact) {
        val existing = editingContact
        var personName by remember(existing) { mutableStateOf(existing?.personName.orEmpty()) }
        var roleTitle by remember(existing) { mutableStateOf(existing?.roleTitle.orEmpty()) }
        var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
        var email by remember(existing) { mutableStateOf(existing?.email.orEmpty()) }
        var orgGroup by remember(existing) {
            mutableStateOf(
                if (existing != null && isCouncilContact(existing)) "Hawk Mountain Council"
                else "Frontier District"
            )
        }

        AlertDialog(
            onDismissRequest = {
                editingContact = null
                showAddContact = false
            },
            title = { Text(if (existing != null) "Edit Contact" else "New Contact") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = orgGroup == "Frontier District",
                            onClick = { orgGroup = "Frontier District" },
                            label = { Text("Frontier District") },
                        )
                        FilterChip(
                            selected = orgGroup == "Hawk Mountain Council",
                            onClick = { orgGroup = "Hawk Mountain Council" },
                            label = { Text("Council Staff") },
                        )
                    }
                    OutlinedTextField(value = personName, onValueChange = { personName = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = roleTitle, onValueChange = { roleTitle = it }, label = { Text("Role / Position") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone / Extension") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    enabled = personName.isNotBlank() || roleTitle.isNotBlank(),
                    onClick = {
                        if (existing != null) {
                            val updated = existing.copy(
                                personName = personName.trim(),
                                roleTitle = roleTitle.trim(),
                                relationship = orgGroup,
                                phone = phone.trim(),
                                email = email.trim(),
                            )
                            onUpdateState(
                                state.copy(
                                    leadershipContacts = state.leadershipContacts.map {
                                        if (it.id == existing.id) updated else it
                                    }
                                )
                            )
                        } else {
                            val created = LeadershipContact(
                                id = "lc-${System.currentTimeMillis()}",
                                roleTitle = roleTitle.trim().ifBlank { "District Contact" },
                                relationship = orgGroup,
                                personName = personName.trim(),
                                phone = phone.trim(),
                                email = email.trim(),
                            )
                            onUpdateState(state.copy(leadershipContacts = state.leadershipContacts + created))
                        }
                        editingContact = null
                        showAddContact = false
                        onShowToast("Saved contact")
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        editingContact = null
                        showAddContact = false
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun PixelContactRowCard(
    contact: LeadershipContact,
    onEdit: () -> Unit,
) {
    val context = LocalContext.current
    val displayName = contact.personName.ifBlank { contact.roleTitle }
    val subtitle = buildString {
        if (contact.personName.isNotBlank() && contact.roleTitle.isNotBlank()) {
            append(contact.roleTitle)
        }
        if (contact.phone.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(contact.phone)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelMonogramAvatar(name = displayName)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (contact.phone.isNotBlank()) {
                FilledTonalIconButton(
                    onClick = { FieldIntents.dialPhone(context, contact.phone) },
                ) {
                    Icon(
                        Icons.Outlined.Call,
                        contentDescription = "Call $displayName",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (contact.email.isNotBlank()) {
                IconButton(
                    onClick = {
                        FieldIntents.sendEmail(
                            context,
                            contact.email,
                            "Frontier District Activities",
                            "",
                        )
                    },
                ) {
                    Icon(
                        Icons.Outlined.Email,
                        contentDescription = "Email $displayName",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun PixelMonogramAvatar(name: String) {
    val initials = remember(name) {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
            parts.size == 1 -> parts.first().take(2).uppercase(Locale.US)
            else -> "FD"
        }
    }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
fun PixelCleanLinkCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
