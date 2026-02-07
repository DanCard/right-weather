package com.rightweather.logging

actual object Logger {
    actual fun log(level: LogLevel, tag: String, message: String) {
        try {
            val log = Class.forName("android.util.Log")
            val methodName = when (level) {
                LogLevel.DEBUG -> "d"
                LogLevel.INFO -> "i"
                LogLevel.WARN -> "w"
                LogLevel.ERROR -> "e"
            }
            log.getMethod(methodName, String::class.java, String::class.java)
                .invoke(null, tag, message)
        } catch (_: Exception) {
            println("${level.name[0]}/$tag: $message")
        }
    }
}
