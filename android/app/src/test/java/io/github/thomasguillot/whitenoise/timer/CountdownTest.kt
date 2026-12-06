package io.github.thomasguillot.whitenoise.timer

import org.junit.Assert.assertEquals
import org.junit.Test

class CountdownTest {
    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("29:41", formatCountdown(1_781_000))
        assertEquals("0:59", formatCountdown(59_000))
    }

    @Test
    fun formatsHours() {
        assertEquals("1:59:59", formatCountdown(7_199_000))
        assertEquals("2:00:00", formatCountdown(7_200_000))
    }

    @Test
    fun roundsUpToTheNextSecond() {
        assertEquals("0:01", formatCountdown(500))
        assertEquals("0:01", formatCountdown(1_000))
        assertEquals("0:02", formatCountdown(1_001))
    }

    @Test
    fun negativeAndZeroShowZero() {
        assertEquals("0:00", formatCountdown(-5))
        assertEquals("0:00", formatCountdown(0))
    }
}
