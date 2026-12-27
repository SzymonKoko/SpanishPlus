package io.github.szymonkoko.spanishplus.ui.lesson

import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepContentTest {
    private val catalog = bundledCatalog

    private fun content(id: String, seed: Int, kind: Activity.Kind = Activity.Kind.PRACTISE) =
        stepContent(catalog, Activity(id, SessionPhase.OUTPUT, kind), seed)

    @Test
    fun `every bundled exercise and new item can be shown`() {
        catalog.exercises.forEach { content(it.id, 1) }
        catalog.lessons.flatMap { it.newItems }.forEach { content(it, 1, Activity.Kind.INTRODUCE) }
    }

    @Test
    fun `sentence tokens are never shown in a correct order`() {
        val orderings = catalog.exercises.filter { it.payload is ExercisePayload.SentenceOrdering }
        assertTrue(orderings.isNotEmpty())
        for (exercise in orderings) for (seed in 0..200) {
            val step = content(exercise.id, seed) as StepContent.Ordering
            assertEquals(step.payload.tokens.sorted(), step.tokens.sorted())
            assertFalse(exercise.id, step.tokens in step.payload.alternativeOrders + listOf(step.payload.tokens))
        }
    }

    @Test
    fun `every accented letter in an accepted Spanish answer has a button`() {
        val answers = catalog.exercises.flatMap { exercise ->
            when (val payload = exercise.payload) {
                is ExercisePayload.Cloze -> payload.acceptedAnswers
                is ExercisePayload.Translation ->
                    payload.acceptedAnswers.takeIf { payload.direction == TranslationDirection.POLISH_TO_SPANISH }.orEmpty()
                else -> emptyList()
            }
        }
        val special = answers.joinToString("").lowercase().filter { it.isLetter() && it !in 'a'..'z' }.toSet()
        assertTrue("$special", special.isNotEmpty() && special.all { it.toString() in SPANISH_LETTERS })
    }

    @Test
    fun `the order is stable within a session and changes between sessions`() {
        val id = "exercise.home-match"
        assertEquals(content(id, 5), content(id, 5))
        assertTrue((0..5).map { content(id, it) }.distinct().size > 1)
        val choices = (0..20).map { (content("exercise.vivir-form-choice", it) as StepContent.Choice).order }
        assertTrue(choices.distinct().size > 1)
        assertTrue(choices.all { it.sorted() == listOf(0, 1, 2, 3) })
    }
}
