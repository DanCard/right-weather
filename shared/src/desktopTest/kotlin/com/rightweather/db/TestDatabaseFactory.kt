package com.rightweather.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver

fun createTestDatabase(): RightWeatherDatabase {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
    RightWeatherDatabase.Schema.create(driver)
    return RightWeatherDatabase(driver)
}
