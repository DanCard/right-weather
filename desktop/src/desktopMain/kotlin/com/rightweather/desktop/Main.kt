package com.rightweather.desktop

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.rightweather.api.NwsApi
import com.rightweather.api.OpenMeteoApi
import com.rightweather.db.DatabaseDriverFactory
import com.rightweather.db.SqlDelightWeatherRepository
import com.rightweather.db.SqlDelightHourlyForecastRepository
import com.rightweather.db.createDatabase
import com.rightweather.model.WeatherData
import com.rightweather.model.HourlyForecast
import com.rightweather.platform.currentTimeMillis
import io.ktor.client.HttpClient
import io.ktor.client.engine.java.Java
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.launch
import kotlinx.datetime.*
import kotlinx.serialization.json.Json

// ── Color palette from weather-widget ──────────────────────────────────────────

object WeatherColors {
    val Background      = Color(0xFF1C1C1E)
    val CardSurface     = Color(0xFF2A2A2E)
    val CardBorder      = Color(0xFF3A3A3E)
    val TextPrimary     = Color(0xFFFFFFFF)
    val TextSecondary   = Color(0xFFAAAAAA)
    val BlueAccent      = Color(0xFF5AC8FA)
    val OrangeToday     = Color(0xFFFF9F0A)
    val YellowHistory   = Color(0xFFFFD60A)
    val Green           = Color(0xFF34C759)
    val PrimaryBlue     = Color(0xFF007AFF)
    val ErrorRed        = Color(0xFFFF453A)
    val BlueAccentFill  = Color(0x445AC8FA)
}

// ── Condition to emoji mapper ──────────────────────────────────────────────────

fun conditionToEmoji(condition: String, isDaytime: Boolean = true): String {
    val lower = condition.lowercase()
    return when {
        "thunder" in lower || "storm" in lower -> "\u26C8"
        "snow" in lower || "flurr" in lower || "blizzard" in lower -> "\u2744"
        "rain" in lower || "drizzle" in lower || "shower" in lower -> "\uD83C\uDF27"
        "fog" in lower || "mist" in lower || "haze" in lower -> "\uD83C\uDF2B"
        "mostly cloudy" in lower -> "\u2601"
        "partly cloudy" in lower || "partly sunny" in lower -> "\u26C5"
        "cloudy" in lower || "overcast" in lower -> "\u2601"
        "clear" in lower || "sunny" in lower -> if (isDaytime) "\u2600" else "\uD83C\uDF19"
        "wind" in lower -> "\uD83D\uDCA8"
        else -> "\u2600"
    }
}

// ── Entry point ────────────────────────────────────────────────────────────────

fun main() = application {
    val windowState = rememberWindowState(width = 900.dp, height = 800.dp)

    Window(
        onCloseRequest = ::exitApplication,
        title = "Right Weather",
        state = windowState
    ) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                background = WeatherColors.Background,
                surface = WeatherColors.CardSurface,
                primary = WeatherColors.PrimaryBlue,
                onBackground = WeatherColors.TextPrimary,
                onSurface = WeatherColors.TextPrimary,
                error = WeatherColors.ErrorRed
            )
        ) {
            App()
        }
    }
}

// ── Main app composable ────────────────────────────────────────────────────────

@Composable
@Preview
fun App() {
    val scope = rememberCoroutineScope()

    var lat by remember { mutableStateOf("37.7749") }
    var lon by remember { mutableStateOf("-122.4194") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var forecast by remember { mutableStateOf<OpenMeteoApi.WeatherForecast?>(null) }
    var nwsForecast by remember { mutableStateOf<List<NwsApi.ForecastPeriod>?>(null) }
    var nwsHourly by remember { mutableStateOf<List<NwsApi.HourlyForecastPeriod>?>(null) }
    var savedToDb by remember { mutableStateOf(false) }
    var apiSource by remember { mutableStateOf("NWS") }

    val json = remember {
        Json { ignoreUnknownKeys = true; isLenient = true }
    }
    val httpClient = remember {
        HttpClient(Java) {
            install(ContentNegotiation) { json(json) }
        }
    }
    val openMeteoApi = remember { OpenMeteoApi(httpClient, json) }
    val nwsApi = remember { NwsApi(httpClient, json) }

    val database = remember {
        val factory = DatabaseDriverFactory()
        createDatabase(factory.createDriver())
    }
    val weatherRepo = remember { SqlDelightWeatherRepository(database) }
    val hourlyRepo = remember { SqlDelightHourlyForecastRepository(database) }

    val todayStr = remember {
        Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = WeatherColors.Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // ── Location input row ─────────────────────────────────────────
            LocationInputRow(
                lat = lat,
                lon = lon,
                loading = loading,
                onLatChange = { lat = it },
                onLonChange = { lon = it },
                onFetch = {
                    scope.launch {
                        loading = true
                        error = null
                        forecast = null
                        nwsForecast = null
                        nwsHourly = null
                        savedToDb = false
                        apiSource = "NWS"
                        try {
                            val latD = lat.toDouble()
                            val lonD = lon.toDouble()

                            val omResult = openMeteoApi.getForecast(latD, lonD)
                            forecast = omResult

                            try {
                                val gridPoint = nwsApi.getGridPoint(latD, lonD)
                                nwsForecast = nwsApi.getForecast(gridPoint)
                                nwsHourly = nwsApi.getHourlyForecast(gridPoint)
                                apiSource = "NWS"
                            } catch (_: Exception) {
                                nwsForecast = null
                                nwsHourly = null
                                apiSource = "Open-Meteo"
                            }

                            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
                            for (day in omResult.daily) {
                                weatherRepo.insertWeather(
                                    WeatherData(
                                        date = day.date,
                                        locationLat = latD,
                                        locationLon = lonD,
                                        locationName = "(${"%.2f".format(latD)}, ${"%.2f".format(lonD)})",
                                        highTemp = day.highTemp,
                                        lowTemp = day.lowTemp,
                                        currentTemp = if (day.date == today.toString()) omResult.currentTemp else null,
                                        condition = openMeteoApi.weatherCodeToCondition(day.weatherCode),
                                        isActual = day.date < today.toString(),
                                        source = "OPEN_METEO",
                                        fetchedAt = currentTimeMillis()
                                    )
                                )
                            }
                            val hourlyToSave = omResult.hourly.map { h ->
                                HourlyForecast(
                                    dateTime = h.dateTime,
                                    locationLat = latD,
                                    locationLon = lonD,
                                    temperature = h.temperature,
                                    condition = openMeteoApi.weatherCodeToCondition(h.weatherCode),
                                    source = "OPEN_METEO",
                                    fetchedAt = currentTimeMillis()
                                )
                            }
                            hourlyRepo.insertAll(hourlyToSave)
                            savedToDb = true
                        } catch (e: Exception) {
                            error = e.message ?: "Unknown error"
                        } finally {
                            loading = false
                        }
                    }
                }
            )

            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text("Error: $error", color = WeatherColors.ErrorRed, fontSize = 13.sp)
            }

            // ── Current conditions card ────────────────────────────────────
            forecast?.let { fc ->
                Spacer(Modifier.height(12.dp))
                CurrentConditionsCard(
                    currentTemp = fc.currentTemp,
                    currentWeatherCode = fc.currentWeatherCode,
                    openMeteoApi = openMeteoApi,
                    apiSource = apiSource,
                    hasNws = nwsForecast != null
                )

                // ── Daily forecast graph ───────────────────────────────────
                Spacer(Modifier.height(12.dp))
                DailyForecastGraph(
                    days = fc.daily.takeLast(7),
                    todayStr = todayStr,
                    openMeteoApi = openMeteoApi
                )

                // ── Hourly forecast graph ──────────────────────────────────
                Spacer(Modifier.height(12.dp))
                HourlyForecastGraph(
                    hourlyData = fc.hourly
                )
            }

            // ── NWS text forecast ──────────────────────────────────────────
            nwsForecast?.let { periods ->
                Spacer(Modifier.height(12.dp))
                NwsTextForecast(periods = periods.take(4))
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

// ── Location input row ─────────────────────────────────────────────────────────

@Composable
private fun LocationInputRow(
    lat: String,
    lon: String,
    loading: Boolean,
    onLatChange: (String) -> Unit,
    onLonChange: (String) -> Unit,
    onFetch: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = lat,
            onValueChange = onLatChange,
            label = { Text("Lat", fontSize = 12.sp) },
            modifier = Modifier.width(120.dp).height(52.dp),
            singleLine = true,
            textStyle = TextStyle(fontSize = 13.sp, color = WeatherColors.TextPrimary),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = WeatherColors.PrimaryBlue,
                unfocusedBorderColor = WeatherColors.CardBorder,
                cursorColor = WeatherColors.PrimaryBlue,
                focusedLabelColor = WeatherColors.TextSecondary,
                unfocusedLabelColor = WeatherColors.TextSecondary
            )
        )
        OutlinedTextField(
            value = lon,
            onValueChange = onLonChange,
            label = { Text("Lon", fontSize = 12.sp) },
            modifier = Modifier.width(120.dp).height(52.dp),
            singleLine = true,
            textStyle = TextStyle(fontSize = 13.sp, color = WeatherColors.TextPrimary),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = WeatherColors.PrimaryBlue,
                unfocusedBorderColor = WeatherColors.CardBorder,
                cursorColor = WeatherColors.PrimaryBlue,
                focusedLabelColor = WeatherColors.TextSecondary,
                unfocusedLabelColor = WeatherColors.TextSecondary
            )
        )
        Button(
            onClick = onFetch,
            enabled = !loading,
            colors = ButtonDefaults.buttonColors(
                containerColor = WeatherColors.PrimaryBlue,
                contentColor = WeatherColors.TextPrimary,
                disabledContainerColor = WeatherColors.CardBorder
            ),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                if (loading) "Loading..." else "Fetch",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

// ── Current conditions card ────────────────────────────────────────────────────

@Composable
private fun CurrentConditionsCard(
    currentTemp: Int?,
    currentWeatherCode: Int?,
    openMeteoApi: OpenMeteoApi,
    apiSource: String,
    hasNws: Boolean
) {
    val condition = currentWeatherCode?.let { openMeteoApi.weatherCodeToCondition(it) } ?: "Unknown"
    val emoji = conditionToEmoji(condition)
    val temp = currentTemp ?: return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WeatherColors.CardBorder, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = WeatherColors.CardSurface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${temp}°F",
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = WeatherColors.TextPrimary
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "$emoji $condition",
                        fontSize = 18.sp,
                        color = WeatherColors.TextPrimary
                    )
                }
            }
            // API source indicator
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (hasNws) WeatherColors.PrimaryBlue.copy(alpha = 0.2f)
                        else WeatherColors.Green.copy(alpha = 0.2f)
            ) {
                Text(
                    apiSource,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasNws) WeatherColors.PrimaryBlue else WeatherColors.Green
                )
            }
        }
    }
}

// ── Daily forecast graph (Canvas) ──────────────────────────────────────────────

@Composable
private fun DailyForecastGraph(
    days: List<OpenMeteoApi.DailyForecast>,
    todayStr: String,
    openMeteoApi: OpenMeteoApi
) {
    if (days.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WeatherColors.CardBorder, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = WeatherColors.CardSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Daily Forecast",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = WeatherColors.TextSecondary
            )
            Spacer(Modifier.height(8.dp))

            Canvas(
                modifier = Modifier.fillMaxWidth().height(220.dp)
            ) {
                drawDailyGraph(days, todayStr, openMeteoApi, textMeasurer)
            }
        }
    }
}

private fun DrawScope.drawDailyGraph(
    days: List<OpenMeteoApi.DailyForecast>,
    todayStr: String,
    openMeteoApi: OpenMeteoApi,
    textMeasurer: TextMeasurer
) {
    val count = days.size
    if (count == 0) return

    val allHighs = days.map { it.highTemp }
    val allLows = days.map { it.lowTemp }
    val minTemp = (allLows.min() - 3).toFloat()
    val maxTemp = (allHighs.max() + 3).toFloat()
    val tempRange = (maxTemp - minTemp).coerceAtLeast(1f)

    val topPad = 28f
    val bottomPad = 60f
    val graphTop = topPad
    val graphHeight = size.height - topPad - bottomPad

    val slotWidth = size.width / count
    val barStroke = 4.dp.toPx()

    for (i in days.indices) {
        val day = days[i]
        val cx = slotWidth * i + slotWidth / 2f
        val isToday = day.date == todayStr
        val barColor = if (isToday) WeatherColors.OrangeToday else WeatherColors.BlueAccent

        val highY = graphTop + graphHeight * (1f - (day.highTemp - minTemp) / tempRange)
        val lowY = graphTop + graphHeight * (1f - (day.lowTemp - minTemp) / tempRange)

        // Temperature bar
        drawLine(
            color = barColor,
            start = Offset(cx, highY),
            end = Offset(cx, lowY),
            strokeWidth = barStroke,
            cap = StrokeCap.Round
        )

        // Dot at high and low
        drawCircle(color = barColor, radius = 3.dp.toPx(), center = Offset(cx, highY))
        drawCircle(color = barColor, radius = 3.dp.toPx(), center = Offset(cx, lowY))

        // High temp label (above bar)
        val highLabel = "${day.highTemp}°"
        val highResult = textMeasurer.measure(
            highLabel,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WeatherColors.TextPrimary)
        )
        drawText(highResult, topLeft = Offset(cx - highResult.size.width / 2f, highY - highResult.size.height - 4f))

        // Low temp label (below bar)
        val lowLabel = "${day.lowTemp}°"
        val lowResult = textMeasurer.measure(
            lowLabel,
            style = TextStyle(fontSize = 11.sp, color = WeatherColors.TextSecondary)
        )
        drawText(lowResult, topLeft = Offset(cx - lowResult.size.width / 2f, lowY + 4f))

        // Weather emoji
        val condition = openMeteoApi.weatherCodeToCondition(day.weatherCode)
        val emoji = conditionToEmoji(condition)
        val emojiResult = textMeasurer.measure(
            emoji,
            style = TextStyle(fontSize = 14.sp)
        )
        drawText(emojiResult, topLeft = Offset(cx - emojiResult.size.width / 2f, size.height - bottomPad + 8f))

        // Day label
        val dayLabel = if (isToday) "Today" else {
            try {
                val localDate = LocalDate.parse(day.date)
                localDate.dayOfWeek.name.take(3).lowercase()
                    .replaceFirstChar { it.uppercase() }
            } catch (_: Exception) {
                day.date.takeLast(5)
            }
        }
        val dayResult = textMeasurer.measure(
            dayLabel,
            style = TextStyle(fontSize = 11.sp, color = WeatherColors.TextSecondary)
        )
        drawText(dayResult, topLeft = Offset(cx - dayResult.size.width / 2f, size.height - 18f))
    }
}

// ── Hourly forecast graph (Canvas with Catmull-Rom spline) ─────────────────────

@Composable
private fun HourlyForecastGraph(
    hourlyData: List<OpenMeteoApi.HourlyForecast>
) {
    if (hourlyData.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()

    // Filter to next 24 hours from now
    val now = Clock.System.now()
    val tz = TimeZone.currentSystemDefault()
    val nowLocal = now.toLocalDateTime(tz)
    val nowHourStr = nowLocal.toString().take(13) // "2024-01-15T14"

    val startIdx = hourlyData.indexOfFirst { it.dateTime >= nowHourStr }.coerceAtLeast(0)
    val displayHours = hourlyData.drop(startIdx).take(25)

    if (displayHours.size < 2) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WeatherColors.CardBorder, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = WeatherColors.CardSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Hourly Forecast",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = WeatherColors.TextSecondary
            )
            Spacer(Modifier.height(8.dp))

            Canvas(
                modifier = Modifier.fillMaxWidth().height(180.dp)
            ) {
                drawHourlyGraph(displayHours, nowLocal, textMeasurer)
            }
        }
    }
}

private fun DrawScope.drawHourlyGraph(
    hours: List<OpenMeteoApi.HourlyForecast>,
    nowLocal: LocalDateTime,
    textMeasurer: TextMeasurer
) {
    val count = hours.size
    if (count < 2) return

    val temps = hours.map { it.temperature }
    val minT = temps.min() - 2f
    val maxT = temps.max() + 2f
    val tempRange = (maxT - minT).coerceAtLeast(1f)

    val leftPad = 8f
    val rightPad = 8f
    val topPad = 24f
    val bottomPad = 30f
    val graphWidth = size.width - leftPad - rightPad
    val graphHeight = size.height - topPad - bottomPad

    // Compute points
    val points = hours.mapIndexed { i, h ->
        val x = leftPad + graphWidth * i / (count - 1).toFloat()
        val y = topPad + graphHeight * (1f - (h.temperature - minT) / tempRange)
        Offset(x, y)
    }

    // Catmull-Rom spline → cubic bezier path
    val curvePath = Path()
    curvePath.moveTo(points[0].x, points[0].y)

    // Compute tangents
    val tangents = Array(count) { i ->
        when (i) {
            0 -> Offset(points[1].x - points[0].x, points[1].y - points[0].y) * 0.5f
            count - 1 -> Offset(points[count - 1].x - points[count - 2].x, points[count - 1].y - points[count - 2].y) * 0.5f
            else -> Offset(points[i + 1].x - points[i - 1].x, points[i + 1].y - points[i - 1].y) * 0.5f
        }
    }

    for (i in 0 until count - 1) {
        val cp1 = Offset(
            points[i].x + tangents[i].x / 3f,
            points[i].y + tangents[i].y / 3f
        )
        val cp2 = Offset(
            points[i + 1].x - tangents[i + 1].x / 3f,
            points[i + 1].y - tangents[i + 1].y / 3f
        )
        curvePath.cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, points[i + 1].x, points[i + 1].y)
    }

    // Gradient fill under curve
    val fillPath = Path().apply {
        addPath(curvePath)
        lineTo(points.last().x, topPad + graphHeight)
        lineTo(points.first().x, topPad + graphHeight)
        close()
    }

    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            colors = listOf(WeatherColors.BlueAccentFill, Color.Transparent),
            startY = topPad,
            endY = topPad + graphHeight
        )
    )

    // Curve stroke
    drawPath(
        path = curvePath,
        color = WeatherColors.BlueAccent,
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Current time "NOW" dashed line
    val nowHourStr = nowLocal.toString().take(13)
    val nowIdx = hours.indexOfFirst { it.dateTime.take(13) >= nowHourStr }
    if (nowIdx in 0 until count) {
        val nowX = points[nowIdx].x
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
        drawLine(
            color = WeatherColors.OrangeToday,
            start = Offset(nowX, topPad),
            end = Offset(nowX, topPad + graphHeight),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = dashEffect
        )
        val nowResult = textMeasurer.measure(
            "NOW",
            style = TextStyle(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = WeatherColors.OrangeToday
            )
        )
        drawText(nowResult, topLeft = Offset(nowX - nowResult.size.width / 2f, topPad - nowResult.size.height - 2f))
    }

    // Temperature labels at peaks and valleys
    val peakIndices = mutableSetOf<Int>()
    // Find global max and min
    val maxIdx = temps.indices.maxByOrNull { temps[it] } ?: 0
    val minIdx = temps.indices.minByOrNull { temps[it] } ?: 0
    peakIndices.add(0)
    peakIndices.add(maxIdx)
    peakIndices.add(minIdx)
    peakIndices.add(count - 1)

    for (idx in peakIndices) {
        val label = "${temps[idx].toInt()}°"
        val isHigh = idx == maxIdx
        val result = textMeasurer.measure(
            label,
            style = TextStyle(
                fontSize = 10.sp,
                fontWeight = if (isHigh) FontWeight.Bold else FontWeight.Normal,
                color = WeatherColors.TextPrimary
            )
        )
        val yOff = if (points[idx].y < topPad + graphHeight / 2) 6f else -result.size.height - 4f
        val xOff = (points[idx].x - result.size.width / 2f)
            .coerceIn(0f, size.width - result.size.width)
        drawText(result, topLeft = Offset(xOff, points[idx].y + yOff))
    }

    // Small dots at data points (every 3rd)
    for (i in points.indices step 3) {
        drawCircle(
            color = WeatherColors.BlueAccent,
            radius = 2.dp.toPx(),
            center = points[i]
        )
    }

    // Hour labels at bottom (every ~3-4 hours)
    val labelStep = when {
        count <= 8 -> 1
        count <= 16 -> 2
        else -> 3
    }
    for (i in hours.indices step labelStep) {
        val timeStr = hours[i].dateTime
        val hourPart = timeStr.substringAfter("T").substringBefore(":").toIntOrNull() ?: continue
        val label = when {
            hourPart == 0 -> "12a"
            hourPart < 12 -> "${hourPart}a"
            hourPart == 12 -> "12p"
            else -> "${hourPart - 12}p"
        }
        val result = textMeasurer.measure(
            label,
            style = TextStyle(fontSize = 9.sp, color = WeatherColors.TextSecondary)
        )
        drawText(result, topLeft = Offset(points[i].x - result.size.width / 2f, size.height - 16f))
    }
}

// ── NWS text forecast ──────────────────────────────────────────────────────────

@Composable
private fun NwsTextForecast(periods: List<NwsApi.ForecastPeriod>) {
    if (periods.isEmpty()) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, WeatherColors.CardBorder, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = WeatherColors.CardSurface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "NWS Forecast",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = WeatherColors.TextSecondary
            )
            Spacer(Modifier.height(8.dp))

            for ((index, period) in periods.withIndex()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        period.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = WeatherColors.TextPrimary,
                        modifier = Modifier.width(110.dp)
                    )
                    Text(
                        "${period.temperature}°${period.temperatureUnit}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = WeatherColors.OrangeToday,
                        modifier = Modifier.width(50.dp)
                    )
                    Text(
                        "— ${period.shortForecast}",
                        fontSize = 12.sp,
                        color = WeatherColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (index < periods.lastIndex) {
                    HorizontalDivider(color = WeatherColors.CardBorder, thickness = 0.5.dp)
                }
            }
        }
    }
}
