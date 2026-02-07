package com.rightweather.db

import com.rightweather.model.AppLog

interface AppLogRepository {
    suspend fun insert(log: AppLog)
    suspend fun getRecentLogs(limit: Int): List<AppLog>
    suspend fun getLogsByTag(tag: String): List<AppLog>
    suspend fun deleteOldLogs(cutoff: Long)
    suspend fun getCount(): Int
}
