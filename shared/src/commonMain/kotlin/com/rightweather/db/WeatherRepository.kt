package com.rightweather.db

import com.rightweather.model.WeatherData
import kotlinx.coroutines.flow.Flow

interface WeatherRepository {
    suspend fun getWeatherForDate(date: String, lat: Double, lon: Double): WeatherData?
    suspend fun getWeatherForDateBySource(date: String, lat: Double, lon: Double, source: String): WeatherData?
    suspend fun getWeatherRangeBySource(startDate: String, endDate: String, lat: Double, lon: Double, source: String): List<WeatherData>
    fun getWeatherHistory(lat: Double, lon: Double): Flow<List<WeatherData>>
    suspend fun getWeatherRange(startDate: String, endDate: String, lat: Double, lon: Double): List<WeatherData>
    suspend fun insertWeather(weather: WeatherData)
    suspend fun insertAll(weatherList: List<WeatherData>)
    suspend fun deleteOldData(cutoffTime: Long)
    suspend fun getLatestWeather(): WeatherData?
}
