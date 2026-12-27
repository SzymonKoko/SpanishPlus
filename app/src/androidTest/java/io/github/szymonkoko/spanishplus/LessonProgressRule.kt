package io.github.szymonkoko.spanishplus

import androidx.test.platform.app.InstrumentationRegistry
import io.github.szymonkoko.spanishplus.data.lesson.lessonProgressDataStore
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/** Starts without lesson progress. Give it a lower order than the Compose rule. */
class LessonProgressRule : ExternalResource() {
    private val store =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext.lessonProgressDataStore

    override fun before() {
        runBlocking { store.updateData { LessonProgress() } }
    }

    fun stored(): LessonProgress = runBlocking { store.data.first() }
}
