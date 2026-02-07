package com.rightweather.db

import com.rightweather.model.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SqlDelightAppLogRepository(
    private val database: RightWeatherDatabase
) : AppLogRepository {

    private val queries get() = database.appLogQueries

    private fun App_logs.toDomain() = AppLog(
        id = id,
        timestamp = timestamp,
        tag = tag,
        message = message,
        level = level
    )

    override suspend fun insert(log: AppLog) = withContext(Dispatchers.Default) {
        queries.insert(
            timestamp = log.timestamp,
            tag = log.tag,
            message = log.message,
            level = log.level
        )
    }

    override suspend fun getRecentLogs(limit: Int): List<AppLog> = withContext(Dispatchers.Default) {
        queries.getRecentLogs(limit.toLong()).executeAsList().map { it.toDomain() }
    }

    override suspend fun getLogsByTag(tag: String): List<AppLog> = withContext(Dispatchers.Default) {
        queries.getLogsByTag(tag).executeAsList().map { it.toDomain() }
    }

    override suspend fun deleteOldLogs(cutoff: Long) = withContext(Dispatchers.Default) {
        queries.deleteOldLogs(cutoff)
    }

    override suspend fun getCount(): Int = withContext(Dispatchers.Default) {
        queries.getCount().executeAsOne().toInt()
    }
}
