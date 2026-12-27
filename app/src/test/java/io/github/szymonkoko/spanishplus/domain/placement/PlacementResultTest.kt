package io.github.szymonkoko.spanishplus.domain.placement

import io.github.szymonkoko.spanishplus.domain.content.Skill
import io.github.szymonkoko.spanishplus.domain.content.Skill.GRAMMAR
import io.github.szymonkoko.spanishplus.domain.content.Skill.LISTENING
import io.github.szymonkoko.spanishplus.domain.content.Skill.READING
import io.github.szymonkoko.spanishplus.domain.content.Skill.VOCABULARY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PlacementResultTest {
    private val catalog = testCatalog(
        listOf(VOCABULARY),
        listOf(GRAMMAR, READING),
        listOf(VOCABULARY),
        emptyList(),
        listOf(GRAMMAR),
    )

    private fun answers(vararg wrong: String) = catalog.exercises.associate { it.id to (it.id !in wrong) }

    private fun PlacementResult.skill(skill: Skill) = skills.single { it.skill == skill }

    @Test
    fun `without answers the path starts at the beginning and nothing is assessed`() {
        val result = evaluatePlacement(catalog, emptyMap())
        assertEquals("lesson.1" to StartReason.NO_ANSWERS, result.suggestedStart.id to result.reason)
        assertEquals(Skill.entries, result.skills.map { it.skill })
        assertFalse(result.skills.any { it.assessed })
        assertEquals(setOf(LessonEvidence.NOT_CHECKED), result.lessons.values.toSet())
    }

    @Test
    fun `the first gap is suggested together with its skill`() {
        val result = evaluatePlacement(catalog, answers("exercise.2-grammar", "exercise.3-vocabulary"))
        assertEquals("lesson.2" to StartReason.GAP, result.suggestedStart.id to result.reason)
        assertEquals(setOf(GRAMMAR), result.gapSkills)
    }

    @Test
    fun `skills are scored independently`() {
        val result = evaluatePlacement(catalog, answers("exercise.2-grammar", "exercise.3-vocabulary"))
        assertEquals(1 to 2, result.skill(VOCABULARY).let { it.correct to it.answered })
        assertEquals("lesson.3", result.skill(VOCABULARY).firstGap?.id)
        assertEquals(1 to 2, result.skill(GRAMMAR).let { it.correct to it.answered })
        assertEquals("lesson.2", result.skill(GRAMMAR).firstGap?.id)
        assertEquals(1 to 1, result.skill(READING).let { it.correct to it.answered })
        assertNull(result.skill(READING).firstGap)
    }

    @Test
    fun `a skill without content is not assessed and does not hold the learner back`() {
        val listening = evaluatePlacement(catalog, answers()).skill(LISTENING)
        assertFalse(listening.assessed)
        assertFalse(listening.hasContent)
        assertNull(listening.firstGap)
    }

    @Test
    fun `an unchecked lesson is not assumed to be known`() {
        val result = evaluatePlacement(catalog, answers())
        assertEquals("lesson.4" to StartReason.NOT_CHECKED, result.suggestedStart.id to result.reason)
        assertEquals(emptySet<Skill>(), result.gapSkills)
        assertEquals(LessonEvidence.CONFIRMED, result.lessons["lesson.5"])
    }

    @Test
    fun `when everything is confirmed the last lesson is suggested`() {
        val covered = testCatalog(listOf(VOCABULARY), listOf(GRAMMAR))
        val result = evaluatePlacement(covered, covered.exercises.associate { it.id to true })
        assertEquals("lesson.2" to StartReason.ALL_CONFIRMED, result.suggestedStart.id to result.reason)
    }

    @Test
    fun `partial answers leave the rest unchecked`() {
        val result = evaluatePlacement(catalog, mapOf("exercise.1-vocabulary" to true))
        assertEquals("lesson.2" to StartReason.NOT_CHECKED, result.suggestedStart.id to result.reason)
        assertFalse(result.skill(GRAMMAR).assessed)
    }

    @Test
    fun `answers to exercises that no longer exist are ignored`() {
        val result = evaluatePlacement(catalog, mapOf("exercise.removed" to false))
        assertEquals(evaluatePlacement(catalog, emptyMap()), result)
    }

    @Test
    fun `the order in which answers are stored does not matter`() {
        val answers = answers("exercise.3-vocabulary")
        val reversed = answers.entries.reversed().associate { it.key to it.value }
        assertEquals(evaluatePlacement(catalog, answers), evaluatePlacement(catalog, reversed))
    }
}
