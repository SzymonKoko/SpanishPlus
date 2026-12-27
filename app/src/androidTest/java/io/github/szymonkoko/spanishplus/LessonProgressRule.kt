package io.github.szymonkoko.spanishplus

import androidx.test.platform.app.InstrumentationRegistry
import io.github.szymonkoko.spanishplus.data.lesson.lessonProgressDataStore
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/** Starts with [initial] lesson progress, by default none. Give it a lower order than the Compose rule. */
class LessonProgressRule(private val initial: LessonProgress = LessonProgress()) : ExternalResource() {
    private val store =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext.lessonProgressDataStore

    override fun before() {
        runBlocking { store.updateData { initial } }
    }

    fun stored(): LessonProgress = runBlocking { store.data.first() }
}
