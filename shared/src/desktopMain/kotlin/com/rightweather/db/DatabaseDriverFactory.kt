package com.rightweather.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver

actual class DatabaseDriverFactory {
    actual fun createDriver(): SqlDriver {
        val driver = JdbcSqliteDriver("jdbc:sqlite:right_weather.db")
        try {
            RightWeatherDatabase.Schema.create(driver)
        } catch (_: Exception) {
            // DB already exists — tables already created
        }
        return driver
    }
}
