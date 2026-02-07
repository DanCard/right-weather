package com.rightweather.calc

import com.rightweather.logging.Logger
import com.rightweather.logging.d
import com.rightweather.model.HourlyForecast
import com.rightweather.model.WeatherSources
import kotlinx.datetime.LocalDateTime

private const val TAG = "TemperatureInterpolator"

class TemperatureInterpolator {

    companion object {
        const val INTERPOLATION_THRESHOLD = 1
    }

    private fun formatHour(dt: LocalDateTime): String {
        val y = dt.year
        val m = dt.monthNumber.toString().padStart(2, '0')
        val d = dt.dayOfMonth.toString().padStart(2, '0')
        val h = dt.hour.toString().padStart(2, '0')
        return "$y-$m-${d}T${h}:00"
    }

    fun getInterpolatedTemperature(
        hourlyForecasts: List<HourlyForecast>,
        targetTime: LocalDateTime,
        source: String? = null
    ): Float? {
        if (hourlyForecasts.isEmpty()) return null

        val sourcesInData = hourlyForecasts.map { it.source }.distinct()
        Logger.d(TAG, "getInterpolatedTemperature: source=$source, sourcesInData=$sourcesInData, totalForecasts=${hourlyForecasts.size}")

        val filteredForecasts = if (source != null) {
            val sourceName = if (source == "NWS") "NWS" else "OPEN_METEO"
            hourlyForecasts.groupBy { it.dateTime }
                .mapValues { entry ->
                    entry.value.find { it.source == sourceName }
                        ?: entry.value.find { it.source == WeatherSources.GENERIC_GAP }
                        ?: entry.value.firstOrNull()
                }
                .values.filterNotNull()
        } else {
            hourlyForecasts
        }
        Logger.d(TAG, "getInterpolatedTemperature: filteredForecasts=${filteredForecasts.size}, sources=${filteredForecasts.map { it.source }.distinct()}")

        // Find the two surrounding data points
        val targetHourStr = formatHour(targetTime)
        val nextHour = addHour(targetTime)
        val nextHourStr = formatHour(nextHour)

        val currentHourForecast = filteredForecasts.find { it.dateTime == targetHourStr }
        val nextHourForecast = filteredForecasts.find { it.dateTime == nextHourStr }

        Logger.d(TAG, "getInterpolatedTemperature: currentHour=$targetHourStr found=${currentHourForecast?.source}:${currentHourForecast?.temperature}, nextHour=$nextHourStr found=${nextHourForecast?.source}:${nextHourForecast?.temperature}")

        if (currentHourForecast != null && nextHourForecast == null) {
            return currentHourForecast.temperature
        }

        if (currentHourForecast == null && nextHourForecast != null) {
            return nextHourForecast.temperature
        }

        if (currentHourForecast == null && nextHourForecast == null) {
            return findClosestTemperature(filteredForecasts, targetTime)
        }

        val currentTemp = currentHourForecast!!.temperature
        val nextTemp = nextHourForecast!!.temperature
        val tempDiff = nextTemp - currentTemp

        if (kotlin.math.abs(tempDiff) < INTERPOLATION_THRESHOLD) {
            Logger.d(TAG, "Below threshold, returning currentTemp=$currentTemp")
            return currentTemp
        }

        val minutesIntoHour = targetTime.minute
        val factor = minutesIntoHour / 60.0f

        val interpolatedTemp = currentTemp + (tempDiff * factor)
        Logger.d(TAG, "Interpolating: time=${targetTime.hour}:${targetTime.minute}, " +
                "current=$currentTemp@$targetHourStr, next=$nextTemp@$nextHourStr, " +
                "factor=$factor, result=$interpolatedTemp")
        return interpolatedTemp
    }

    private fun findClosestTemperature(
        hourlyForecasts: List<HourlyForecast>,
        targetTime: LocalDateTime
    ): Float? {
        if (hourlyForecasts.isEmpty()) return null

        val targetMinutes = targetTime.hour * 60 + targetTime.minute

        return hourlyForecasts.minByOrNull { forecast ->
            val parts = forecast.dateTime.split("T")
            if (parts.size == 2) {
                val timeParts = parts[1].split(":")
                val forecastMinutes = (timeParts[0].toIntOrNull() ?: 0) * 60 + (timeParts.getOrNull(1)?.toIntOrNull() ?: 0)
                kotlin.math.abs(targetMinutes - forecastMinutes)
            } else {
                Int.MAX_VALUE
            }
        }?.temperature
    }

    fun getUpdatesPerHour(tempDifference: Int): Int {
        val absDiff = kotlin.math.abs(tempDifference)
        return when {
            absDiff >= 6 -> 4
            absDiff >= 4 -> 3
            absDiff >= 2 -> 2
            else -> 1
        }
    }

    fun getNextUpdateTime(currentTime: LocalDateTime, tempDifference: Int): LocalDateTime {
        val updatesPerHour = getUpdatesPerHour(tempDifference)
        val intervalMinutes = 60 / updatesPerHour

        val currentMinute = currentTime.minute
        val nextUpdateMinute = ((currentMinute / intervalMinutes) + 1) * intervalMinutes

        return if (nextUpdateMinute >= 60) {
            addHour(truncateToHour(currentTime))
        } else {
            val truncated = truncateToHour(currentTime)
            LocalDateTime(
                truncated.year, truncated.monthNumber, truncated.dayOfMonth,
                truncated.hour, nextUpdateMinute, 0
            )
        }
    }

    private fun truncateToHour(dt: LocalDateTime): LocalDateTime =
        LocalDateTime(dt.year, dt.monthNumber, dt.dayOfMonth, dt.hour, 0, 0)

    private fun addHour(dt: LocalDateTime): LocalDateTime {
        var hour = dt.hour + 1
        var day = dt.dayOfMonth
        var month = dt.monthNumber
        var year = dt.year
        if (hour >= 24) {
            hour = 0
            day++
            val daysInMonth = daysInMonth(year, month)
            if (day > daysInMonth) {
                day = 1
                month++
                if (month > 12) {
                    month = 1
                    year++
                }
            }
        }
        return LocalDateTime(year, month, day, hour, dt.minute, dt.second)
    }

    private fun daysInMonth(year: Int, month: Int): Int {
        return when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
            else -> 30
        }
    }
}
