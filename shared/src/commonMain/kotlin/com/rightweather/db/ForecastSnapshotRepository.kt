package com.rightweather.db

import com.rightweather.model.ForecastSnapshot

interface ForecastSnapshotRepository {
    suspend fun getForecastForDate(targetDate: String, lat: Double, lon: Double): ForecastSnapshot?
    suspend fun getSpecificForecast(targetDate: String, forecastDate: String, lat: Double, lon: Double): ForecastSnapshot?
    suspend fun getForecastForDateBySource(targetDate: String, forecastDate: String, lat: Double, lon: Double, source: String): ForecastSnapshot?
    suspend fun getForecastsInRange(startDate: String, endDate: String, lat: Double, lon: Double): List<ForecastSnapshot>
    suspend fun insertSnapshot(snapshot: ForecastSnapshot)
    suspend fun insertAll(snapshots: List<ForecastSnapshot>)
    suspend fun deleteOldSnapshots(cutoffTime: Long)
    suspend fun getForecastEvolution(targetDate: String, lat: Double, lon: Double): List<ForecastSnapshot>
}
