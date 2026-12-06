package io.github.thomasguillot.whitenoise.timer

import android.app.AlarmManager
import android.content.Context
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
    private lateinit var context: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var scheduler: SleepTimerScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        scheduler = SleepTimerScheduler(context)
    }

    @Test
    fun schedulesDozeSafeAlarmAtFadeStart() {
        scheduler.schedule(901_000L)

        val alarm = shadowOf(alarmManager).peekNextScheduledAlarm()!!
        assertEquals(AlarmManager.ELAPSED_REALTIME_WAKEUP, alarm.type)
        assertEquals(841_000L, alarm.triggerAtMs)
        assertTrue(alarm.allowWhileIdle)
    }

    @Test
    fun alarmBroadcastsExplicitIntentWithEnd() {
        scheduler.schedule(901_000L)

        val alarm = shadowOf(alarmManager).peekNextScheduledAlarm()!!
        val intent = shadowOf(alarm.operation).savedIntent
        assertEquals("io.github.thomasguillot.whitenoise.BEGIN_TIMER_FADE", intent.action)
        assertEquals(context.packageName, intent.`package`)
        assertEquals(901_000L, intent.getLongExtra("end", -1L))
        assertTrue(shadowOf(alarm.operation).isBroadcastIntent)
    }

    @Test
    fun cancelLeavesNoAlarm() {
        scheduler.schedule(901_000L)
        scheduler.cancel()

        assertNull(shadowOf(alarmManager).peekNextScheduledAlarm())
    }

    @Test
    fun schedulingTwiceKeepsOnlyTheSecond() {
        scheduler.schedule(901_000L)
        scheduler.schedule(1_801_000L)

        val alarms = shadowOf(alarmManager).scheduledAlarms
        assertEquals(1, alarms.size)
        assertEquals(1_741_000L, alarms[0].triggerAtMs)
    }
}
