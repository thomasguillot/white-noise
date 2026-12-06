package io.github.thomasguillot.whitenoise.timer

import io.github.thomasguillot.whitenoise.settings.SleepTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerChainTest {
    private val minute = 60_000L
    private val hour = 60 * minute

    @Test
    fun aFarFadeStartSchedulesAnAlarmHalfwayThere() {
        assertEquals(TimerChain.Next.Alarm(6 * hour), TimerChain.next(0, 12 * hour))
    }

    @Test
    fun twentyMinutesOrLessHoldsAWakeLockPastTheFade() {
        assertEquals(TimerChain.Next.Hold(23 * minute), TimerChain.next(0, 20 * minute))
        assertEquals(TimerChain.Next.Hold(3 * minute + 30_000L), TimerChain.next(0, 30_000L))
    }

    @Test
    fun justOverTwentyMinutesStillSchedulesAnAlarm() {
        assertEquals(TimerChain.Next.Alarm(10 * minute + 30_000L), TimerChain.next(0, 21 * minute))
    }

    @Test
    fun aLateArrivalHoldsAndCoversTheFade() {
        val next = TimerChain.next(5 * minute, 4 * minute)
        assertTrue(next is TimerChain.Next.Hold)
        assertTrue((next as TimerChain.Next.Hold).wakeLockMs >= TimerPolicy.fadeMs(SleepTimer.HOUR_12))
    }

    @Test
    fun theChainFromTwelveHoursKeepsAlarmsTenMinutesApartAndBeforeTheFade() {
        for (lateness in listOf(0.0, 0.5, 0.75)) {
            val fadeStart = TimerPolicy.fadeStartAt(12 * hour, SleepTimer.HOUR_12)
            var now = 0L
            var alarms = 0
            while (true) {
                val next = TimerChain.next(now, fadeStart)
                if (next is TimerChain.Next.Hold) break
                val lead = (next as TimerChain.Next.Alarm).at - now
                assertTrue("lead $lead at lateness $lateness", lead > 10 * minute)
                now = next.at + (lead * lateness).toLong()
                assertTrue("arrived at $now after the fade start", now < fadeStart)
                alarms++
            }
            assertTrue(alarms in 1..12)
        }
    }
}
