package io.github.szymonkoko.spanishplus.domain.placement

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.Skill
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The questions of the adaptive test, asked to simulated learners. */
class PlacementTestTest {
    /** Asks until the test ends. [answer] gets the number of the unit, counted from 0. */
    private fun take(catalog: ContentCatalog, answer: (unit: Int, Exercise) -> Boolean?): Map<String, Boolean?> {
        val answers = linkedMapOf<String, Boolean?>()
        while (true) {
            val question = nextPlacementQuestion(catalog, answers) ?: return answers
            assertTrue("${question.id} is asked again", question.id !in answers)
            answers[question.id] = answer(catalog.placementByUnit.indexOfFirst { question in it }, question)
        }
    }

    private fun startOf(catalog: ContentCatalog, answers: Map<String, Boolean?>): Int {
        val given = answers.mapNotNull { (id, correct) -> correct?.let { id to it } }.toMap()
        return catalog.lessons.indexOf(evaluatePlacement(catalog, PlacementState(given, adaptive = true)).suggestedStart)
    }

    @Test
    fun `a consistent learner starts exactly after what they know, in a course of any length`() {
        for (size in listOf(1, 2, 3, 6, 20, 70)) {
            val catalog = testCourse(size)
            for (known in 0..size) {
                val answers = take(catalog) { unit, _ -> unit < known }
                assertEquals("$known of $size units", known.coerceAtMost(size - 1), startOf(catalog, answers))
                assertTrue("$known of $size units: ${answers.size} questions", answers.size <= 14)
            }
        }
    }

    @Test
    fun `the test is never longer than the stated maximum, whatever the answers are`() {
        val random = Random(20)
        for (size in listOf(1, 2, 6, 7, 20, 70, 500)) {
            val catalog = testCourse(size)
            val longest = maxPlacementQuestions(catalog)
            assertTrue(longest <= MAX_PLACEMENT_QUESTIONS)
            repeat(300) {
                val answers = take(catalog) { _, question ->
                    if (question.skill == Skill.LISTENING && random.nextInt(4) == 0) null else random.nextBoolean()
                }
                assertTrue("$size units: ${answers.size} questions, not $longest", answers.size <= longest)
            }
        }
        assertEquals(MAX_PLACEMENT_QUESTIONS, maxPlacementQuestions(testCourse(70)))
        assertEquals(13, maxPlacementQuestions(testCourse(6)))
    }

    @Test
    fun `when the limit ends the test inside a unit, the start is right after the last known one`() {
        val catalog = testCourse(70)
        val asked = mutableMapOf<Int, Int>()
        // Right, wrong, right: every unit takes three questions, so the limit comes after two in the seventh.
        val answers = take(catalog) { unit, _ -> asked.merge(unit, 1, Int::plus) != 2 }
        assertEquals(MAX_PLACEMENT_QUESTIONS, answers.size)
        assertEquals(2, asked.values.last())
        val lastKnown = asked.filterValues { it == 3 }.keys.max()
        assertTrue(lastKnown < asked.keys.last())
        assertEquals(lastKnown + 1, startOf(catalog, answers))
    }

    @Test
    fun `a beginner answers few questions, and the first one is not from the middle of the course`() {
        val catalog = testCourse(70)
        val answers = take(catalog) { _, _ -> false }
        assertEquals(0, startOf(catalog, answers))
        assertTrue("${answers.size} questions", answers.size <= 8)
        assertEquals("exercise.18-vocabulary", answers.keys.first())
    }

    @Test
    fun `after a question that cannot be heard no other listening question follows`() {
        val catalog = testCourse(70)
        val answers = take(catalog) { unit, question -> if (question.skill == Skill.LISTENING) null else unit < 40 }
        assertEquals(1, answers.count { it.value == null })
        assertEquals(40, startOf(catalog, answers))
    }

    @Test
    fun `the skills take turns`() {
        val catalog = testCourse(70)
        val asked = take(catalog) { unit, _ -> unit < 40 }.keys.map { (catalog.item(it) as Exercise).skill }
        val counts = Skill.entries.map { skill -> asked.count { it == skill } }
        assertTrue(counts.toString(), counts.max() - counts.min() <= 1)
    }

    @Test
    fun `the end of the test does not depend on the order of the stored answers`() {
        val catalog = testCourse(20)
        val answers = take(catalog) { unit, _ -> unit < 11 }
        assertNull(nextPlacementQuestion(catalog, answers.entries.reversed().associate { it.key to it.value }))
    }
}
