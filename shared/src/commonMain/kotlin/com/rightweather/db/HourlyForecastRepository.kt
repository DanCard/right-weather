package com.rightweather.db

import com.rightweather.model.HourlyForecast

interface HourlyForecastRepository {
    suspend fun getHourlyForecasts(startDateTime: String, endDateTime: String, lat: Double, lon: Double): List<HourlyForecast>
    suspend fun getHourlyForecastsBySource(startDateTime: String, endDateTime: String, lat: Double, lon: Double, source: String): List<HourlyForecast>
    suspend fun insertAll(forecasts: List<HourlyForecast>)
    suspend fun deleteOldForecasts(cutoffTime: Long)
}
