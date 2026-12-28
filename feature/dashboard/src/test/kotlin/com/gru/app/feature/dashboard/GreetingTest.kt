package com.gru.app.feature.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingTest {
    @Test
    fun theGreetingFollowsTheClock() {
        assertEquals(R.string.dashboard_evening, greetingFor(3))
        assertEquals(R.string.dashboard_morning, greetingFor(4))
        assertEquals(R.string.dashboard_afternoon, greetingFor(12))
        assertEquals(R.string.dashboard_evening, greetingFor(17))
    }
}
