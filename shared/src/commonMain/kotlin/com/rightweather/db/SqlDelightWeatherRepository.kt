package com.rightweather.db

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.rightweather.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SqlDelightWeatherRepository(
    private val database: RightWeatherDatabase
) : WeatherRepository {

    private val queries get() = database.weatherDataQueries

    private fun Weather_data.toDomain() = WeatherData(
        date = date,
        locationLat = locationLat,
        locationLon = locationLon,
        locationName = locationName,
        highTemp = highTemp?.toInt(),
        lowTemp = lowTemp?.toInt(),
        currentTemp = currentTemp?.toInt(),
        condition = condition,
        isActual = isActual != 0L,
        isClimateNormal = isClimateNormal != 0L,
        source = source,
        stationId = stationId,
        fetchedAt = fetchedAt
    )

    override suspend fun getWeatherForDate(date: String, lat: Double, lon: Double): WeatherData? =
        withContext(Dispatchers.Default) {
            queries.getWeatherForDate(date, lat, lon).executeAsOneOrNull()?.toDomain()
        }

    override suspend fun getWeatherForDateBySource(date: String, lat: Double, lon: Double, source: String): WeatherData? =
        withContext(Dispatchers.Default) {
            queries.getWeatherForDateBySource(date, lat, lon, source).executeAsOneOrNull()?.toDomain()
        }

    override suspend fun getWeatherRangeBySource(startDate: String, endDate: String, lat: Double, lon: Double, source: String): List<WeatherData> =
        withContext(Dispatchers.Default) {
            queries.getWeatherRangeBySource(startDate, endDate, lat, lon, source).executeAsList().map { it.toDomain() }
        }

    override fun getWeatherHistory(lat: Double, lon: Double): Flow<List<WeatherData>> =
        queries.getWeatherHistory(lat, lon)
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { list -> list.map { it.toDomain() } }

    override suspend fun getWeatherRange(startDate: String, endDate: String, lat: Double, lon: Double): List<WeatherData> =
        withContext(Dispatchers.Default) {
            queries.getWeatherRange(startDate, endDate, lat, lon).executeAsList().map { it.toDomain() }
        }

    override suspend fun insertWeather(weather: WeatherData) = withContext(Dispatchers.Default) {
        queries.insertWeather(
            date = weather.date,
            locationLat = weather.locationLat,
            locationLon = weather.locationLon,
            locationName = weather.locationName,
            highTemp = weather.highTemp?.toLong(),
            lowTemp = weather.lowTemp?.toLong(),
            currentTemp = weather.currentTemp?.toLong(),
            condition = weather.condition,
            isActual = if (weather.isActual) 1L else 0L,
            isClimateNormal = if (weather.isClimateNormal) 1L else 0L,
            source = weather.source,
            stationId = weather.stationId,
            fetchedAt = weather.fetchedAt
        )
    }

    override suspend fun insertAll(weatherList: List<WeatherData>) = withContext(Dispatchers.Default) {
        database.transaction {
            weatherList.forEach { insertWeatherSync(it) }
        }
    }

    private fun insertWeatherSync(weather: WeatherData) {
        queries.insertWeather(
            date = weather.date,
            locationLat = weather.locationLat,
            locationLon = weather.locationLon,
            locationName = weather.locationName,
            highTemp = weather.highTemp?.toLong(),
            lowTemp = weather.lowTemp?.toLong(),
            currentTemp = weather.currentTemp?.toLong(),
            condition = weather.condition,
            isActual = if (weather.isActual) 1L else 0L,
            isClimateNormal = if (weather.isClimateNormal) 1L else 0L,
            source = weather.source,
            stationId = weather.stationId,
            fetchedAt = weather.fetchedAt
        )
    }

    override suspend fun deleteOldData(cutoffTime: Long) = withContext(Dispatchers.Default) {
        queries.deleteOldData(cutoffTime)
    }

    override suspend fun getLatestWeather(): WeatherData? = withContext(Dispatchers.Default) {
        queries.getLatestWeather().executeAsOneOrNull()?.toDomain()
    }
}
