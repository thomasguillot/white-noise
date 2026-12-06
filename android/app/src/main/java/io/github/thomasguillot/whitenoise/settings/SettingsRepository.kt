package io.github.thomasguillot.whitenoise.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<Settings> = dataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map { prefs ->
        Settings(
            sound = Sound.fromKey(prefs[SOUND]),
            timer = SleepTimer.fromName(prefs[TIMER]),
            appearance = Appearance.fromName(prefs[APPEARANCE]),
        )
    }

    suspend fun setSound(s: Sound) {
        dataStore.edit { it[SOUND] = s.key }
    }

    suspend fun setTimer(t: SleepTimer) {
        dataStore.edit { it[TIMER] = t.name }
    }

    suspend fun setAppearance(a: Appearance) {
        dataStore.edit { it[APPEARANCE] = a.name }
    }

    private companion object {
        val SOUND = stringPreferencesKey("sound")
        val TIMER = stringPreferencesKey("timer")
        val APPEARANCE = stringPreferencesKey("appearance")
    }
}
