package io.github.szymonkoko.spanishplus.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: UserPreferencesRepository,
) : ViewModel() {

    /** Null until the stored preferences are read, so the UI never flashes a wrong default. */
    val preferences: StateFlow<UserPreferences?> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onDailyGoalSelected(minutes: Int) {
        viewModelScope.launch { repository.setDailyGoalMinutes(minutes) }
    }

    companion object {
        fun factory(repository: UserPreferencesRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { SettingsViewModel(repository) } }
    }
}
