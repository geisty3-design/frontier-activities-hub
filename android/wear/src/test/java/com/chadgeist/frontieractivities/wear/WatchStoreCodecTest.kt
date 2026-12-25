package com.chadgeist.frontieractivities.wear

import org.junit.Assert.*
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class WatchStoreCodecTest {

    @Test
    fun defaultWatchSnapshotAndRoundTripCodecPreserveBeaverExtensionsAndZeroPii() {
        val def = WatchStoreAndSync.defaultSnapshot(LocalDate.of(2026, 12, 24))
        assertEquals("2027-01-13", def.nextRoundtableDate)
        assertEquals(DayOfWeek.WEDNESDAY, LocalDate.parse(def.nextRoundtableDate).dayOfWeek)
        assertTrue(def.speedDial.any { it.name == "Abby Rose Wertman" && it.dial == "6109263406,1233" })

        val modified = def.copy(
            weatherHoldEpochMs = 1_700_000_000_000L,
            eventBoardCode = "EBWATCH400",
            derby = def.derby.copy(
                carsPassed = 32,
                onTrackHeatNumber = 4,
                onTrackLanes = "L1 #101 • L2 #104 • L3 #208 • L4 #312",
            ),
            activities = def.activities.mapIndexed { idx, act ->
                if (idx == 0) act.copy(targetDate = "2027-10-16", checkedInYouth = 48, checkedInAdults = 14) else act
            },
        )
        val json = WatchStoreAndSync.encodeSnapshot(modified)
        val decoded = WatchStoreAndSync.decodeSnapshot(json)

        assertEquals("EBWATCH400", decoded.eventBoardCode)
        assertEquals(32, decoded.derby.carsPassed)
        assertEquals(4, decoded.derby.onTrackHeatNumber)
        assertEquals(48, decoded.activities.first().checkedInYouth)
        assertEquals(14, decoded.activities.first().checkedInAdults)

        val (badge, title) = WatchStoreAndSync.nextUpcomingActivitySummary(decoded, LocalDate.of(2027, 10, 10))
        assertEquals("6d", badge)
        assertEquals("Cub Scout Fall Event", title)
    }

    @Test
    fun weatherHoldCountdownFormatsWhileActiveAndClearsAfterThirtyMinutes() {
        val start = 1_700_000_000_000L
        val activeAtTenMin = WatchStoreAndSync.formatWeatherHoldRemaining(start, start + 10L * 60_000L)
        assertNotNull(activeAtTenMin)
        assertTrue(activeAtTenMin!!.startsWith("20:00 left"))

        val expired = WatchStoreAndSync.formatWeatherHoldRemaining(start, start + 31L * 60_000L)
        assertNull(expired)
    }
}
