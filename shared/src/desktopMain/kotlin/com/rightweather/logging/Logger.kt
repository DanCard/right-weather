package com.rightweather.logging

actual object Logger {
    actual fun log(level: LogLevel, tag: String, message: String) {
        val levelStr = when (level) {
            LogLevel.DEBUG -> "D"
            LogLevel.INFO -> "I"
            LogLevel.WARN -> "W"
            LogLevel.ERROR -> "E"
        }
        println("$levelStr/$tag: $message")
    }
}
