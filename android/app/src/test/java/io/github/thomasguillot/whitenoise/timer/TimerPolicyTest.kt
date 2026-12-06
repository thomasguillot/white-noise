package io.github.thomasguillot.whitenoise.timer

import io.github.thomasguillot.whitenoise.settings.SleepTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerPolicyTest {
    @Test
    fun endAtAddsTheDuration() {
        assertEquals(901_000L, TimerPolicy.endAt(1_000, SleepTimer.MIN_15))
        assertEquals(7_201_000L, TimerPolicy.endAt(1_000, SleepTimer.HOUR_2))
    }

    @Test
    fun endAtIsNullWhenOff() {
        assertNull(TimerPolicy.endAt(123, SleepTimer.OFF))
    }

    @Test
    fun fadeStartsSixtySecondsBeforeEnd() {
        assertEquals(841_000L, TimerPolicy.fadeStartAt(901_000))
    }

    @Test
    fun volumeFollowsTheFade() {
        assertEquals(1f, TimerPolicy.volumeAt(0, 901_000), 0f)
        assertEquals(1f, TimerPolicy.volumeAt(841_000, 901_000), 0f)
        assertEquals(0.5f, TimerPolicy.volumeAt(871_000, 901_000), 0.0001f)
        assertEquals(0f, TimerPolicy.volumeAt(901_000, 901_000), 0f)
        assertEquals(0f, TimerPolicy.volumeAt(950_000, 901_000), 0f)
    }

    @Test
    fun volumeIsFullWithoutAnEnd() {
        assertEquals(1f, TimerPolicy.volumeAt(871_000, null), 0f)
        assertEquals(1f, TimerPolicy.volumeAt(0, null), 0f)
    }

    @Test
    fun pauseThenPlayStartsAFreshTimer() {
        assertEquals(5_900_000L, TimerPolicy.endAt(5_000_000, SleepTimer.MIN_15))
    }

    @Test
    fun clearingTheTimerDuringTheFadeRestoresFullVolume() {
        val oldEnd = 901_000L
        assertEquals(0.5f, TimerPolicy.volumeAt(871_000, oldEnd), 0.0001f)
        assertEquals(1f, TimerPolicy.volumeAt(871_000, TimerPolicy.endAt(871_000, SleepTimer.OFF)), 0f)
    }

    @Test
    fun aNewDurationDuringTheFadeStartsAtFullVolume() {
        val now = 871_000L
        assertEquals(1f, TimerPolicy.volumeAt(now, TimerPolicy.endAt(now, SleepTimer.MIN_30)), 0f)
    }
}
