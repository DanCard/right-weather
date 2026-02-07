package com.rightweather.db

import com.rightweather.model.ForecastSnapshot
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ForecastSnapshotRepositoryTest {

    private fun createRepo(): SqlDelightForecastSnapshotRepository {
        return SqlDelightForecastSnapshotRepository(createTestDatabase())
    }

    private fun snapshot(
        targetDate: String = "2024-01-16",
        forecastDate: String = "2024-01-15",
        source: String = "NWS",
        high: Int? = 65,
        low: Int? = 45,
        fetchedAt: Long = 1000L
    ) = ForecastSnapshot(
        targetDate = targetDate,
        forecastDate = forecastDate,
        locationLat = 37.77,
        locationLon = -122.42,
        highTemp = high,
        lowTemp = low,
        condition = "Clear",
        source = source,
        fetchedAt = fetchedAt
    )

    @Test
    fun insertAndRetrieve() = runTest {
        val repo = createRepo()
        repo.insertSnapshot(snapshot())

        val result = repo.getForecastForDate("2024-01-16", 37.77, -122.42)
        assertNotNull(result)
        assertEquals("2024-01-16", result.targetDate)
        assertEquals("2024-01-15", result.forecastDate)
        assertEquals(65, result.highTemp)
    }

    @Test
    fun getSpecificForecast() = runTest {
        val repo = createRepo()
        repo.insertSnapshot(snapshot(forecastDate = "2024-01-14"))
        repo.insertSnapshot(snapshot(forecastDate = "2024-01-15"))

        val result = repo.getSpecificForecast("2024-01-16", "2024-01-14", 37.77, -122.42)
        assertNotNull(result)
        assertEquals("2024-01-14", result.forecastDate)
    }

    @Test
    fun getForecastForDateBySource() = runTest {
        val repo = createRepo()
        repo.insertSnapshot(snapshot(source = "NWS", high = 65))
        repo.insertSnapshot(snapshot(source = "OPEN_METEO", high = 67))

        val nws = repo.getForecastForDateBySource("2024-01-16", "2024-01-15", 37.77, -122.42, "NWS")
        assertNotNull(nws)
        assertEquals(65, nws.highTemp)
    }

    @Test
    fun getForecastsInRange() = runTest {
        val repo = createRepo()
        repo.insertSnapshot(snapshot(targetDate = "2024-01-14"))
        repo.insertSnapshot(snapshot(targetDate = "2024-01-15"))
        repo.insertSnapshot(snapshot(targetDate = "2024-01-16"))
        repo.insertSnapshot(snapshot(targetDate = "2024-01-17"))

        val range = repo.getForecastsInRange("2024-01-14", "2024-01-16", 37.77, -122.42)
        assertEquals(3, range.size)
    }

    @Test
    fun getForecastEvolution_orderedByForecastDate() = runTest {
        val repo = createRepo()
        repo.insertSnapshot(snapshot(forecastDate = "2024-01-13", fetchedAt = 100))
        repo.insertSnapshot(snapshot(forecastDate = "2024-01-14", fetchedAt = 200))
        repo.insertSnapshot(snapshot(forecastDate = "2024-01-15", fetchedAt = 300))

        val evolution = repo.getForecastEvolution("2024-01-16", 37.77, -122.42)
        assertEquals(3, evolution.size)
        assertEquals("2024-01-13", evolution[0].forecastDate)
        assertEquals("2024-01-14", evolution[1].forecastDate)
        assertEquals("2024-01-15", evolution[2].forecastDate)
    }

    @Test
    fun deleteOldSnapshots() = runTest {
        val repo = createRepo()
        repo.insertSnapshot(snapshot(fetchedAt = 100))
        repo.insertSnapshot(snapshot(targetDate = "2024-01-17", fetchedAt = 200))

        repo.deleteOldSnapshots(150)

        assertNull(repo.getForecastForDate("2024-01-16", 37.77, -122.42))
        assertNotNull(repo.getForecastForDate("2024-01-17", 37.77, -122.42))
    }

    @Test
    fun insertAll_insertsBatch() = runTest {
        val repo = createRepo()
        repo.insertAll(listOf(
            snapshot(targetDate = "2024-01-14"),
            snapshot(targetDate = "2024-01-15"),
            snapshot(targetDate = "2024-01-16")
        ))

        val range = repo.getForecastsInRange("2024-01-14", "2024-01-16", 37.77, -122.42)
        assertEquals(3, range.size)
    }
}
