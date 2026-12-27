package io.github.szymonkoko.spanishplus.domain.lesson

import io.github.szymonkoko.spanishplus.domain.lesson.Outcome.ACCENT_SLIP
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome.CORRECT
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome.WRONG
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.learningPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonProgressTest {
    private val catalog = bundledCatalog
    private val greetings = lesson("introductions-greetings")

    @Test
    fun `a newer result replaces the older one`() {
        val old = LessonProgress(setOf("word.a"), mapOf("exercise.a" to WRONG, "exercise.b" to CORRECT))
        val new = LessonProgress(setOf("word.b"), mapOf("exercise.a" to ACCENT_SLIP))
        assertEquals(
            LessonProgress(setOf("word.a", "word.b"), mapOf("exercise.a" to ACCENT_SLIP, "exercise.b" to CORRECT)),
            old + new,
        )
    }

    @Test
    fun `subtracting what was saved keeps what changed meanwhile`() {
        val saved = LessonProgress(setOf("word.a"), mapOf("exercise.a" to WRONG))
        assertTrue((saved - saved).isEmpty)
        val changed = saved + LessonProgress(setOf("word.b"), mapOf("exercise.a" to CORRECT))
        assertEquals(LessonProgress(setOf("word.b"), mapOf("exercise.a" to CORRECT)), changed - saved)
    }

    @Test
    fun `a lesson is completed when everything was shown and answered, right or wrong`() {
        fun status(progress: LessonProgress) = lessonStatus(catalog, greetings, progress)
        assertEquals(LessonStatus.NOT_STARTED, status(LessonProgress()))
        assertEquals(LessonStatus.NOT_STARTED, status(completed(lesson("food-cafe"))))
        assertEquals(LessonStatus.STARTED, status(LessonProgress(introduced = setOf("phrase.hola"))))
        assertEquals(LessonStatus.STARTED, status(LessonProgress(introduced = greetings.newItems.toSet())))
        assertEquals(LessonStatus.COMPLETED, status(completed(greetings, outcome = WRONG)))
    }

    @Test
    fun `the learning path moves on after a completed lesson`() {
        val placement = PlacementState(startLessonId = greetings.id)
        assertEquals(greetings.id, learningPath(catalog, placement).next?.id)
        val path = learningPath(catalog, placement, completed(greetings))
        assertEquals("lesson.introductions-about-me", path.next?.id)
        assertEquals(LessonStatus.COMPLETED, path.steps.first().lessonStatus)
        assertNull(learningPath(catalog, placement, completed(*catalog.lessons.toTypedArray())).next)
    }

    @Test
    fun `a completed lesson stays completed for the learner when new exercises open it again`() {
        val done = completed(greetings)
        assertEquals(setOf(greetings.id), completedLessons(catalog, done))
        val reopened = done.copy(results = emptyMap(), completed = completedLessons(catalog, done))
        assertEquals(LessonStatus.STARTED, lessonStatus(catalog, greetings, reopened))
        assertEquals(setOf(greetings.id), completedLessons(catalog, reopened))
        assertEquals(reopened.completed, (reopened + LessonProgress()).completed)
        assertTrue((reopened - reopened).isEmpty)
    }
}
