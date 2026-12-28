package io.github.szymonkoko.spanishplus.domain.placement

import io.github.szymonkoko.spanishplus.domain.content.Skill.GRAMMAR
import io.github.szymonkoko.spanishplus.domain.content.Skill.VOCABULARY
import io.github.szymonkoko.spanishplus.domain.placement.PathStatus.BEFORE_START
import io.github.szymonkoko.spanishplus.domain.placement.PathStatus.PLANNED
import io.github.szymonkoko.spanishplus.domain.placement.PathStatus.SKIPPED
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LearningPathTest {
    private val catalog = testCatalog(listOf(VOCABULARY), listOf(GRAMMAR), listOf(VOCABULARY), listOf(GRAMMAR))

    @Test
    fun `the chosen start wins over the suggestion, which stays available`() {
        val answers = mapOf("exercise.1-vocabulary" to true, "exercise.2-grammar" to false)
        val path = learningPath(catalog, PlacementState(answers, startLessonId = "lesson.3"))
        assertEquals(listOf(BEFORE_START, BEFORE_START, PLANNED, PLANNED), path.steps.map { it.status })
        assertEquals("lesson.3", path.next?.id)
        assertEquals("lesson.2", path.otherSuggestion?.id)
    }

    @Test
    fun `there is no suggestion when it matches the start or when no test was taken`() {
        val answers = mapOf("exercise.1-vocabulary" to false)
        assertNull(learningPath(catalog, PlacementState(answers, "lesson.1")).otherSuggestion)
        assertNull(learningPath(catalog, PlacementState(startLessonId = "lesson.3")).otherSuggestion)
    }

    @Test
    fun `skipped lessons are passed over`() {
        val path = learningPath(catalog, PlacementState(emptyMap(), "lesson.2", setOf("lesson.2", "lesson.4")))
        assertEquals(listOf(BEFORE_START, SKIPPED, PLANNED, SKIPPED), path.steps.map { it.status })
        assertEquals("lesson.3", path.next?.id)
    }

    @Test
    fun `there is no next lesson when everything is skipped`() {
        assertNull(learningPath(catalog, PlacementState(emptyMap(), "lesson.4", setOf("lesson.4"))).next)
    }

    @Test
    fun `an unknown start falls back to the suggestion`() {
        val state = PlacementState(mapOf("exercise.1-vocabulary" to true), "lesson.removed", setOf("lesson.gone"))
        assertEquals("lesson.2", learningPath(catalog, state).next?.id)
    }

    @Test
    fun `the path is grouped into units and knows where the learner is`() {
        val done = LessonProgress(results = mapOf("exercise.1-vocabulary" to Outcome.CORRECT))
        val path = learningPath(catalog, PlacementState(startLessonId = "lesson.1"), done)
        assertEquals(listOf("unit.1", "unit.2", "unit.3", "unit.4"), path.units.map { it.unit.id })
        assertEquals(listOf(1, 0, 0, 0), path.units.map { it.completedCount })
        assertEquals("unit.2", path.currentUnit?.unit?.id)
        assertEquals(listOf(1, 2, 3, 4), path.steps.map { it.number })
        assertNull(learningPath(catalog, PlacementState(emptyMap(), "lesson.4", setOf("lesson.4"))).currentUnit)
    }
}
