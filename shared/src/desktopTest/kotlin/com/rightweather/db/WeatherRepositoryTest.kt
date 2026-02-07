package com.rightweather.db

import com.rightweather.model.WeatherData
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeatherRepositoryTest {

    private fun createRepo(): SqlDelightWeatherRepository {
        return SqlDelightWeatherRepository(createTestDatabase())
    }

    private fun weather(
        date: String = "2024-01-15",
        source: String = "NWS",
        high: Int? = 65,
        low: Int? = 45,
        isActual: Boolean = false
    ) = WeatherData(
        date = date,
        locationLat = 37.77,
        locationLon = -122.42,
        locationName = "San Francisco",
        highTemp = high,
        lowTemp = low,
        currentTemp = 55,
        condition = "Clear",
        isActual = isActual,
        source = source,
        fetchedAt = 1000L
    )

    @Test
    fun insertAndRetrieve() = runTest {
        val repo = createRepo()
        val data = weather()
        repo.insertWeather(data)

        val result = repo.getWeatherForDate("2024-01-15", 37.77, -122.42)
        assertNotNull(result)
        assertEquals("2024-01-15", result.date)
        assertEquals(65, result.highTemp)
        assertEquals(45, result.lowTemp)
        assertEquals("NWS", result.source)
    }

    @Test
    fun getWeatherForDate_noMatch_returnsNull() = runTest {
        val repo = createRepo()
        val result = repo.getWeatherForDate("2024-01-15", 37.77, -122.42)
        assertNull(result)
    }

    @Test
    fun getWeatherForDateBySource() = runTest {
        val repo = createRepo()
        repo.insertWeather(weather(source = "NWS", high = 65))
        repo.insertWeather(weather(source = "OPEN_METEO", high = 67))

        val nws = repo.getWeatherForDateBySource("2024-01-15", 37.77, -122.42, "NWS")
        assertNotNull(nws)
        assertEquals(65, nws.highTemp)

        val om = repo.getWeatherForDateBySource("2024-01-15", 37.77, -122.42, "OPEN_METEO")
        assertNotNull(om)
        assertEquals(67, om.highTemp)
    }

    @Test
    fun getWeatherRange() = runTest {
        val repo = createRepo()
        repo.insertWeather(weather(date = "2024-01-14"))
        repo.insertWeather(weather(date = "2024-01-15"))
        repo.insertWeather(weather(date = "2024-01-16"))
        repo.insertWeather(weather(date = "2024-01-17"))

        val range = repo.getWeatherRange("2024-01-14", "2024-01-16", 37.77, -122.42)
        assertEquals(3, range.size)
        assertEquals("2024-01-14", range[0].date)
        assertEquals("2024-01-16", range[2].date)
    }

    @Test
    fun insertAll_insertsMultiple() = runTest {
        val repo = createRepo()
        val list = listOf(
            weather(date = "2024-01-14", source = "NWS"),
            weather(date = "2024-01-15", source = "NWS"),
            weather(date = "2024-01-16", source = "NWS")
        )
        repo.insertAll(list)

        val range = repo.getWeatherRange("2024-01-14", "2024-01-16", 37.77, -122.42)
        assertEquals(3, range.size)
    }

    @Test
    fun deleteOldData_removesStaleEntries() = runTest {
        val repo = createRepo()
        repo.insertWeather(weather(date = "2024-01-14").copy(fetchedAt = 100))
        repo.insertWeather(weather(date = "2024-01-15").copy(fetchedAt = 200))

        repo.deleteOldData(150)

        assertNull(repo.getWeatherForDate("2024-01-14", 37.77, -122.42))
        assertNotNull(repo.getWeatherForDate("2024-01-15", 37.77, -122.42))
    }

    @Test
    fun getLatestWeather_returnsMostRecent() = runTest {
        val repo = createRepo()
        repo.insertWeather(weather(date = "2024-01-14").copy(fetchedAt = 100))
        repo.insertWeather(weather(date = "2024-01-15", source = "OPEN_METEO").copy(fetchedAt = 200))

        val latest = repo.getLatestWeather()
        assertNotNull(latest)
        assertEquals("2024-01-15", latest.date)
    }

    @Test
    fun locationMatching_nearbyLocation_found() = runTest {
        val repo = createRepo()
        repo.insertWeather(weather())

        // Slightly different coords, within 0.1 tolerance
        val result = repo.getWeatherForDate("2024-01-15", 37.78, -122.43)
        assertNotNull(result)
    }

    @Test
    fun locationMatching_farLocation_notFound() = runTest {
        val repo = createRepo()
        repo.insertWeather(weather())

        // Way outside 0.1 tolerance
        val result = repo.getWeatherForDate("2024-01-15", 40.0, -120.0)
        assertNull(result)
    }

    @Test
    fun booleanMapping_isActual() = runTest {
        val repo = createRepo()
        repo.insertWeather(weather(isActual = true))

        val result = repo.getWeatherForDate("2024-01-15", 37.77, -122.42)
        assertNotNull(result)
        assertTrue(result.isActual)
    }
}
