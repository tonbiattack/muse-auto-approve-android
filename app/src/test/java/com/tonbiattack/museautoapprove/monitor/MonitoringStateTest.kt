package com.tonbiattack.museautoapprove.monitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitoringStateTest {

    @Test
    fun foreground_with_screen_on_monitors() {
        assertEquals(MonitoringState.FOREGROUND, MonitoringState.of(true, true, false))
        assertTrue(MonitoringState.of(true, true, false).isMonitoring)
    }

    @Test
    fun screen_off_stops_monitoring() {
        assertEquals(MonitoringState.SCREEN_OFF, MonitoringState.of(true, false, false))
        assertFalse(MonitoringState.of(true, false, false).isMonitoring)
    }

    @Test
    fun background_stops_monitoring() {
        assertEquals(MonitoringState.BACKGROUND, MonitoringState.of(false, true, false))
        assertFalse(MonitoringState.of(false, true, false).isMonitoring)
    }

    @Test
    fun emergency_stop_wins_over_everything() {
        assertEquals(MonitoringState.EMERGENCY, MonitoringState.of(true, true, true))
        assertFalse(MonitoringState.EMERGENCY.isMonitoring)
    }
}
