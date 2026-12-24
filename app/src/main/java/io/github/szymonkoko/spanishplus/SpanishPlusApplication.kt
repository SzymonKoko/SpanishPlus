package io.github.szymonkoko.spanishplus

import android.app.Application
import io.github.szymonkoko.spanishplus.data.preferences.DataStoreUserPreferencesRepository
import io.github.szymonkoko.spanishplus.data.preferences.userPreferencesDataStore
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository

/** Owns the app-wide dependencies. Plain constructor wiring is enough at this size. */
class SpanishPlusApplication : Application() {
    val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(userPreferencesDataStore)
    }
}
