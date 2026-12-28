package io.github.szymonkoko.spanishplus.domain.placement

import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.Skill
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs the placement rules on the content that ships with the app. */
class BundledPlacementTest {
    private val catalog = bundledCatalog
    private val unitOf = catalog.placementByUnit.flatMapIndexed { unit, questions -> questions.map { it to unit } }.toMap()

    /** Takes the whole test. */
    private fun suggest(correct: (unit: Int, Exercise) -> Boolean?): PlacementResult {
        val answers = linkedMapOf<String, Boolean?>()
        while (true) {
            val question = nextPlacementQuestion(catalog, answers) ?: break
            answers[question.id] = correct(unitOf.getValue(question), question)
        }
        assertTrue(answers.size <= maxPlacementQuestions(catalog))
        val given = answers.mapNotNull { (id, right) -> right?.let { id to it } }.toMap()
        return evaluatePlacement(catalog, PlacementState(given, adaptive = true))
    }

    @Test
    fun `every skill has questions`() =
        assertEquals(Skill.entries.toSet(), catalog.placementByUnit.flatten().map { it.skill }.toSet())

    @Test
    fun `whoever knows the first units starts with the next one, also without listening`() {
        for (known in 0..catalog.units.size) for (canListen in listOf(true, false)) {
            val result = suggest { unit, question ->
                if (question.skill == Skill.LISTENING && !canListen) null else unit < known
            }
            val expected = catalog.units.getOrNull(known)?.lessons?.first() ?: catalog.lessons.last().id
            assertEquals("$known units, can listen: $canListen", expected, result.suggestedStart.id)
        }
    }
}
