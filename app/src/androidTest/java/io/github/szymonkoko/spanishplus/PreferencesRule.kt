package io.github.szymonkoko.spanishplus

import androidx.datastore.preferences.core.edit
import androidx.test.platform.app.InstrumentationRegistry
import io.github.szymonkoko.spanishplus.data.preferences.userPreferencesDataStore
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/** Starts and ends with the default settings. Give it a lower order than the Compose rule. */
class PreferencesRule : ExternalResource() {
    private val store =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext.userPreferencesDataStore

    override fun before() = clear()

    override fun after() = clear()

    private fun clear() {
        runBlocking { store.edit { it.clear() } }
    }
}
