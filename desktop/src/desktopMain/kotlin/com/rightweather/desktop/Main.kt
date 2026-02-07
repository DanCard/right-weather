package com.rightweather.desktop

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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

fun main() = application {
    val windowState = rememberWindowState(width = 900.dp, height = 700.dp)

    Window(
        onCloseRequest = ::exitApplication,
        title = "Right Weather",
        state = windowState
    ) {
        MaterialTheme(
            colorScheme = darkColorScheme()
        ) {
            App()
        }
    }
}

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

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                "Right Weather",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(16.dp))

            // Location input
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = lat,
                    onValueChange = { lat = it },
                    label = { Text("Latitude") },
                    modifier = Modifier.width(160.dp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = lon,
                    onValueChange = { lon = it },
                    label = { Text("Longitude") },
                    modifier = Modifier.width(160.dp),
                    singleLine = true
                )
                Button(
                    onClick = {
                        scope.launch {
                            loading = true
                            error = null
                            forecast = null
                            nwsForecast = null
                            nwsHourly = null
                            savedToDb = false
                            try {
                                val latD = lat.toDouble()
                                val lonD = lon.toDouble()

                                // Fetch Open-Meteo
                                val omResult = openMeteoApi.getForecast(latD, lonD)
                                forecast = omResult

                                // Fetch NWS
                                try {
                                    val gridPoint = nwsApi.getGridPoint(latD, lonD)
                                    nwsForecast = nwsApi.getForecast(gridPoint)
                                    nwsHourly = nwsApi.getHourlyForecast(gridPoint)
                                } catch (e: Exception) {
                                    // NWS only works in the US — non-fatal
                                    nwsForecast = null
                                    nwsHourly = null
                                }

                                // Save to local DB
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
                                // Save hourly forecasts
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
                    },
                    enabled = !loading
                ) {
                    Text(if (loading) "Loading..." else "Fetch Weather")
                }
            }

            if (error != null) {
                Spacer(Modifier.height(12.dp))
                Text("Error: $error", color = MaterialTheme.colorScheme.error)
            }

            if (savedToDb) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Saved to local database",
                    color = MaterialTheme.colorScheme.tertiary,
                    fontSize = 12.sp
                )
            }

            // Open-Meteo results
            forecast?.let { fc ->
                Spacer(Modifier.height(24.dp))

                // Current conditions
                fc.currentTemp?.let { temp ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text("Current", fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    "${temp}°F",
                                    fontSize = 48.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                fc.currentWeatherCode?.let { code ->
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        openMeteoApi.weatherCodeToCondition(code),
                                        fontSize = 18.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Daily forecast
                Spacer(Modifier.height(16.dp))
                Text("Open-Meteo Daily Forecast", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Spacer(Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    for (day in fc.daily.take(7)) {
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    day.date.takeLast(5),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${day.highTemp}°",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${day.lowTemp}°",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    openMeteoApi.weatherCodeToCondition(day.weatherCode),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
            }

            // NWS results
            nwsForecast?.let { periods ->
                Spacer(Modifier.height(24.dp))
                Text("NWS Forecast", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Spacer(Modifier.height(8.dp))

                for (period in periods.take(6)) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                period.name,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.width(120.dp)
                            )
                            Text(
                                "${period.temperature}°${period.temperatureUnit}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                            Text(
                                period.shortForecast,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.weight(1f).padding(start = 12.dp)
                            )
                        }
                    }
                }
            }

            // Hourly forecast preview
            nwsHourly?.let { hourly ->
                Spacer(Modifier.height(24.dp))
                Text("NWS Hourly (next 12h)", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Spacer(Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    for (h in hourly.take(12)) {
                        val timeLabel = h.startTime
                            .substringAfter("T")
                            .substringBefore(":")
                            .let { "${it}:00" }
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(timeLabel, fontSize = 10.sp)
                                Text(
                                    "${"%.0f".format(h.temperature)}°",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}
