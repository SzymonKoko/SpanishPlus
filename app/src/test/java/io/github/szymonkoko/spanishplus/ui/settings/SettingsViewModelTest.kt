package io.github.szymonkoko.spanishplus.ui.settings

import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private var writeError: Exception? = null
    private val repository = object : UserPreferencesRepository {
        override val preferences = MutableStateFlow(UserPreferences())
        override suspend fun setDailyGoalMinutes(minutes: Int) {
            writeError?.let { throw it }
            preferences.value = UserPreferences(dailyGoalMinutes = minutes)
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `selecting a goal saves it and updates the state`() = runTest {
        val viewModel = SettingsViewModel(repository)
        assertNull(viewModel.preferences.value)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.preferences.collect {} }
        assertEquals(30, viewModel.preferences.value?.dailyGoalMinutes)

        viewModel.onDailyGoalSelected(20)

        assertEquals(20, repository.preferences.value.dailyGoalMinutes)
        assertEquals(20, viewModel.preferences.value?.dailyGoalMinutes)
    }

    @Test
    fun `a failed save keeps the stored goal and can be retried`() = runTest {
        val viewModel = SettingsViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.preferences.collect {} }

        writeError = IOException("No space left on device")
        viewModel.onDailyGoalSelected(20)
        assertEquals(30, viewModel.preferences.value?.dailyGoalMinutes)
        assertNotNull(viewModel.saveFailure.value)

        writeError = null
        viewModel.onDailyGoalSelected(20)
        assertNull(viewModel.saveFailure.value)
        assertEquals(20, viewModel.preferences.value?.dailyGoalMinutes)
    }
}
