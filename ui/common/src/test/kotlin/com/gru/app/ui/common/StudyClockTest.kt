package com.gru.app.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class StudyClockTest {
    private var time = 0L
    private val kept = mutableListOf<Long>()
    private val clock = StudyClock({ time }) { kept += it }

    @Test
    fun twoScreensSideBySideCountOnce() {
        clock.enter()
        time = 10_000
        clock.enter()
        time = 30_000
        clock.leave()
        time = 40_000
        clock.leave()
        assertEquals(40L, kept.sum())
    }

    @Test
    fun partsOfASecondAreNotLostBetweenTicks() {
        clock.enter()
        time = 1_500
        clock.tick()
        time = 3_000
        clock.leave()
        assertEquals(3L, kept.sum())
    }

    @Test
    fun nothingIsCountedAwayFromStudyScreens() {
        time = 5_000
        clock.tick()
        clock.leave()
        assertEquals(emptyList<Long>(), kept)
    }
}
