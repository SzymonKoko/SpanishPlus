package io.github.szymonkoko.spanishplus.domain.placement

import io.github.szymonkoko.spanishplus.data.content.ContentLoader
import io.github.szymonkoko.spanishplus.domain.content.CefrLevel
import io.github.szymonkoko.spanishplus.domain.content.Skill
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs the placement rules on the content that ships with the app. */
class BundledPlacementTest {
    private val catalog = ContentLoader { File("src/main/assets", it).inputStream() }.load()
    private val questions = catalog.placementExercises

    private fun suggest(correct: (index: Int) -> Boolean) =
        evaluatePlacement(catalog, questions.mapIndexed { index, it -> it.id to correct(index) }.toMap())

    @Test
    fun `the test is short and asks several questions about each skill that has content`() {
        assertTrue(questions.size in 10..18)
        val perSkill = questions.groupingBy { it.skill }.eachCount()
        assertEquals(Skill.entries.toSet(), perSkill.keys)
        assertTrue(perSkill.toString(), perSkill.values.all { it >= 3 })
    }

    @Test
    fun `questions follow the path and cover every lesson`() {
        val lessonOf = catalog.lessons.flatMap { lesson -> lesson.exercises.map { it to lesson } }.toMap()
        val asked = questions.map { catalog.lessons.indexOf(lessonOf.getValue(it.id)) }
        assertEquals(asked.sorted(), asked)
        assertEquals(
            emptyList<String>(),
            catalog.lessons.map { it.id } - asked.map { catalog.lessons[it].id }.toSet(),
        )
    }

    @Test
    fun `knowing nothing starts at the first lesson`() {
        val result = suggest { false }
        assertEquals("lesson.introductions-greetings", result.suggestedStart.id)
        assertEquals(CefrLevel.PRE_A1, result.suggestedStart.cefr)
    }

    @Test
    fun `knowing the Pre-A1 lessons starts at the first A1 lesson`() {
        val result = suggest { questions[it].id != "exercise.vivir-form-choice" }
        assertEquals("lesson.verbs-regular", result.suggestedStart.id)
        assertEquals(CefrLevel.A1, result.suggestedStart.cefr)
        assertEquals(setOf(Skill.GRAMMAR), result.gapSkills)
    }

    @Test
    fun `knowing every answer leaves only the end of the path`() {
        val result = suggest { true }
        assertEquals(catalog.lessons.last().id to StartReason.ALL_CONFIRMED, result.suggestedStart.id to result.reason)
    }

    @Test
    fun `without the listening questions a lesson can stay unchecked`() {
        val answers = questions.filter { it.skill != Skill.LISTENING }.associate { it.id to true }
        val result = evaluatePlacement(catalog, answers)
        assertEquals("lesson.food-meals" to StartReason.NOT_CHECKED, result.suggestedStart.id to result.reason)
        val listening = result.skills.single { it.skill == Skill.LISTENING }
        assertEquals("not assessed, and not a zero", false to true, listening.assessed to listening.hasContent)
    }

    @Test
    fun `listening has its own result`() {
        val listening = suggest { questions[it].id != "exercise.rice-listening" }.skills
            .single { it.skill == Skill.LISTENING }
        assertEquals(2 to 3, listening.correct to listening.answered)
        assertEquals("lesson.food-meals", listening.firstGap?.id)
    }
}
