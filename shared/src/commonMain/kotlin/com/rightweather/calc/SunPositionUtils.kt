package com.rightweather.calc

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant
import kotlinx.datetime.offsetAt
import kotlin.math.*

private fun Double.toRadians(): Double = this * PI / 180.0
private fun Double.toDegrees(): Double = this * 180.0 / PI

object SunPositionUtils {

    fun isNight(dateTime: LocalDateTime, lat: Double, lon: Double): Boolean {
        val sunriseTime = calculateSunriseSunset(dateTime, lat, lon, true)
        val sunsetTime = calculateSunriseSunset(dateTime, lat, lon, false)

        val hour = dateTime.hour + dateTime.minute / 60.0

        return hour < sunriseTime || hour > sunsetTime
    }

    private fun calculateSunriseSunset(dateTime: LocalDateTime, lat: Double, lon: Double, isSunrise: Boolean): Double {
        val dayOfYear = dayOfYear(dateTime)

        val zenith = 96.0

        val n = dayOfYear.toDouble()

        val lngHour = lon / 15.0
        val t = if (isSunrise) {
            n + ((6.0 - lngHour) / 24.0)
        } else {
            n + ((18.0 - lngHour) / 24.0)
        }

        val m = (0.9856 * t) - 3.2891

        var l = m + (1.916 * sin(m.toRadians())) + (0.020 * sin((2 * m).toRadians())) + 282.634
        l %= 360.0
        if (l < 0) l += 360.0

        var ra = atan(0.91764 * tan(l.toRadians())).toDegrees()
        ra %= 360.0
        if (ra < 0) ra += 360.0

        val lQuadrant = floor(l / 90.0) * 90.0
        val raQuadrant = floor(ra / 90.0) * 90.0
        ra += (lQuadrant - raQuadrant)

        ra /= 15.0

        val sinDec = 0.39782 * sin(l.toRadians())
        val cosDec = cos(asin(sinDec))

        val cosH = (cos(zenith.toRadians()) - (sinDec * sin(lat.toRadians()))) / (cosDec * cos(lat.toRadians()))

        if (cosH > 1) return 0.0
        if (cosH < -1) return 24.0

        val h = if (isSunrise) {
            360.0 - acos(cosH).toDegrees()
        } else {
            acos(cosH).toDegrees()
        }
        val hHours = h / 15.0

        val localT = hHours + ra - (0.06571 * t) - 6.622

        var utcT = localT - lngHour
        utcT %= 24.0
        if (utcT < 0) utcT += 24.0

        val tz = TimeZone.currentSystemDefault()
        val instant = dateTime.toInstant(tz)
        val offset: UtcOffset = tz.offsetAt(instant)
        val zoneOffset = offset.totalSeconds / 3600.0
        var localTime = utcT + zoneOffset
        localTime %= 24.0
        if (localTime < 0) localTime += 24.0

        return localTime
    }

    private fun dayOfYear(dateTime: LocalDateTime): Int {
        val month = dateTime.monthNumber
        val day = dateTime.dayOfMonth
        val year = dateTime.year
        val daysInMonth = intArrayOf(0, 31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        if (isLeapYear(year)) daysInMonth[2] = 29
        var dayOfYear = 0
        for (i in 1 until month) {
            dayOfYear += daysInMonth[i]
        }
        dayOfYear += day
        return dayOfYear
    }

    private fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
}
