package com.rightweather.platform

import io.ktor.client.HttpClient

expect fun createPlatformHttpClient(): HttpClient
