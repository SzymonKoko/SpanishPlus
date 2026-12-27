package io.github.szymonkoko.spanishplus.domain.preferences

import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>

    /** @throws IllegalArgumentException if [minutes] is not one of [UserPreferences.DAILY_GOAL_OPTIONS]. */
    suspend fun setDailyGoalMinutes(minutes: Int)

    suspend fun setShowsMotivation(shown: Boolean)
}
