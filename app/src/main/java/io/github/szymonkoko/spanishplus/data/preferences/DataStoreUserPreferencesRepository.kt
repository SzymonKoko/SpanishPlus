package io.github.szymonkoko.spanishplus.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "user_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class DataStoreUserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : UserPreferencesRepository {

    override val preferences: Flow<UserPreferences> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { stored ->
            // A stored value can stop being valid when the options change between app versions.
            val goal = stored[DAILY_GOAL_MINUTES]?.takeIf { it in UserPreferences.DAILY_GOAL_OPTIONS }
            UserPreferences(
                dailyGoalMinutes = goal ?: UserPreferences.DEFAULT_DAILY_GOAL_MINUTES,
                showsMotivation = stored[SHOWS_MOTIVATION] ?: true,
            )
        }

    override suspend fun setDailyGoalMinutes(minutes: Int) {
        val validated = UserPreferences(dailyGoalMinutes = minutes)
        dataStore.edit { it[DAILY_GOAL_MINUTES] = validated.dailyGoalMinutes }
    }

    override suspend fun setShowsMotivation(shown: Boolean) {
        dataStore.edit { it[SHOWS_MOTIVATION] = shown }
    }

    internal companion object {
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val SHOWS_MOTIVATION = booleanPreferencesKey("shows_motivation")
    }
}
