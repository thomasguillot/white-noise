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
        settle()
    }

    private fun changeTimer(timer: SleepTimer) {
        runBlocking { repository.setTimer(timer) }
        settle()
    }

    private fun settle() {
        repeat(30) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun advance(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun nextAlarm() =
        shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).peekNextScheduledAlarm()

    private fun timerWakeLock(): PowerManager.WakeLock? =
        ShadowPowerManager.getLatestWakeLock()?.takeIf { shadowOf(it).tag == "WhiteNoise:timer" }

    @Test
    fun playStartsAFullTimerWithAWakeLockAndABackupAlarm() {
        start(SleepTimer.MIN_15)
        val now = SystemClock.elapsedRealtime()

        player.play()

        val end = now + 15 * 60_000L
        assertTrue(PlaybackStatus.isPlaying.value)
        assertEquals(end, PlaybackStatus.timerEnd.value)
        assertEquals(end - 60_000L, nextAlarm()!!.triggerAtMs)
        assertTrue(timerWakeLock()!!.isHeld)
    }

    @Test
    fun withoutATimerNoTimerWakeLockIsHeld() {
        start(SleepTimer.OFF)

        player.play()

        assertTrue(PlaybackStatus.isPlaying.value)
        assertNull(PlaybackStatus.timerEnd.value)
        assertNull(nextAlarm())
        assertFalse(timerWakeLock()?.isHeld ?: false)
    }

    @Test
    fun pauseFadesOutThenPausesAndCancelsTheTimer() {
        start(SleepTimer.MIN_15)
        player.play()
        advance(2_000)
        val wakeLock = timerWakeLock()!!

        player.pause()

        assertFalse(PlaybackStatus.isPlaying.value)
        assertNull(PlaybackStatus.timerEnd.value)
        assertNull(nextAlarm())
        assertFalse(wakeLock.isHeld)
        assertTrue(player.playWhenReady)

        advance(400)
        assertFalse(player.playWhenReady)
        assertEquals(0f, player.volume)
    }

    @Test
    fun playFadesIn() {
        start(SleepTimer.OFF)

        player.play()
        assertEquals(0f, player.volume)

        advance(1_000)
        assertEquals(0.5f, player.volume, 0.01f)

        advance(1_000)
        assertEquals(1f, player.volume)
    }

    @Test
    fun timerFadesOverTheFinalMinuteThenStopsTheService() {
        start(SleepTimer.MIN_15)
        player.play()
        val wakeLock = timerWakeLock()!!

        advance(14 * 60_000L + 30_000L)
        assertEquals(0.5f, player.volume, 0.01f)
        assertTrue(PlaybackStatus.isPlaying.value)

        advance(31_000L)
        assertFalse(player.playWhenReady)
        assertFalse(PlaybackStatus.isPlaying.value)
        assertNull(PlaybackStatus.timerEnd.value)
        assertFalse(wakeLock.isHeld)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test
    fun anAlarmForAnotherTimerIsIgnored() {
        start(SleepTimer.MIN_15)
        player.play()
        advance(2_000)

        TimerFadeRequests.deliver(SystemClock.elapsedRealtime() + 30_000L)
        advance(60_000L)

        assertEquals(1f, player.volume)
        assertTrue(PlaybackStatus.isPlaying.value)
        assertTrue(player.playWhenReady)
    }

    @Test
    fun aRepeatedAlarmDuringTheFadeChangesNothing() {
        start(SleepTimer.MIN_15)
        player.play()
        advance(2_000)
        val end = PlaybackStatus.timerEnd.value!!

        advance(end - 30_000L - SystemClock.elapsedRealtime())
        TimerFadeRequests.deliver(end)
        TimerFadeRequests.deliver(end)
        advance(10_000L)

        assertEquals(20_000f / 60_000f, player.volume, 0.01f)
        assertTrue(PlaybackStatus.isPlaying.value)
    }

    @Test
    fun offDuringTheFinalMinuteRestoresFullVolume() {
        start(SleepTimer.MIN_15)
        player.play()
        advance(14 * 60_000L + 30_000L)
        val wakeLock = timerWakeLock()!!

        changeTimer(SleepTimer.OFF)

        assertEquals(1f, player.volume)
        assertNull(PlaybackStatus.timerEnd.value)
        assertFalse(wakeLock.isHeld)
        assertTrue(PlaybackStatus.isPlaying.value)
    }

    @Test
    fun aNewTimerDuringTheFinalMinuteRestartsFromNow() {
        start(SleepTimer.MIN_15)
        player.play()
        advance(14 * 60_000L + 30_000L)

        changeTimer(SleepTimer.MIN_30)

        assertEquals(1f, player.volume)
        assertEquals(SystemClock.elapsedRealtime() + 30 * 60_000L, PlaybackStatus.timerEnd.value)
        assertTrue(timerWakeLock()!!.isHeld)
    }

    @Test
    fun permanentFocusLossStopsTheService() {
        start(SleepTimer.MIN_15)
        player.play()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val request = awaitFocusRequest(audioManager)

        request.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        settle()

        assertFalse(player.playWhenReady)
        assertFalse(PlaybackStatus.isPlaying.value)
        assertNull(PlaybackStatus.timerEnd.value)
        assertEquals(Player.STATE_IDLE, player.playbackState)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    private fun awaitFocusRequest(audioManager: AudioManager): ShadowAudioManager.AudioFocusRequest {
        repeat(20) {
            settle()
            shadowOf(audioManager).lastAudioFocusRequest?.let { return it }
        }
        throw AssertionError("no audio focus request")
    }
}
