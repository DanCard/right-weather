package com.rightweather.db

import com.rightweather.model.ForecastSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SqlDelightForecastSnapshotRepository(
    private val database: RightWeatherDatabase
) : ForecastSnapshotRepository {

    private val queries get() = database.forecastSnapshotQueries

    private fun Forecast_snapshots.toDomain() = ForecastSnapshot(
        targetDate = targetDate,
        forecastDate = forecastDate,
        locationLat = locationLat,
        locationLon = locationLon,
        highTemp = highTemp?.toInt(),
        lowTemp = lowTemp?.toInt(),
        condition = condition,
        source = source,
        fetchedAt = fetchedAt
    )

    override suspend fun getForecastForDate(targetDate: String, lat: Double, lon: Double): ForecastSnapshot? =
        withContext(Dispatchers.Default) {
            queries.getForecastForDate(targetDate, lat, lon).executeAsOneOrNull()?.toDomain()
        }

    override suspend fun getSpecificForecast(targetDate: String, forecastDate: String, lat: Double, lon: Double): ForecastSnapshot? =
        withContext(Dispatchers.Default) {
            queries.getSpecificForecast(targetDate, forecastDate, lat, lon).executeAsOneOrNull()?.toDomain()
        }

    override suspend fun getForecastForDateBySource(targetDate: String, forecastDate: String, lat: Double, lon: Double, source: String): ForecastSnapshot? =
        withContext(Dispatchers.Default) {
            queries.getForecastForDateBySource(targetDate, forecastDate, lat, lon, source).executeAsOneOrNull()?.toDomain()
        }

    override suspend fun getForecastsInRange(startDate: String, endDate: String, lat: Double, lon: Double): List<ForecastSnapshot> =
        withContext(Dispatchers.Default) {
            queries.getForecastsInRange(lat, lon, startDate, endDate).executeAsList().map { it.toDomain() }
        }

    override suspend fun insertSnapshot(snapshot: ForecastSnapshot) = withContext(Dispatchers.Default) {
        queries.insertSnapshot(
            targetDate = snapshot.targetDate,
            forecastDate = snapshot.forecastDate,
            locationLat = snapshot.locationLat,
            locationLon = snapshot.locationLon,
            highTemp = snapshot.highTemp?.toLong(),
            lowTemp = snapshot.lowTemp?.toLong(),
            condition = snapshot.condition,
            source = snapshot.source,
            fetchedAt = snapshot.fetchedAt
        )
    }

    override suspend fun insertAll(snapshots: List<ForecastSnapshot>) = withContext(Dispatchers.Default) {
        database.transaction {
            snapshots.forEach { snapshot ->
                queries.insertSnapshot(
                    targetDate = snapshot.targetDate,
                    forecastDate = snapshot.forecastDate,
                    locationLat = snapshot.locationLat,
                    locationLon = snapshot.locationLon,
                    highTemp = snapshot.highTemp?.toLong(),
                    lowTemp = snapshot.lowTemp?.toLong(),
                    condition = snapshot.condition,
                    source = snapshot.source,
                    fetchedAt = snapshot.fetchedAt
                )
            }
        }
    }

    override suspend fun deleteOldSnapshots(cutoffTime: Long) = withContext(Dispatchers.Default) {
        queries.deleteOldSnapshots(cutoffTime)
    }

    override suspend fun getForecastEvolution(targetDate: String, lat: Double, lon: Double): List<ForecastSnapshot> =
        withContext(Dispatchers.Default) {
            queries.getForecastEvolution(targetDate, lat, lon).executeAsList().map { it.toDomain() }
        }
}
