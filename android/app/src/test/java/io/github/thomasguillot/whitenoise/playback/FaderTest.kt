package io.github.thomasguillot.whitenoise.playback

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FaderTest {
    private val scope = TestScope(StandardTestDispatcher())

    @Test
    fun fadesToTargetOverDurationAndCallsOnDoneOnce() = scope.runTest {
        var volume = 1f
        var done = 0
        val fader = Fader({ volume = it }, this)

        fader.fadeTo(0f, 400) { done++ }
        advanceTimeBy(200)
        runCurrent()
        assertEquals(0.5f, volume, 0.001f)

        advanceTimeBy(200)
        runCurrent()
        assertEquals(0f, volume)
        assertEquals(1, done)

        advanceUntilIdle()
        assertEquals(1, done)
    }

    @Test
    fun secondFadeCancelsTheFirst() = scope.runTest {
        var volume = 1f
        var firstDone = 0
        var secondDone = 0
        val fader = Fader({ volume = it }, this)

        fader.fadeTo(0f, 400) { firstDone++ }
        advanceTimeBy(200)
        runCurrent()
        fader.fadeTo(1f, 400) { secondDone++ }
        advanceUntilIdle()

        assertEquals(1f, volume)
        assertEquals(0, firstDone)
        assertEquals(1, secondDone)
    }

    @Test
    fun snapSetsVolumeAndCancelsRunningFade() = scope.runTest {
        var volume = 1f
        var done = 0
        val fader = Fader({ volume = it }, this)

        fader.fadeTo(0f, 400) { done++ }
        advanceTimeBy(100)
        runCurrent()
        fader.snapTo(0.25f)
        advanceUntilIdle()

        assertEquals(0.25f, volume)
        assertEquals(0.25f, fader.volume)
        assertEquals(0, done)
    }

    @Test
    fun onDoneCanStartTheNextFade() = scope.runTest {
        var volume = 1f
        var done = 0
        val fader = Fader({ volume = it }, this)

        fader.fadeTo(0f, 400) { fader.fadeTo(1f, 400) { done++ } }
        advanceTimeBy(400)
        runCurrent()
        assertEquals(0f, volume)

        advanceUntilIdle()
        assertEquals(1f, volume)
        assertEquals(1, done)
    }
}
