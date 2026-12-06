package io.github.thomasguillot.whitenoise.ui

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import io.github.thomasguillot.whitenoise.settings.Appearance
import io.github.thomasguillot.whitenoise.settings.SettingsRepository
import io.github.thomasguillot.whitenoise.settings.Sound
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val timerEnd = MutableStateFlow<Long?>(null)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(store: DataStore<Preferences> = FakeStore()): MainViewModel {
        val viewModel = MainViewModel(SettingsRepository(store), MutableStateFlow(true), timerEnd) { testScheduler.currentTime }
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    @Test
    fun appearanceFlowStartsWithTheStoredValueNotTheDefault() = runTest(dispatcher) {
        val store = FakeStore()
        SettingsRepository(store).setAppearance(Appearance.DARK)
        val viewModel = viewModel(store)
        val seen = mutableListOf<Appearance>()
        backgroundScope.launch { viewModel.appearance.collect { seen += it } }
        runCurrent()
        assertEquals(listOf(Appearance.DARK), seen)

        SettingsRepository(store).setSound(Sound.PINK)
        runCurrent()
        assertEquals(listOf(Appearance.DARK), seen)
    }

    @Test
    fun countdownTicksEachSecondUntilTheTimerEnds() = runTest(dispatcher) {
        val viewModel = viewModel()
        assertNull(viewModel.state.value.countdown)

        timerEnd.value = testScheduler.currentTime + 90_000L
        runCurrent()
        assertEquals("1:30", viewModel.state.value.countdown)

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals("1:29", viewModel.state.value.countdown)

        advanceTimeBy(29_000L)
        runCurrent()
        assertEquals("1:00", viewModel.state.value.countdown)

        timerEnd.value = null
        runCurrent()
        assertNull(viewModel.state.value.countdown)
    }

    @Test
    fun choicesAreStored() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.setSound(Sound.BROWN)
        viewModel.setAppearance(Appearance.DARK)
        advanceUntilIdle()

        assertEquals(Sound.BROWN, viewModel.state.value.settings.sound)
        assertEquals(Appearance.DARK, viewModel.state.value.settings.appearance)
    }

    @Test
    fun aFailedWriteLeavesTheScreenAsItWas() = runTest(dispatcher) {
        val viewModel = viewModel(FakeStore(failWrites = true))

        viewModel.setSound(Sound.BROWN)
        advanceUntilIdle()

        assertEquals(Sound.WHITE, viewModel.state.value.settings.sound)
    }

    private class FakeStore(private val failWrites: Boolean = false) : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())

        override val data: Flow<Preferences> = state

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            if (failWrites) throw IOException("disk full")
            return transform(state.value).also { state.value = it }
        }
    }
}
