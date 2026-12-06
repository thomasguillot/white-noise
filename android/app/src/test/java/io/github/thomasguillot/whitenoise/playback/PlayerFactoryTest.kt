package io.github.thomasguillot.whitenoise.playback

import android.content.Context
import android.media.AudioManager
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import io.github.thomasguillot.whitenoise.settings.Sound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAudioManager

@RunWith(RobolectricTestRunner::class)
class PlayerFactoryTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun audioAttributesAreMediaMusic() {
        val attributes = PlayerFactory.audioAttributes()

        assertEquals(C.USAGE_MEDIA, attributes.usage)
        assertEquals(C.AUDIO_CONTENT_TYPE_MUSIC, attributes.contentType)
    }

    @Test
    fun offloadIsEnabledOnlyWhenGapless() {
        val preferences = PlayerFactory.offloadPreferences()

        assertEquals(AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED, preferences.audioOffloadMode)
        assertTrue(preferences.isGaplessSupportRequired)
    }

    @Test
    fun createdPlayerLoopsWithMediaAttributesAndOffload() {
        val player = PlayerFactory.create(context)
        try {
            assertEquals(Player.REPEAT_MODE_ONE, player.repeatMode)
            assertEquals(PlayerFactory.audioAttributes(), player.audioAttributes)
            assertEquals(
                PlayerFactory.offloadPreferences(),
                player.trackSelectionParameters.audioOffloadPreferences,
            )
        } finally {
            player.release()
        }
    }

    @Test
    fun createdPlayerRequestsAudioFocusOnPlay() {
        val player = PlayerFactory.create(context)
        try {
            player.setMediaItem(PlayerFactory.mediaItemFor(context, Sound.BROWN))
            player.prepare()
            player.play()

            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val request = awaitFocusRequest(audioManager)
            assertNotNull(request)
            assertEquals(AudioManager.AUDIOFOCUS_GAIN, request!!.durationHint)
        } finally {
            player.release()
        }
    }

    private fun awaitFocusRequest(audioManager: AudioManager): ShadowAudioManager.AudioFocusRequest? {
        repeat(200) {
            shadowOf(context.mainLooper).idle()
            shadowOf(audioManager).lastAudioFocusRequest?.let { return it }
            Thread.sleep(10)
        }
        return null
    }

    @Test
    fun loopingPlayerTurnsOffStuckPlayingDetection() {
        val builder = ExoPlayer.Builder(context)
        PlayerFactory.create(context, builder).release()

        assertEquals(Int.MAX_VALUE, builder.intField("stuckPlayingDetectionTimeoutMs"))
        assertEquals(Int.MAX_VALUE, builder.intField("stuckPlayingNotEndingTimeoutMs"))
    }

    private fun ExoPlayer.Builder.intField(name: String): Int =
        ExoPlayer.Builder::class.java.getDeclaredField(name).apply { isAccessible = true }.getInt(this)

    @Test
    fun mediaItemPointsAtTheRawLoop() {
        val item = PlayerFactory.mediaItemFor(context, Sound.BROWN)

        assertTrue(item.localConfiguration!!.uri.toString().endsWith("/raw/brown"))
        assertEquals("android.resource", item.localConfiguration!!.uri.scheme)
        assertEquals("White Noise", item.mediaMetadata.title.toString())
        assertEquals("Brown", item.mediaMetadata.artist.toString())
    }
}
