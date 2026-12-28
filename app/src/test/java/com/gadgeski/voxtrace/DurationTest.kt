package com.gadgeski.voxtrace

import com.gadgeski.voxtrace.ui.screen.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class DurationTest {
    @Test
    fun formatsElapsedTimeWithoutWrappingAtOneHour() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("01:05", formatDuration(65_999))
        assertEquals("59:59", formatDuration(3_599_999))
        assertEquals("1:00:00", formatDuration(3_600_000))
        assertEquals("25:02:03", formatDuration(90_123_000))
    }
}
