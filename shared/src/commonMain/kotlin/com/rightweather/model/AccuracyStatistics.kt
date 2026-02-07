package com.rightweather.model

data class AccuracyStatistics(
    val source: String,
    val avgHighError: Double,
    val avgLowError: Double,
    val highBias: Double,
    val lowBias: Double,
    val avgError: Double,
    val maxError: Int,
    val percentWithin3Degrees: Double,
    val accuracyScore: Double,
    val totalForecasts: Int,
    val periodDays: Int
)

data class ComparisonStatistics(
    val nwsStats: AccuracyStatistics?,
    val meteoStats: AccuracyStatistics?,
    val periodStart: String,
    val periodEnd: String
)

data class DailyAccuracy(
    val date: String,
    val actualHigh: Int,
    val actualLow: Int,
    val forecastHigh: Int,
    val forecastLow: Int,
    val source: String,
    val highError: Int,
    val lowError: Int
)
