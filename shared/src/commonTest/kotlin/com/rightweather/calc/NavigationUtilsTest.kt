package com.rightweather.calc

import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationUtilsTest {

    @Test
    fun singleColumn_returnsToday() {
        assertEquals(listOf(0L), NavigationUtils.getDayOffsets(1))
    }

    @Test
    fun twoColumns_returnsTodayAndTomorrow() {
        assertEquals(listOf(0L, 1L), NavigationUtils.getDayOffsets(2))
    }

    @Test
    fun threeColumns_returnsYesterdayTodayTomorrow() {
        assertEquals(listOf(-1L, 0L, 1L), NavigationUtils.getDayOffsets(3))
    }

    @Test
    fun fourColumns_returns4Days() {
        assertEquals(listOf(-1L, 0L, 1L, 2L), NavigationUtils.getDayOffsets(4))
    }

    @Test
    fun fiveColumns_returns5Days() {
        assertEquals(listOf(-1L, 0L, 1L, 2L, 3L), NavigationUtils.getDayOffsets(5))
    }

    @Test
    fun sixColumns_returns6Days() {
        assertEquals(listOf(-1L, 0L, 1L, 2L, 3L, 4L), NavigationUtils.getDayOffsets(6))
    }

    @Test
    fun sevenColumns_returns6Days() {
        assertEquals(listOf(-1L, 0L, 1L, 2L, 3L, 4L), NavigationUtils.getDayOffsets(7))
    }

    @Test
    fun eightPlusColumns_returns7Days() {
        val expected = listOf(-1L, 0L, 1L, 2L, 3L, 4L, 5L)
        assertEquals(expected, NavigationUtils.getDayOffsets(8))
        assertEquals(expected, NavigationUtils.getDayOffsets(10))
    }

    @Test
    fun minOffset_threeColumns_isNeg1() {
        assertEquals(-1, NavigationUtils.getMinOffset(3))
    }

    @Test
    fun maxOffset_threeColumns_is1() {
        assertEquals(1, NavigationUtils.getMaxOffset(3))
    }

    @Test
    fun minOffset_twoColumns_is0() {
        assertEquals(0, NavigationUtils.getMinOffset(2))
    }

    @Test
    fun maxOffset_eightColumns_is5() {
        assertEquals(5, NavigationUtils.getMaxOffset(8))
    }
}
