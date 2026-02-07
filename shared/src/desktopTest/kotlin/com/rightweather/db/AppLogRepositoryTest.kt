package com.rightweather.db

import com.rightweather.model.AppLog
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppLogRepositoryTest {

    private fun createRepo(): SqlDelightAppLogRepository {
        return SqlDelightAppLogRepository(createTestDatabase())
    }

    private fun log(
        tag: String = "TestTag",
        message: String = "Test message",
        level: String = "INFO",
        timestamp: Long = 1000L
    ) = AppLog(
        tag = tag,
        message = message,
        level = level,
        timestamp = timestamp
    )

    @Test
    fun insertAndRetrieve() = runTest {
        val repo = createRepo()
        repo.insert(log())

        val logs = repo.getRecentLogs(10)
        assertEquals(1, logs.size)
        assertEquals("TestTag", logs[0].tag)
        assertEquals("Test message", logs[0].message)
    }

    @Test
    fun getRecentLogs_respectsLimit() = runTest {
        val repo = createRepo()
        repeat(5) { i ->
            repo.insert(log(message = "msg $i", timestamp = i.toLong()))
        }

        val logs = repo.getRecentLogs(3)
        assertEquals(3, logs.size)
        // Should be ordered by timestamp DESC
        assertTrue(logs[0].timestamp > logs[1].timestamp)
    }

    @Test
    fun getLogsByTag() = runTest {
        val repo = createRepo()
        repo.insert(log(tag = "Network", message = "request"))
        repo.insert(log(tag = "UI", message = "render"))
        repo.insert(log(tag = "Network", message = "response"))

        val networkLogs = repo.getLogsByTag("Network")
        assertEquals(2, networkLogs.size)
        assertTrue(networkLogs.all { it.tag == "Network" })

        val uiLogs = repo.getLogsByTag("UI")
        assertEquals(1, uiLogs.size)
    }

    @Test
    fun deleteOldLogs() = runTest {
        val repo = createRepo()
        repo.insert(log(timestamp = 100))
        repo.insert(log(timestamp = 200))
        repo.insert(log(timestamp = 300))

        repo.deleteOldLogs(250)

        val remaining = repo.getRecentLogs(10)
        assertEquals(1, remaining.size)
        assertEquals(300L, remaining[0].timestamp)
    }

    @Test
    fun getCount() = runTest {
        val repo = createRepo()
        assertEquals(0, repo.getCount())

        repo.insert(log(timestamp = 1))
        repo.insert(log(timestamp = 2))
        repo.insert(log(timestamp = 3))

        assertEquals(3, repo.getCount())
    }

    @Test
    fun idAutoIncrement() = runTest {
        val repo = createRepo()
        repo.insert(log(timestamp = 1))
        repo.insert(log(timestamp = 2))

        val logs = repo.getRecentLogs(10)
        assertTrue(logs[0].id != logs[1].id)
        assertTrue(logs.all { it.id > 0 })
    }
}
