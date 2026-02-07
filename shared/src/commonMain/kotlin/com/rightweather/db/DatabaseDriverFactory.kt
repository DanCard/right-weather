package com.rightweather.db

import app.cash.sqldelight.db.SqlDriver

expect class DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}

fun createDatabase(driver: SqlDriver): RightWeatherDatabase {
    return RightWeatherDatabase(driver)
}
