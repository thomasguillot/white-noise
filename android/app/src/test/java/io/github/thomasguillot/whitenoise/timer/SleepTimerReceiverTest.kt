package io.github.thomasguillot.whitenoise.timer

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import io.github.thomasguillot.whitenoise.playback.TimerFadeRequests
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SleepTimerReceiverTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val received = mutableListOf<Long>()
    private val handler: (Long) -> Unit = { received += it }

    @After
    fun tearDown() {
        TimerFadeRequests.unregister(handler)
    }

    private fun alarmIntent(end: Long?) = Intent(SleepTimerScheduler.ACTION_BEGIN_TIMER_FADE).apply {
        if (end != null) putExtra(SleepTimerScheduler.EXTRA_END, end)
    }

    @Test
    fun doesNothingWhenThePlaybackServiceIsNotRunning() {
        SleepTimerReceiver().onReceive(context, alarmIntent(901_000L))

        assertNull(shadowOf(context).nextStartedService)
        assertTrue(received.isEmpty())
    }

    @Test
    fun handsTheEndToTheRunningService() {
        TimerFadeRequests.register(handler)

        SleepTimerReceiver().onReceive(context, alarmIntent(901_000L))

        assertEquals(listOf(901_000L), received)
        assertNull(shadowOf(context).nextStartedService)
    }

    @Test
    fun ignoresAnAlarmWithoutAnEnd() {
        TimerFadeRequests.register(handler)

        SleepTimerReceiver().onReceive(context, alarmIntent(null))

        assertTrue(received.isEmpty())
    }

    @Test
    fun stopsDeliveringOnceTheServiceUnregisters() {
        TimerFadeRequests.register(handler)
        TimerFadeRequests.unregister(handler)

        SleepTimerReceiver().onReceive(context, alarmIntent(901_000L))

        assertTrue(received.isEmpty())
    }
}
