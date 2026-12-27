package io.github.szymonkoko.spanishplus.domain.preferences

import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeUserPreferencesRepository(initial: UserPreferences = UserPreferences()) : UserPreferencesRepository {
    override val preferences = MutableStateFlow(initial)

    /** Thrown by every write while it is set, like a full disk. */
    var writeError: Exception? = null

    override suspend fun setDailyGoalMinutes(minutes: Int) {
        writeError?.let { throw it }
        preferences.value = preferences.value.copy(dailyGoalMinutes = minutes)
    }

    override suspend fun setShowsMotivation(shown: Boolean) {
        writeError?.let { throw it }
        preferences.value = preferences.value.copy(showsMotivation = shown)
    }
}
