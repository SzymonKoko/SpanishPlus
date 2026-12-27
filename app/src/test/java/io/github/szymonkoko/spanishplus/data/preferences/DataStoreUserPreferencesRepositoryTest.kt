package io.github.szymonkoko.spanishplus.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreUserPreferencesRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "test.preferences_pb") }

    /** Opens the store like one app process would, and closes it afterwards. */
    private suspend fun <T> withStore(block: suspend (DataStore<Preferences>) -> T): T {
        val job = Job()
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
        return try {
            block(store)
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun `first launch uses the thirty minute default`() = runTest {
        val preferences = withStore { DataStoreUserPreferencesRepository(it).preferences.first() }
        assertEquals(30, preferences.dailyGoalMinutes)
    }

    @Test
    fun `daily goal survives reopening the store`() = runTest {
        withStore { DataStoreUserPreferencesRepository(it).setDailyGoalMinutes(45) }
        val reopened = withStore { DataStoreUserPreferencesRepository(it).preferences.first() }
        assertEquals(45, reopened.dailyGoalMinutes)
    }

    @Test
    fun `motivational elements are shown until they are turned off`() = runTest {
        assertEquals(true, withStore { DataStoreUserPreferencesRepository(it).preferences.first() }.showsMotivation)
        withStore { DataStoreUserPreferencesRepository(it).setShowsMotivation(false) }
        val reopened = withStore { DataStoreUserPreferencesRepository(it).preferences.first() }
        assertEquals(UserPreferences(showsMotivation = false), reopened)
    }

    @Test
    fun `stored value that is no longer offered falls back to the default`() = runTest {
        val preferences = withStore { store ->
            store.edit { it[DataStoreUserPreferencesRepository.DAILY_GOAL_MINUTES] = 7 }
            DataStoreUserPreferencesRepository(store).preferences.first()
        }
        assertEquals(UserPreferences(), preferences)
    }

    @Test
    fun `unreadable store falls back to the default`() = runTest {
        val broken = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IOException("unreadable") }
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) =
                error("not used")
        }
        assertEquals(UserPreferences(), DataStoreUserPreferencesRepository(broken).preferences.first())
    }

    @Test
    fun `unsupported daily goal is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { UserPreferences(dailyGoalMinutes = 0) }
    }
}
