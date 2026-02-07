package com.rightweather.db

import com.rightweather.model.HourlyForecast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SqlDelightHourlyForecastRepository(
    private val database: RightWeatherDatabase
) : HourlyForecastRepository {

    private val queries get() = database.hourlyForecastQueries

    private fun Hourly_forecasts.toDomain() = HourlyForecast(
        dateTime = dateTime,
        locationLat = locationLat,
        locationLon = locationLon,
        temperature = temperature.toFloat(),
        condition = condition,
        source = source,
        fetchedAt = fetchedAt
    )

    override suspend fun getHourlyForecasts(startDateTime: String, endDateTime: String, lat: Double, lon: Double): List<HourlyForecast> =
        withContext(Dispatchers.Default) {
            queries.getHourlyForecasts(lat, lon, startDateTime, endDateTime).executeAsList().map { it.toDomain() }
        }

    override suspend fun getHourlyForecastsBySource(startDateTime: String, endDateTime: String, lat: Double, lon: Double, source: String): List<HourlyForecast> =
        withContext(Dispatchers.Default) {
            queries.getHourlyForecastsBySource(lat, lon, startDateTime, endDateTime, source).executeAsList().map { it.toDomain() }
        }

    override suspend fun insertAll(forecasts: List<HourlyForecast>) = withContext(Dispatchers.Default) {
        database.transaction {
            forecasts.forEach { forecast ->
                queries.insertHourlyForecast(
                    dateTime = forecast.dateTime,
                    locationLat = forecast.locationLat,
                    locationLon = forecast.locationLon,
                    temperature = forecast.temperature.toDouble(),
                    condition = forecast.condition,
                    source = forecast.source,
                    fetchedAt = forecast.fetchedAt
                )
            }
        }
    }

    override suspend fun deleteOldForecasts(cutoffTime: Long) = withContext(Dispatchers.Default) {
        queries.deleteOldForecasts(cutoffTime)
    }
}
