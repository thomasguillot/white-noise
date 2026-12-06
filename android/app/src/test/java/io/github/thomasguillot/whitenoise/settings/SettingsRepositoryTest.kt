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
        repository.setSound(Sound.FAN)
        repository.setTimer(SleepTimer.MIN_30)
        repository.setAppearance(Appearance.DARK)
        assertEquals(Settings(Sound.FAN, SleepTimer.MIN_30, Appearance.DARK), repository.settings.first())
    }

    @Test
    fun unknownStoredValuesFallBackToDefaults() = runBlocking {
        dataStore.edit {
            it[stringPreferencesKey("sound")] = "rain"
            it[stringPreferencesKey("timer")] = "MIN_99"
            it[stringPreferencesKey("appearance")] = "SEPIA"
        }
        assertEquals(Settings(), repository.settings.first())
    }

    @Test
    fun enumLookupsHandleNull() {
        assertEquals(Sound.BROWN, Sound.fromKey(null))
        assertEquals(SleepTimer.OFF, SleepTimer.fromName(null))
        assertEquals(Appearance.SYSTEM, Appearance.fromName(null))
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
