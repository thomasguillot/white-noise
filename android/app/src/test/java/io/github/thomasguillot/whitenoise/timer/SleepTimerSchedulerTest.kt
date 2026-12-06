package io.github.thomasguillot.whitenoise.timer

import android.app.AlarmManager
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SleepTimerSchedulerTest {
    private lateinit var context: Application
    private lateinit var alarmManager: AlarmManager
    private lateinit var scheduler: SleepTimerScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        scheduler = SleepTimerScheduler(context)
    }

    private fun fireNextAlarm(): Intent {
        val shadow = shadowOf(alarmManager)
        shadow.fireAlarm(shadow.peekNextScheduledAlarm()!!)
        return shadowOf(context).broadcastIntents.last()
    }

    @Test
    fun aChainAlarmIsDozeSafeAndFiresAtTheGivenTime() {
        scheduler.schedule(endElapsed = 43_201_000L, atElapsed = 21_571_000L)

        val alarm = shadowOf(alarmManager).peekNextScheduledAlarm()!!
        assertEquals(AlarmManager.ELAPSED_REALTIME_WAKEUP, alarm.getType())
        assertEquals(21_571_000L, alarm.triggerAtMs)
        assertTrue(alarm.isAllowWhileIdle)
    }

    @Test
    fun alarmBroadcastsExplicitIntentWithEnd() {
        scheduler.schedule(endElapsed = 43_201_000L, atElapsed = 21_571_000L)

        val intent = fireNextAlarm()
        assertEquals("io.github.thomasguillot.whitenoise.TIMER_ALARM", intent.action)
        assertEquals(ComponentName(context, SleepTimerReceiver::class.java), intent.component)
        assertEquals(43_201_000L, intent.getLongExtra("end", -1L))
    }

    @Test
    fun cancelLeavesNoAlarm() {
        scheduler.schedule(endElapsed = 1_801_000L, atElapsed = 871_000L)
        scheduler.cancel()

        assertNull(shadowOf(alarmManager).peekNextScheduledAlarm())
    }

    @Test
    fun schedulingTwiceKeepsOnlyTheSecond() {
        scheduler.schedule(endElapsed = 1_801_000L, atElapsed = 871_000L)
        scheduler.schedule(endElapsed = 3_601_000L, atElapsed = 1_771_000L)

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(1_771_000L, alarms[0].triggerAtMs)
        assertEquals(3_601_000L, fireNextAlarm().getLongExtra("end", -1L))
    }
}
