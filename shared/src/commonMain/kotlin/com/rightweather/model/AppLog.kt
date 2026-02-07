package com.rightweather.model

import com.rightweather.platform.currentTimeMillis

data class AppLog(
    val id: Long = 0,
    val timestamp: Long = currentTimeMillis(),
    val tag: String,
    val message: String,
    val level: String = "INFO"
)
