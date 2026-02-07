package com.rightweather.model

import com.rightweather.platform.currentTimeMillis

data class WeatherData(
    val date: String,
    val locationLat: Double,
    val locationLon: Double,
    val locationName: String,
    val highTemp: Int?,
    val lowTemp: Int?,
    val currentTemp: Int?,
    val condition: String,
    val isActual: Boolean,
    val isClimateNormal: Boolean = false,
    val source: String = "Unknown",
    val stationId: String? = null,
    val fetchedAt: Long = currentTimeMillis()
)
