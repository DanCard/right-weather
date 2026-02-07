package com.rightweather.model

data class HourlyForecast(
    val dateTime: String,
    val locationLat: Double,
    val locationLon: Double,
    val temperature: Float,
    val condition: String,
    val source: String,
    val fetchedAt: Long
)
