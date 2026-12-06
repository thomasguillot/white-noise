package io.github.thomasguillot.whitenoise.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

class SleepTimerScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(endElapsed: Long) {
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            TimerPolicy.fadeStartAt(endElapsed),
            pendingIntent(endElapsed),
        )
    }

    fun cancel() {
        alarmManager.cancel(pendingIntent(0L))
    }

    private fun pendingIntent(endElapsed: Long): PendingIntent {
        val intent = Intent(ACTION_BEGIN_TIMER_FADE)
            .setClass(context, SleepTimerReceiver::class.java)
            .putExtra(EXTRA_END, endElapsed)
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    companion object {
        const val ACTION_BEGIN_TIMER_FADE = "io.github.thomasguillot.whitenoise.BEGIN_TIMER_FADE"
        const val EXTRA_END = "end"
    }
}
