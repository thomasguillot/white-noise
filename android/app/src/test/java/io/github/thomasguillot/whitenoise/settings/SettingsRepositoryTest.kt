package io.github.thomasguillot.whitenoise.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.io.File
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: SettingsRepository

    @Before
    fun setUp() {
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            produceFile = { File(tempFolder.root, "settings.preferences_pb") },
        )
        repository = SettingsRepository(dataStore)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun freshStoreEmitsDefaults() = runBlocking {
        assertEquals(Settings(), repository.settings.first())
    }

    @Test
    fun savedValuesReadBack() = runBlocking {
        repository.setSound(Sound.BROWN)
        repository.setTimer(SleepTimer.MIN_30)
        repository.setAppearance(Appearance.DARK)
        assertEquals(Settings(Sound.BROWN, SleepTimer.MIN_30, Appearance.DARK), repository.settings.first())
    }

    @Test
    fun unknownStoredValuesFallBackToDefaults() = runBlocking {
        dataStore.edit {
            it[stringPreferencesKey("sound")] = "rain"
            it[stringPreferencesKey("timer")] = "99"
            it[stringPreferencesKey("appearance")] = "SEPIA"
        }
        assertEquals(Settings(), repository.settings.first())
    }

    @Test
    fun enumLookupsHandleNull() {
        assertEquals(Sound.WHITE, Sound.fromKey(null))
        assertEquals(Sound.WHITE, Sound.fromKey("fan"))
        assertEquals(listOf(Sound.WHITE, Sound.PINK, Sound.BROWN), Sound.entries)
        assertEquals(SleepTimer.OFF, SleepTimer.fromKey(null))
        assertEquals(Appearance.SYSTEM, Appearance.fromName(null))
    }

    @Test
    fun timerIsStoredByKey() = runBlocking {
        repository.setTimer(SleepTimer.HOUR_12)
        assertEquals("720", dataStore.data.first()[stringPreferencesKey("timer")])
        assertEquals(SleepTimer.HOUR_12, repository.settings.first().timer)
    }

    @Test
    fun timerOptionsRunFromOffToTwelveHours() {
        assertEquals(
            listOf("OFF", "MIN_30", "HOUR_1", "HOUR_2", "HOUR_4", "HOUR_8", "HOUR_12"),
            SleepTimer.entries.map { it.name },
        )
        assertEquals(listOf(null, 30, 60, 120, 240, 480, 720), SleepTimer.entries.map { it.minutes })
        assertEquals(listOf("off", "30", "60", "120", "240", "480", "720"), SleepTimer.entries.map { it.key })
        SleepTimer.entries.forEach { assertEquals(it, SleepTimer.fromKey(it.key)) }
    }

    @Test
    fun retiredAndUnknownTimerKeysReadAsOff() {
        assertEquals(SleepTimer.OFF, SleepTimer.fromKey("MIN_15"))
        assertEquals(SleepTimer.OFF, SleepTimer.fromKey("15"))
        assertEquals(SleepTimer.OFF, SleepTimer.fromKey("HOUR_1"))
        assertEquals(SleepTimer.OFF, SleepTimer.fromKey("garbage"))
    }

    @Test
    fun stepMovesOneOptionAndClampsAtBothEnds() {
        assertEquals(SleepTimer.MIN_30, SleepTimer.OFF.step(1))
        assertEquals(SleepTimer.HOUR_4, SleepTimer.HOUR_8.step(-1))
        assertEquals(SleepTimer.OFF, SleepTimer.OFF.step(-1))
        assertEquals(SleepTimer.HOUR_12, SleepTimer.HOUR_12.step(1))
        assertEquals(SleepTimer.HOUR_12, SleepTimer.OFF.step(Int.MAX_VALUE))
        assertEquals(SleepTimer.OFF, SleepTimer.HOUR_12.step(Int.MIN_VALUE))
        assertEquals(SleepTimer.HOUR_2, SleepTimer.HOUR_2.step(0))
    }

    @Test
    fun corruptFileReadsAsDefaults() = runBlocking {
        File(tempFolder.root, "settings.preferences_pb").writeBytes(byteArrayOf(1, 2, 3, 99, 42))
        assertEquals(Settings(), repository.settings.first())
    }

    @Test
    fun readErrorsFallBackToDefaults() = runBlocking {
        val failing = object : DataStore<Preferences> {
            override val data = flow<Preferences> { throw IOException("read failed") }
            override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = emptyPreferences()
        }
        assertEquals(Settings(), SettingsRepository(failing).settings.first())
    }
}
