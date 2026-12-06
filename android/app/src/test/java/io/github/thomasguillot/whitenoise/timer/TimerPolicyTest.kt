package io.github.thomasguillot.whitenoise.timer

import io.github.thomasguillot.whitenoise.settings.SleepTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerPolicyTest {
    @Test
    fun endAtAddsTheDuration() {
        assertEquals(1_801_000L, TimerPolicy.endAt(1_000, SleepTimer.MIN_30))
        assertEquals(7_201_000L, TimerPolicy.endAt(1_000, SleepTimer.HOUR_2))
        assertEquals(43_201_000L, TimerPolicy.endAt(1_000, SleepTimer.HOUR_12))
    }

    @Test
    fun endAtIsNullWhenOff() {
        assertNull(TimerPolicy.endAt(123, SleepTimer.OFF))
    }

    @Test
    fun theFadeScalesWithTheTimerUpToThirtySeconds() {
        assertEquals(15_000L, TimerPolicy.fadeMs(SleepTimer.MIN_30))
        assertEquals(30_000L, TimerPolicy.fadeMs(SleepTimer.HOUR_1))
        assertEquals(30_000L, TimerPolicy.fadeMs(SleepTimer.HOUR_12))
        assertEquals(0L, TimerPolicy.fadeMs(SleepTimer.OFF))
    }

    @Test
    fun fadeStartsOneFadeLengthBeforeTheEnd() {
        assertEquals(886_000L, TimerPolicy.fadeStartAt(901_000, SleepTimer.MIN_30))
        assertEquals(871_000L, TimerPolicy.fadeStartAt(901_000, SleepTimer.HOUR_12))
    }

    @Test
    fun volumeFollowsACubicCurve() {
        assertEquals(1f, TimerPolicy.volumeAt(0, 901_000, SleepTimer.MIN_30), 0f)
        assertEquals(1f, TimerPolicy.volumeAt(886_000, 901_000, SleepTimer.MIN_30), 0f)
        assertEquals(0.125f, TimerPolicy.volumeAt(893_500, 901_000, SleepTimer.MIN_30), 0f)
        assertEquals(8f / 27f, TimerPolicy.volumeAt(891_000, 901_000, SleepTimer.MIN_30), 0.0001f)
        assertEquals(0f, TimerPolicy.volumeAt(901_000, 901_000, SleepTimer.MIN_30), 0f)
        assertEquals(0f, TimerPolicy.volumeAt(950_000, 901_000, SleepTimer.MIN_30), 0f)
        assertEquals(0.125f, TimerPolicy.volumeAt(886_000, 901_000, SleepTimer.HOUR_1), 0f)
    }

    @Test
    fun volumeIsFullWithoutAnEnd() {
        assertEquals(1f, TimerPolicy.volumeAt(871_000, null, SleepTimer.OFF), 0f)
        assertEquals(1f, TimerPolicy.volumeAt(0, null, SleepTimer.OFF), 0f)
    }

    @Test
    fun pauseThenPlayStartsAFreshTimer() {
        assertEquals(6_800_000L, TimerPolicy.endAt(5_000_000, SleepTimer.MIN_30))
    }

    @Test
    fun clearingTheTimerDuringTheFadeRestoresFullVolume() {
        val oldEnd = 901_000L
        assertEquals(0.125f, TimerPolicy.volumeAt(893_500, oldEnd, SleepTimer.MIN_30), 0f)
        assertEquals(
            1f,
            TimerPolicy.volumeAt(893_500, TimerPolicy.endAt(893_500, SleepTimer.OFF), SleepTimer.OFF),
            0f,
        )
    }

    @Test
    fun aNewDurationDuringTheFadeStartsAtFullVolume() {
        val now = 893_500L
        assertEquals(1f, TimerPolicy.volumeAt(now, TimerPolicy.endAt(now, SleepTimer.MIN_30), SleepTimer.MIN_30), 0f)
        assertEquals(1f, TimerPolicy.volumeAt(now, TimerPolicy.endAt(now, SleepTimer.HOUR_1), SleepTimer.HOUR_1), 0f)
    }
}
