package io.github.szymonkoko.spanishplus

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The unit tests check the content itself; this checks that the installed app can read it from its assets. */
@RunWith(AndroidJUnit4::class)
class BundledContentTest {
    private val app =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SpanishPlusApplication

    @Test
    fun catalogLoadsFromAppAssets() = runBlocking {
        val catalog = app.contentRepository.catalog()
        assertTrue(catalog.lessons.isNotEmpty())
        assertEquals("język hiszpański", (catalog.item("word.espanol") as VocabularyItem).pl)
        assertSame(catalog, app.contentRepository.catalog())
    }
}
