package com.rightweather.calc

import com.rightweather.model.HourlyForecast
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TemperatureInterpolatorTest {

    private val interpolator = TemperatureInterpolator()

    private fun forecast(dateTime: String, temp: Float, source: String = "NWS") = HourlyForecast(
        dateTime = dateTime,
        locationLat = 37.0,
        locationLon = -122.0,
        temperature = temp,
        condition = "Clear",
        source = source,
        fetchedAt = 1000L
    )

    @Test
    fun emptyList_returnsNull() {
        val result = interpolator.getInterpolatedTemperature(
            emptyList(),
            LocalDateTime(2024, 1, 15, 14, 30, 0)
        )
        assertNull(result)
    }

    @Test
    fun exactHourMatch_returnsThatTemperature() {
        val forecasts = listOf(forecast("2024-01-15T14:00", 65f))
        val result = interpolator.getInterpolatedTemperature(
            forecasts,
            LocalDateTime(2024, 1, 15, 14, 0, 0)
        )
        assertNotNull(result)
        assertEquals(65f, result)
    }

    @Test
    fun halfwayBetweenHours_interpolatesLinearly() {
        val forecasts = listOf(
            forecast("2024-01-15T14:00", 60f),
            forecast("2024-01-15T15:00", 70f)
        )
        val result = interpolator.getInterpolatedTemperature(
            forecasts,
            LocalDateTime(2024, 1, 15, 14, 30, 0)
        )
        assertNotNull(result)
        assertEquals(65f, result)
    }

    @Test
    fun quarterHour_interpolates25Percent() {
        val forecasts = listOf(
            forecast("2024-01-15T14:00", 60f),
            forecast("2024-01-15T15:00", 80f)
        )
        val result = interpolator.getInterpolatedTemperature(
            forecasts,
            LocalDateTime(2024, 1, 15, 14, 15, 0)
        )
        assertNotNull(result)
        assertEquals(65f, result)
    }

    @Test
    fun belowThreshold_returnsCurrentHour() {
        // Difference is 0.5, below INTERPOLATION_THRESHOLD of 1
        val forecasts = listOf(
            forecast("2024-01-15T14:00", 65.0f),
            forecast("2024-01-15T15:00", 65.5f)
        )
        val result = interpolator.getInterpolatedTemperature(
            forecasts,
            LocalDateTime(2024, 1, 15, 14, 30, 0)
        )
        assertNotNull(result)
        assertEquals(65.0f, result)
    }

    @Test
    fun onlyNextHour_returnsNextHour() {
        val forecasts = listOf(forecast("2024-01-15T15:00", 70f))
        val result = interpolator.getInterpolatedTemperature(
            forecasts,
            LocalDateTime(2024, 1, 15, 14, 30, 0)
        )
        assertNotNull(result)
        assertEquals(70f, result)
    }

    @Test
    fun sourceFiltering_prefersRequestedSource() {
        val forecasts = listOf(
            forecast("2024-01-15T14:00", 60f, "NWS"),
            forecast("2024-01-15T14:00", 65f, "OPEN_METEO"),
            forecast("2024-01-15T15:00", 70f, "NWS"),
            forecast("2024-01-15T15:00", 75f, "OPEN_METEO")
        )
        val nwsResult = interpolator.getInterpolatedTemperature(
            forecasts,
            LocalDateTime(2024, 1, 15, 14, 30, 0),
            source = "NWS"
        )
        assertNotNull(nwsResult)
        assertEquals(65f, nwsResult) // halfway between 60 and 70
    }

    // getUpdatesPerHour tests

    @Test
    fun updatesPerHour_smallDiff_returns1() {
        assertEquals(1, interpolator.getUpdatesPerHour(1))
        assertEquals(1, interpolator.getUpdatesPerHour(0))
    }

    @Test
    fun updatesPerHour_mediumDiff_returns2() {
        assertEquals(2, interpolator.getUpdatesPerHour(2))
        assertEquals(2, interpolator.getUpdatesPerHour(3))
    }

    @Test
    fun updatesPerHour_largeDiff_returns3() {
        assertEquals(3, interpolator.getUpdatesPerHour(4))
        assertEquals(3, interpolator.getUpdatesPerHour(5))
    }

    @Test
    fun updatesPerHour_veryLargeDiff_returns4() {
        assertEquals(4, interpolator.getUpdatesPerHour(6))
        assertEquals(4, interpolator.getUpdatesPerHour(10))
    }

    @Test
    fun updatesPerHour_negativeDiff_usesAbsoluteValue() {
        assertEquals(4, interpolator.getUpdatesPerHour(-6))
        assertEquals(2, interpolator.getUpdatesPerHour(-2))
    }

    // getNextUpdateTime tests

    @Test
    fun nextUpdateTime_hourlyUpdates_returnsNextHour() {
        val current = LocalDateTime(2024, 1, 15, 14, 20, 0)
        val next = interpolator.getNextUpdateTime(current, 1)
        assertEquals(LocalDateTime(2024, 1, 15, 15, 0, 0), next)
    }

    @Test
    fun nextUpdateTime_30minUpdates_returnsNext30() {
        val current = LocalDateTime(2024, 1, 15, 14, 10, 0)
        val next = interpolator.getNextUpdateTime(current, 2)
        assertEquals(LocalDateTime(2024, 1, 15, 14, 30, 0), next)
    }

    @Test
    fun nextUpdateTime_15minUpdates_returnsNext15() {
        val current = LocalDateTime(2024, 1, 15, 14, 5, 0)
        val next = interpolator.getNextUpdateTime(current, 7)
        assertEquals(LocalDateTime(2024, 1, 15, 14, 15, 0), next)
    }

    @Test
    fun nextUpdateTime_pastLastInterval_returnsNextHour() {
        val current = LocalDateTime(2024, 1, 15, 14, 50, 0)
        val next = interpolator.getNextUpdateTime(current, 2)
        assertEquals(LocalDateTime(2024, 1, 15, 15, 0, 0), next)
    }
}
