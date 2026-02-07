package com.rightweather.calc

import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SunPositionUtilsTest {

    // San Francisco: 37.7749, -122.4194
    private val sfLat = 37.7749
    private val sfLon = -122.4194

    @Test
    fun middayInSanFrancisco_isNotNight() {
        val noon = LocalDateTime(2024, 6, 21, 12, 0, 0)
        assertFalse(SunPositionUtils.isNight(noon, sfLat, sfLon))
    }

    @Test
    fun midnightInSanFrancisco_isNight() {
        val midnight = LocalDateTime(2024, 6, 21, 0, 0, 0)
        assertTrue(SunPositionUtils.isNight(midnight, sfLat, sfLon))
    }

    @Test
    fun earlyMorning3am_isNight() {
        val earlyMorning = LocalDateTime(2024, 1, 15, 3, 0, 0)
        assertTrue(SunPositionUtils.isNight(earlyMorning, sfLat, sfLon))
    }

    @Test
    fun lateEvening11pm_isNight() {
        val lateEvening = LocalDateTime(2024, 6, 21, 23, 0, 0)
        assertTrue(SunPositionUtils.isNight(lateEvening, sfLat, sfLon))
    }

    @Test
    fun midday_winterSolstice_isNotNight() {
        val winterNoon = LocalDateTime(2024, 12, 21, 12, 0, 0)
        assertFalse(SunPositionUtils.isNight(winterNoon, sfLat, sfLon))
    }

    @Test
    fun afternoon2pm_isNotNight() {
        val afternoon = LocalDateTime(2024, 7, 4, 14, 0, 0)
        assertFalse(SunPositionUtils.isNight(afternoon, sfLat, sfLon))
    }

    @Test
    fun earlyEvening_summerSolstice_isNotNight() {
        // 8pm on June 21 in SF should still be light (sunset ~8:35pm civil twilight later)
        val evening = LocalDateTime(2024, 6, 21, 20, 0, 0)
        assertFalse(SunPositionUtils.isNight(evening, sfLat, sfLon))
    }
}
