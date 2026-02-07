package com.rightweather.calc

import com.rightweather.db.ForecastSnapshotRepository
import com.rightweather.db.WeatherRepository
import com.rightweather.model.AccuracyStatistics
import com.rightweather.model.ComparisonStatistics
import com.rightweather.model.DailyAccuracy
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlin.math.abs

class AccuracyCalculator(
    private val weatherRepository: WeatherRepository,
    private val forecastSnapshotRepository: ForecastSnapshotRepository
) {

    companion object {
        private const val PERFECT_THRESHOLD = 1.0
        private const val EXCELLENT_THRESHOLD = 2.0
        private const val GOOD_THRESHOLD = 3.0
        private const val FAIR_THRESHOLD = 4.0
    }

    suspend fun calculateAccuracy(
        source: String,
        lat: Double,
        lon: Double,
        days: Int = 30
    ): AccuracyStatistics? {
        val dailyAccuracies = getDailyAccuracyBreakdown(source, lat, lon, days)

        if (dailyAccuracies.isEmpty()) {
            return null
        }

        val totalHighError = dailyAccuracies.sumOf { abs(it.highError) }
        val totalLowError = dailyAccuracies.sumOf { abs(it.lowError) }
        val avgHighError = totalHighError.toDouble() / dailyAccuracies.size
        val avgLowError = totalLowError.toDouble() / dailyAccuracies.size
        val avgError = (avgHighError + avgLowError) / 2

        val highBias = dailyAccuracies.sumOf { it.highError }.toDouble() / dailyAccuracies.size
        val lowBias = dailyAccuracies.sumOf { it.lowError }.toDouble() / dailyAccuracies.size

        val maxError = dailyAccuracies.maxOf { maxOf(abs(it.highError), abs(it.lowError)) }

        val within3Degrees = dailyAccuracies.count {
            abs(it.highError) <= 3 && abs(it.lowError) <= 3
        }
        val percentWithin3 = (within3Degrees.toDouble() / dailyAccuracies.size) * 100

        val score = calculateScore(avgError)

        return AccuracyStatistics(
            source = source,
            avgHighError = avgHighError,
            avgLowError = avgLowError,
            highBias = highBias,
            lowBias = lowBias,
            avgError = avgError,
            maxError = maxError,
            percentWithin3Degrees = percentWithin3,
            accuracyScore = score,
            totalForecasts = dailyAccuracies.size,
            periodDays = days
        )
    }

    suspend fun calculateComparison(
        lat: Double,
        lon: Double,
        days: Int = 30
    ): ComparisonStatistics {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val endDate = today.minus(1, DateTimeUnit.DAY)
        val startDate = endDate.minus(days.toLong() - 1, DateTimeUnit.DAY)

        val nwsStats = calculateAccuracy("NWS", lat, lon, days)
        val meteoStats = calculateAccuracy("Open-Meteo", lat, lon, days)

        return ComparisonStatistics(
            nwsStats = nwsStats,
            meteoStats = meteoStats,
            periodStart = startDate.toString(),
            periodEnd = endDate.toString()
        )
    }

    suspend fun getDailyAccuracyBreakdown(
        source: String,
        lat: Double,
        lon: Double,
        days: Int = 30
    ): List<DailyAccuracy> {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val endDate = today.minus(1, DateTimeUnit.DAY)
        val startDate = endDate.minus(days.toLong() - 1, DateTimeUnit.DAY)

        val startDateStr = startDate.toString()
        val endDateStr = endDate.toString()

        val actualWeather = weatherRepository.getWeatherRange(startDateStr, endDateStr, lat, lon)
            .filter { it.isActual }

        val forecasts = forecastSnapshotRepository.getForecastsInRange(startDateStr, endDateStr, lat, lon)

        val dailyAccuracies = mutableListOf<DailyAccuracy>()

        for (actual in actualWeather) {
            val targetDate = LocalDate.parse(actual.date)
            val forecastDate = targetDate.minus(1, DateTimeUnit.DAY)
            val forecastDateStr = forecastDate.toString()

            val forecast = forecasts
                .filter {
                    it.targetDate == actual.date &&
                    it.forecastDate == forecastDateStr &&
                    it.source == mapSourceName(source)
                }
                .maxByOrNull { it.fetchedAt }

            if (forecast != null) {
                val aHigh = actual.highTemp
                val aLow = actual.lowTemp
                val fHigh = forecast.highTemp
                val fLow = forecast.lowTemp

                if (aHigh != null && aLow != null && fHigh != null && fLow != null) {
                    val highError = aHigh - fHigh
                    val lowError = aLow - fLow

                    dailyAccuracies.add(
                        DailyAccuracy(
                            date = actual.date,
                            actualHigh = aHigh,
                            actualLow = aLow,
                            forecastHigh = fHigh,
                            forecastLow = fLow,
                            source = source,
                            highError = highError,
                            lowError = lowError
                        )
                    )
                }
            }
        }

        return dailyAccuracies.sortedBy { it.date }
    }

    private fun calculateScore(avgError: Double): Double {
        return when {
            avgError <= PERFECT_THRESHOLD -> 5.0
            avgError <= EXCELLENT_THRESHOLD -> 5.0 - ((avgError - PERFECT_THRESHOLD) * 0.5)
            avgError <= GOOD_THRESHOLD -> 4.5 - ((avgError - EXCELLENT_THRESHOLD) * 0.5)
            avgError <= FAIR_THRESHOLD -> 4.0 - ((avgError - GOOD_THRESHOLD) * 0.5)
            else -> maxOf(0.0, 3.5 - ((avgError - FAIR_THRESHOLD) * 0.5))
        }
    }

    private fun mapSourceName(source: String): String {
        return when (source) {
            "NWS" -> "NWS"
            "Open-Meteo" -> "OPEN_METEO"
            else -> source
        }
    }
}
