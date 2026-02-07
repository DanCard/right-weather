package com.rightweather.db

import com.rightweather.model.HourlyForecast
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HourlyForecastRepositoryTest {

    private fun createRepo(): SqlDelightHourlyForecastRepository {
        return SqlDelightHourlyForecastRepository(createTestDatabase())
    }

    private fun hourly(
        dateTime: String = "2024-01-15T14:00",
        temp: Float = 65f,
        source: String = "NWS"
    ) = HourlyForecast(
        dateTime = dateTime,
        locationLat = 37.77,
        locationLon = -122.42,
        temperature = temp,
        condition = "Clear",
        source = source,
        fetchedAt = 1000L
    )

    @Test
    fun insertAllAndRetrieve() = runTest {
        val repo = createRepo()
        repo.insertAll(listOf(
            hourly("2024-01-15T12:00", 60f),
            hourly("2024-01-15T13:00", 63f),
            hourly("2024-01-15T14:00", 65f),
            hourly("2024-01-15T15:00", 64f)
        ))

        val results = repo.getHourlyForecasts(
            "2024-01-15T12:00", "2024-01-15T15:00",
            37.77, -122.42
        )
        assertEquals(4, results.size)
        assertEquals(60f, results[0].temperature)
        assertEquals(65f, results[2].temperature)
    }

    @Test
    fun getHourlyForecasts_filtersByTimeRange() = runTest {
        val repo = createRepo()
        repo.insertAll(listOf(
            hourly("2024-01-15T10:00", 55f),
            hourly("2024-01-15T12:00", 60f),
            hourly("2024-01-15T14:00", 65f),
            hourly("2024-01-15T16:00", 63f)
        ))

        val results = repo.getHourlyForecasts(
            "2024-01-15T11:00", "2024-01-15T15:00",
            37.77, -122.42
        )
        assertEquals(2, results.size) // 12:00 and 14:00
    }

    @Test
    fun getHourlyForecastsBySource() = runTest {
        val repo = createRepo()
        repo.insertAll(listOf(
            hourly("2024-01-15T14:00", 65f, "NWS"),
            hourly("2024-01-15T14:00", 67f, "OPEN_METEO"),
            hourly("2024-01-15T15:00", 64f, "NWS"),
            hourly("2024-01-15T15:00", 66f, "OPEN_METEO")
        ))

        val nws = repo.getHourlyForecastsBySource(
            "2024-01-15T14:00", "2024-01-15T15:00",
            37.77, -122.42, "NWS"
        )
        assertEquals(2, nws.size)
        assertTrue(nws.all { it.source == "NWS" })

        val om = repo.getHourlyForecastsBySource(
            "2024-01-15T14:00", "2024-01-15T15:00",
            37.77, -122.42, "OPEN_METEO"
        )
        assertEquals(2, om.size)
        assertTrue(om.all { it.source == "OPEN_METEO" })
    }

    @Test
    fun deleteOldForecasts() = runTest {
        val repo = createRepo()
        repo.insertAll(listOf(
            hourly("2024-01-15T14:00").copy(fetchedAt = 100),
            hourly("2024-01-15T15:00").copy(fetchedAt = 200)
        ))

        repo.deleteOldForecasts(150)

        val results = repo.getHourlyForecasts(
            "2024-01-15T14:00", "2024-01-15T15:00",
            37.77, -122.42
        )
        assertEquals(1, results.size)
        assertEquals("2024-01-15T15:00", results[0].dateTime)
    }

    @Test
    fun temperatureRoundTrip_floatPrecision() = runTest {
        val repo = createRepo()
        repo.insertAll(listOf(hourly(temp = 72.5f)))

        val results = repo.getHourlyForecasts(
            "2024-01-15T14:00", "2024-01-15T14:00",
            37.77, -122.42
        )
        assertEquals(1, results.size)
        assertEquals(72.5f, results[0].temperature)
    }
}
