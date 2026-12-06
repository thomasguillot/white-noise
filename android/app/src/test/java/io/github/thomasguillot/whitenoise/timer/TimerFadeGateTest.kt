package io.github.thomasguillot.whitenoise.timer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerFadeGateTest {
    @Test
    fun beginsForTheRunningTimer() {
        assertTrue(TimerFadeGate.shouldBegin(requestedEnd = 901_000L, currentEnd = 901_000L, alreadyBegunFor = null))
    }

    @Test
    fun ignoresASecondTriggerForTheSameEnd() {
        assertFalse(TimerFadeGate.shouldBegin(requestedEnd = 901_000L, currentEnd = 901_000L, alreadyBegunFor = 901_000L))
    }

    @Test
    fun ignoresAStaleEnd() {
        assertFalse(TimerFadeGate.shouldBegin(requestedEnd = 901_000L, currentEnd = 1_801_000L, alreadyBegunFor = null))
    }

    @Test
    fun ignoresATriggerWhenNoTimerRuns() {
        assertFalse(TimerFadeGate.shouldBegin(requestedEnd = 901_000L, currentEnd = null, alreadyBegunFor = null))
    }

    @Test
    fun beginsForANewTimerAfterAnEarlierFade() {
        assertTrue(TimerFadeGate.shouldBegin(requestedEnd = 1_801_000L, currentEnd = 1_801_000L, alreadyBegunFor = 901_000L))
    }
}
