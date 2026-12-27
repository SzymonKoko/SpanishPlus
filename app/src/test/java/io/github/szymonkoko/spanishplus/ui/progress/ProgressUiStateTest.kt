package io.github.szymonkoko.spanishplus.ui.progress

import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.lesson.completed
import io.github.szymonkoko.spanishplus.domain.lesson.lesson
import io.github.szymonkoko.spanishplus.domain.motivation.DaySummary
import io.github.szymonkoko.spanishplus.domain.motivation.Streak
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.review.canBeReviewed
import io.github.szymonkoko.spanishplus.domain.review.day
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressUiStateTest {
    private val today = day("2026-03-10")
    private val greetings = lesson("introductions-greetings")

    private fun state(
        progress: LessonProgress = LessonProgress(),
        days: List<DaySummary> = emptyList(),
        preferences: UserPreferences = UserPreferences(),
    ) = progressUiState(bundledCatalog, PlacementState(), progress, days, preferences, today)

    @Test
    fun `a new learner has zeros and nothing undated`() {
        val state = state()
        assertEquals(7, state.week.size)
        assertEquals(0, state.knownItems)
        assertFalse(state.hasUndated)
        assertEquals(Streak(0, 0), state.motivation?.streak)
        assertTrue(state.motivation!!.milestones.none { it.earned })
    }

    @Test
    fun `material without a date counts in total but on no day`() {
        val state = state(completed(greetings))
        assertEquals(greetings.newItems.count(bundledCatalog::canBeReviewed), state.knownItems)
        assertEquals(1, state.completedLessons)
        assertTrue(state.hasUndated)
        assertEquals(0, state.learningDays)
        assertTrue(state.week.all { it.newItems == 0 && it.xp == 0 })
        assertEquals(0, state.motivation?.xp)
    }

    @Test
    fun `a lesson opened again by an update still counts as completed`() {
        val reopened = completed(greetings).copy(results = emptyMap(), completed = setOf(greetings.id, "lesson.removed"))
        assertEquals(1, state(reopened).completedLessons)
    }

    @Test
    fun `new material and reviews stay apart and dated material is not called undated`() {
        val days = listOf(DaySummary(today - 20, xp = 5, newItems = 1), DaySummary(today, xp = 5, reviews = 4, reviewsCorrect = 3))
        val state = state(LessonProgress(introduced = setOf("word.agua")), days)
        assertFalse(state.hasUndated)
        assertEquals(0, state.week.sumOf { it.newItems })
        assertEquals(4, state.week.sumOf { it.reviews })
        assertEquals(2, state.learningDays)
    }

    @Test
    fun `without motivational elements the statistics stay`() {
        val state = state(days = listOf(DaySummary(today, xp = 5)), preferences = UserPreferences(showsMotivation = false))
        assertNull(state.motivation)
        assertEquals(1, state.learningDays)
    }
}
