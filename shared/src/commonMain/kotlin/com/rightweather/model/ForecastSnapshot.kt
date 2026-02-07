package com.rightweather.model

import com.rightweather.platform.currentTimeMillis

data class ForecastSnapshot(
    val targetDate: String,
    val forecastDate: String,
    val locationLat: Double,
    val locationLon: Double,
    val highTemp: Int?,
    val lowTemp: Int?,
    val condition: String,
    val source: String,
    val fetchedAt: Long = currentTimeMillis()
)
