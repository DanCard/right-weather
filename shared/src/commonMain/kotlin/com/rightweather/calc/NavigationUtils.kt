package com.rightweather.calc

object NavigationUtils {

    fun getDayOffsets(numColumns: Int): List<Long> {
        return when {
            numColumns >= 8 -> listOf(-1L, 0L, 1L, 2L, 3L, 4L, 5L)
            numColumns == 7 -> listOf(-1L, 0L, 1L, 2L, 3L, 4L)
            numColumns == 6 -> listOf(-1L, 0L, 1L, 2L, 3L, 4L)
            numColumns == 5 -> listOf(-1L, 0L, 1L, 2L, 3L)
            numColumns == 4 -> listOf(-1L, 0L, 1L, 2L)
            numColumns == 3 -> listOf(-1L, 0L, 1L)
            numColumns == 2 -> listOf(0L, 1L)
            else -> listOf(0L)
        }
    }

    fun getMinOffset(numColumns: Int): Int {
        return getDayOffsets(numColumns).first().toInt()
    }

    fun getMaxOffset(numColumns: Int): Int {
        return getDayOffsets(numColumns).last().toInt()
    }
}
