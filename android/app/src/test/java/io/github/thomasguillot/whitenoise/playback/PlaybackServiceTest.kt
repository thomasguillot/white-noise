package io.github.thomasguillot.whitenoise.playback

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.test.core.app.ApplicationProvider
import io.github.thomasguillot.whitenoise.settings.SettingsRepository
import io.github.thomasguillot.whitenoise.settings.SleepTimer
import io.github.thomasguillot.whitenoise.settings.Sound
import io.github.thomasguillot.whitenoise.settings.settingsDataStore
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.shadows.ShadowAudioManager
import org.robolectric.shadows.ShadowPowerManager

@RunWith(RobolectricTestRunner::class)
class PlaybackServiceTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val repository = SettingsRepository(context.settingsDataStore)
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private lateinit var service: ServiceController<PlaybackService>
    private lateinit var player: Player

    @Before
    fun setUp() {
        PlaybackService.playerBuilder = {
            ExoPlayer.Builder(it)
                .setStuckBufferingDetectionTimeoutMs(Int.MAX_VALUE)
                .setStuckPlayingDetectionTimeoutMs(Int.MAX_VALUE)
                .setStuckPlayingNotEndingTimeoutMs(Int.MAX_VALUE)
                .setStuckSuppressedDetectionTimeoutMs(Int.MAX_VALUE)
        }
    }

    @After
    fun tearDown() {
        service.destroy()
        PlaybackService.playerBuilder = { ExoPlayer.Builder(it) }
    }

    private fun start(timer: SleepTimer) {
        runBlocking {
            repository.setSound(Sound.BROWN)
            repository.setTimer(timer)
        }
        service = Robolectric.buildService(PlaybackService::class.java).create()
        val controller = MediaSession.ControllerInfo.createTestOnlyControllerInfo(
            context.packageName, 0, Process.myUid(), 0, 0, false, Bundle.EMPTY, false,
        )
        player = service.get().onGetSession(controller).player
        awaitUntil("settings to load") { service.get().loadedSettings?.timer == timer }
    }

    private fun changeTimer(timer: SleepTimer) {
        runBlocking { repository.setTimer(timer) }
        awaitUntil("the timer change to arrive") { service.get().loadedSettings?.timer == timer }
    }

    private fun awaitUntil(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            if (System.nanoTime() > deadline) throw AssertionError("timed out waiting for $what")
            Thread.sleep(5)
        }
    }

    private fun idleFor(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun advance(ms: Long) {
        val target = SystemClock.elapsedRealtime() + ms
        while (true) {
            val alarm = nextAlarm() ?: break
            if (alarm.triggerAtMs > target) break
            idleFor(alarm.triggerAtMs - SystemClock.elapsedRealtime())
            if (nextAlarm() === alarm) fireNextAlarm()
        }
        idleFor(target - SystemClock.elapsedRealtime())
    }

    private fun fireNextAlarm() {
        shadowOf(alarmManager).fireAlarm(nextAlarm()!!)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun nextAlarm() = shadowOf(alarmManager).peekNextScheduledAlarm()

    private fun timerWakeLock(): PowerManager.WakeLock =
        ShadowPowerManager.getLatestWakeLock()!!.also { assertEquals("WhiteNoise:timer", shadowOf(it).tag) }

    @Test
    fun aTwelveHourTimerHoldsNoWakeLockAndSchedulesItsFirstAlarmHalfwayToTheFade() {
        start(SleepTimer.HOUR_12)
        val now = SystemClock.elapsedRealtime()

        player.play()

        val end = now + 12 * HOUR
        assertTrue(PlaybackStatus.isPlaying.value)
        assertEquals(end, PlaybackStatus.timerEnd.value)
        assertEquals(1, shadowOf(alarmManager).scheduledAlarms.size)
        assertEquals(now + 5 * HOUR + 59 * MINUTE + 45_000L, nextAlarm()!!.triggerAtMs)
        assertFalse(timerWakeLock().isHeld)
    }

    @Test
    fun aThirtyMinuteTimerHoldsNoWakeLockUntilItsFirstAlarm() {
        start(SleepTimer.MIN_30)
        val now = SystemClock.elapsedRealtime()

        player.play()

        assertEquals(now + 30 * MINUTE, PlaybackStatus.timerEnd.value)
        assertEquals(now + 14 * MINUTE + 52_500L, nextAlarm()!!.triggerAtMs)
        assertFalse(timerWakeLock().isHeld)
    }

    @Test
    fun anAlarmFarFromTheFadeSchedulesTheNextHalfwayWithoutAWakeLock() {
        start(SleepTimer.HOUR_12)
        player.play()
        val first = nextAlarm()!!.triggerAtMs
        val fadeStart = PlaybackStatus.timerEnd.value!! - 30_000L

        idleFor(first - SystemClock.elapsedRealtime())
        fireNextAlarm()

        assertEquals(first + (fadeStart - first) / 2, nextAlarm()!!.triggerAtMs)
        assertEquals(1, shadowOf(alarmManager).scheduledAlarms.size)
        assertFalse(timerWakeLock().isHeld)
    }

    @Test
    fun anAlarmWithinTwentyMinutesOfTheFadeHoldsTheWakeLock() {
        start(SleepTimer.MIN_30)
        player.play()
        val end = PlaybackStatus.timerEnd.value!!

        advance(14 * MINUTE + 52_500L)

        assertTrue(timerWakeLock().isHeld)
        assertEquals(end - 15_000L, nextAlarm()!!.triggerAtMs)
        assertEquals(1f, player.volume)
    }

    @Test
    fun withoutATimerNoTimerWakeLockIsHeld() {
        start(SleepTimer.OFF)

        player.play()

        assertTrue(PlaybackStatus.isPlaying.value)
        assertNull(PlaybackStatus.timerEnd.value)
        assertNull(nextAlarm())
        assertFalse(timerWakeLock().isHeld)
    }

    @Test
    fun pauseFadesOutThenPausesAndCancelsTheTimer() {
        start(SleepTimer.MIN_30)
        player.play()
        advance(15 * MINUTE)
        val wakeLock = timerWakeLock()
        assertTrue(wakeLock.isHeld)

        player.pause()

        assertFalse(PlaybackStatus.isPlaying.value)
        assertNull(PlaybackStatus.timerEnd.value)
        assertNull(nextAlarm())
        assertFalse(wakeLock.isHeld)
        assertTrue(player.playWhenReady)

        idleFor(400)
        assertFalse(player.playWhenReady)
        assertEquals(0f, player.volume)
    }

    @Test
    fun playFadesIn() {
        start(SleepTimer.OFF)

        player.play()
        assertEquals(0f, player.volume)

        idleFor(1_000)
        assertEquals(0.5f, player.volume, 0.01f)

        idleFor(1_000)
        assertEquals(1f, player.volume)
    }

    @Test
    fun aThirtyMinuteTimerFadesAlongTheCurveOverFifteenSecondsThenStopsTheService() {
        start(SleepTimer.MIN_30)
        player.play()

        advance(29 * MINUTE + 45_000L)
        assertEquals(1f, player.volume, 0.01f)
        advance(7_500L)
        assertEquals(0.125f, player.volume, 0.01f)
        assertTrue(PlaybackStatus.isPlaying.value)
        val wakeLock = timerWakeLock()
        assertTrue(wakeLock.isHeld)

        advance(8_000L)
        assertFalse(player.playWhenReady)
        assertFalse(PlaybackStatus.isPlaying.value)
        assertNull(PlaybackStatus.timerEnd.value)
        assertFalse(wakeLock.isHeld)
        assertNull(nextAlarm())
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test
    fun aTwelveHourTimerReachesItsFadeThroughTheChainAndHoldsTheWakeLockOnlyAtTheEnd() {
        start(SleepTimer.HOUR_12)
        player.play()

        advance(12 * HOUR - 22 * MINUTE)
        assertFalse(timerWakeLock().isHeld)
        assertEquals(1f, player.volume)

        advance(21 * MINUTE + 30_000L)
        assertTrue(timerWakeLock().isHeld)
        assertEquals(1f, player.volume)

        advance(15_000L)
        assertEquals(0.125f, player.volume, 0.01f)

        advance(16_000L)
        assertFalse(player.playWhenReady)
        assertFalse(timerWakeLock().isHeld)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test
    fun aLateAlarmStartsAShorterFadeAtOnce() {
        start(SleepTimer.MIN_30)
        player.play()

        idleFor(29 * MINUTE + 50_000L)
        assertEquals(1f, player.volume)

        fireNextAlarm()
        assertEquals(8f / 27f, player.volume, 0.01f)
        assertTrue(timerWakeLock().isHeld)

        idleFor(11_000L)
        assertFalse(player.playWhenReady)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test
    fun anAlarmForAnotherTimerIsIgnored() {
        start(SleepTimer.MIN_30)
        player.play()
        idleFor(2_000)
        val alarm = nextAlarm()!!.triggerAtMs

        TimerFadeRequests.deliver(SystemClock.elapsedRealtime() + 30_000L)
        idleFor(60_000L)

        assertEquals(1f, player.volume)
        assertTrue(PlaybackStatus.isPlaying.value)
        assertTrue(player.playWhenReady)
        assertFalse(timerWakeLock().isHeld)
        assertEquals(alarm, nextAlarm()!!.triggerAtMs)
    }

    @Test
    fun aRepeatedAlarmDuringTheFadeChangesNothing() {
        start(SleepTimer.MIN_30)
        player.play()
        val end = PlaybackStatus.timerEnd.value!!

        advance(end - 15_000L - SystemClock.elapsedRealtime())
        TimerFadeRequests.deliver(end)
        TimerFadeRequests.deliver(end)
        idleFor(5_000L)

        assertEquals(8f / 27f, player.volume, 0.01f)
        assertTrue(PlaybackStatus.isPlaying.value)
    }

    @Test
    fun offDuringTheFadeRestoresFullVolume() {
        start(SleepTimer.MIN_30)
        player.play()
        advance(29 * MINUTE + 52_500L)
        assertEquals(0.125f, player.volume, 0.01f)
        val wakeLock = timerWakeLock()
        assertTrue(wakeLock.isHeld)

        changeTimer(SleepTimer.OFF)

        assertEquals(0.125f, player.volume, 0.01f)
        assertNull(PlaybackStatus.timerEnd.value)
        assertNull(nextAlarm())
        assertFalse(wakeLock.isHeld)
        assertTrue(PlaybackStatus.isPlaying.value)

        idleFor(50)
        assertEquals(0.5625f, player.volume, 0.01f)
        idleFor(50)
        assertEquals(1f, player.volume)
        idleFor(1_000)
        assertEquals(1f, player.volume)
    }

    @Test
    fun aNewTimerDuringTheFadeRestartsFromNowWithoutAWakeLock() {
        start(SleepTimer.MIN_30)
        player.play()
        advance(29 * MINUTE + 52_500L)
        assertEquals(0.125f, player.volume, 0.01f)

        changeTimer(SleepTimer.HOUR_1)

        val now = SystemClock.elapsedRealtime()
        assertEquals(now + HOUR, PlaybackStatus.timerEnd.value)
        assertEquals(now + 29 * MINUTE + 45_000L, nextAlarm()!!.triggerAtMs)
        assertFalse(timerWakeLock().isHeld)

        idleFor(100)
        assertEquals(1f, player.volume)
    }

    @Test
    fun pausingHoldsTheFadeWakeLockOnlyForTheFade() {
        start(SleepTimer.OFF)
        player.play()
        idleFor(2_000)
        val fadeLock = service.get().fadeWakeLock
        assertEquals("WhiteNoise:fade", shadowOf(fadeLock).tag)
        assertFalse(fadeLock.isHeld)

        player.pause()
        assertTrue(fadeLock.isHeld)

        idleFor(400)
        assertFalse(player.playWhenReady)
        assertFalse(fadeLock.isHeld)
    }

    @Test
    fun aSoundChangeHoldsTheFadeWakeLockThroughTheDip() {
        start(SleepTimer.OFF)
        player.play()
        idleFor(2_000)
        val fadeLock = service.get().fadeWakeLock

        runBlocking { repository.setSound(Sound.PINK) }
        awaitUntil("the sound change to arrive") { service.get().loadedSettings?.sound == Sound.PINK }
        assertTrue(fadeLock.isHeld)

        idleFor(400)
        assertTrue(fadeLock.isHeld)

        idleFor(400)
        assertEquals(1f, player.volume)
        assertFalse(fadeLock.isHeld)
    }

    @Test
    fun permanentFocusLossStopsTheService() {
        start(SleepTimer.MIN_30)
        player.play()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val request = awaitFocusRequest(audioManager)

        request.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        awaitUntil("the service to stop") { shadowOf(service.get()).isStoppedBySelf }

        assertFalse(player.playWhenReady)
        assertFalse(PlaybackStatus.isPlaying.value)
        assertNull(PlaybackStatus.timerEnd.value)
        assertNull(nextAlarm())
        assertEquals(Player.STATE_IDLE, player.playbackState)
    }

    private fun awaitFocusRequest(audioManager: AudioManager): ShadowAudioManager.AudioFocusRequest {
        var request: ShadowAudioManager.AudioFocusRequest? = null
        awaitUntil("an audio focus request") {
            request = shadowOf(audioManager).lastAudioFocusRequest
            request != null
        }
        return request!!
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }
}
