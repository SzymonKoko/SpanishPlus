package io.github.szymonkoko.spanishplus.domain.motivation

import io.github.szymonkoko.spanishplus.domain.review.FakeTime
import io.github.szymonkoko.spanishplus.domain.review.day
import io.github.szymonkoko.spanishplus.domain.review.today
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotivationTest {
    private val today = day("2026-03-10")

    /** Days with learning, counted back from today. */
    private fun learned(vararg daysAgo: Int) = daysAgo.sortedDescending().map { DaySummary(today - it, goalSeconds = 60, xp = 5) }

    private fun current(vararg daysAgo: Int, on: Long = today) = streak(learned(*daysAgo), on).current

    @Test
    fun `the goal is reached exactly at its time`() {
        fun progress(seconds: Int) = goalProgress(listOf(DaySummary(today, goalSeconds = seconds)), today, 10)
        assertEquals(GoalProgress(0, 10), goalProgress(emptyList(), today, 10))
        assertEquals(10, GoalProgress(0, 10).minutesLeft)
        assertFalse(progress(599).reached)
        assertEquals(9, progress(599).minutes)
        assertEquals(1, progress(599).minutesLeft)
        assertTrue(progress(600).reached)
        assertEquals(0, progress(600).minutesLeft)
        assertEquals(0, progress(5000).minutesLeft)
        assertEquals(1f, progress(5000).fraction)
    }

    @Test
    fun `changing the goal changes only what is left today`() {
        val days = listOf(DaySummary(today - 1, goalSeconds = 3000), DaySummary(today, goalSeconds = 700))
        assertFalse(goalProgress(days, today, 30).reached)
        assertTrue(goalProgress(days, today, 10).reached)
        assertEquals("yesterday does not count today", 11, goalProgress(days, today, 10).minutes)
    }

    @Test
    fun `a streak counts learning days and survives two days off`() {
        assertEquals(0, streak(emptyList(), today).current)
        assertEquals(1, current(0))
        assertEquals(3, current(0, 1, 2))
        assertEquals("nothing today yet", 2, current(1, 2))
        assertEquals("a weekend off", 3, current(0, 3, 4))
        assertEquals("two days off until now", 1, current(3))
    }

    @Test
    fun `three days off start a new streak and keep the longest`() {
        assertEquals(Streak(current = 0, longest = 3), streak(learned(4, 5, 6), today))
        assertEquals(Streak(current = 1, longest = 3), streak(learned(0, 4, 5, 6), today))
        assertTrue(isBackAfterBreak(learned(4), today))
        assertFalse("welcomed only before the first answer", isBackAfterBreak(learned(0, 4), today))
        assertFalse(isBackAfterBreak(learned(3), today))
        assertFalse(isBackAfterBreak(emptyList(), today))
    }

    @Test
    fun `a day without a right answer is not a learning day`() {
        val onlyShown = DaySummary(today, goalSeconds = 40, newItems = 2)
        assertFalse(onlyShown.isLearningDay)
        assertEquals(Streak(0, 0), streak(listOf(onlyShown), today))
    }

    @Test
    fun `the streak moves on at four in the morning`() {
        val time = FakeTime("2026-03-14T03:59+01:00[Europe/Warsaw]")
        val days = learned(0)
        assertEquals("still the third day off is not over", 1, streak(days, time.today()).current)
        time.moment = time.moment.plusMinutes(1)
        assertEquals(0, streak(days, time.today()).current)
    }

    @Test
    fun `travelling neither breaks a streak nor hides today's learning for good`() {
        // Learned in Tokyo on the 11th, then landed in Los Angeles where it is still the 10th.
        val days = learned(1) + DaySummary(today + 1, goalSeconds = 60, xp = 5)
        assertEquals(2, streak(days, today).current)
        assertEquals(2, streak(days, today + 1).current)
        // Flying east over the date line skips a day.
        assertEquals(2, current(0, 2))
    }

    @Test
    fun `a day from a wrong clock does not keep a streak alive`() {
        val days = learned(0) + DaySummary(today + 400, xp = 5)
        assertEquals(Streak(1, 1), streak(days, today))
        assertEquals(Streak(0, 1), streak(days, today + 10))
        assertTrue(isBackAfterBreak(days, today + 10))
    }

    @Test
    fun `a milestone earned with a wrong clock stays after the clock is corrected`() {
        val days = learned(0) + (1L..6L).map { DaySummary(today + 400 + it, xp = 5) }
        val week = milestones(days, completedLessons = 0).single { it.goal == MilestoneGoal.LEARNING_DAYS && it.target == 7 }
        assertTrue(week.earned)
        assertEquals(1, streak(days, today).longest)
    }

    @Test
    fun `the last week ends today and shows days without learning`() {
        val week = lastWeek(learned(0, 6, 7), today)
        assertEquals((today - 6..today).toList(), week.map { it.day })
        assertEquals(listOf(5, 0, 0, 0, 0, 0, 5), week.map { it.xp })
    }

    @Test
    fun `milestones count learning and not the length of a streak`() {
        val days = learned(0, 20, 40, 60, 80, 100, 120).map { it.copy(reviews = 3, reviewsCorrect = 2, listeningCorrect = 1) }
        val milestones = milestones(days, completedLessons = 1)
        val earned = milestones.filter { it.earned }.map { it.goal to it.target }
        assertEquals(
            listOf(
                MilestoneGoal.LEARNING_DAYS to 1,
                MilestoneGoal.LEARNING_DAYS to 7,
                MilestoneGoal.LESSONS to 1,
                MilestoneGoal.REVIEWS to 10,
            ),
            earned,
        )
        assertEquals(Milestone(MilestoneGoal.LISTENING, target = 10, done = 7), nextMilestone(milestones))
    }

    @Test
    fun `only the last earned and the next milestone of a goal are shown`() {
        val shown = shownMilestones(milestones(emptyList(), completedLessons = 120)).filter { it.goal == MilestoneGoal.LESSONS }
        assertEquals(listOf(100 to true, 150 to false), shown.map { it.target to it.earned })
        val allLessons = shownMilestones(milestones(emptyList(), completedLessons = 263)).filter { it.goal == MilestoneGoal.LESSONS }
        assertEquals(listOf(250), allLessons.map { it.target })
        assertTrue(shownMilestones(milestones(emptyList(), 0)).size == MilestoneGoal.entries.size)
    }

    @Test
    fun `an earned milestone stays earned with every further day`() {
        val days = learned(*IntArray(40) { it * 3 }).map { it.copy(reviewsCorrect = 4, productionCorrect = 3) }
        val earned = days.indices.map { count -> milestones(days.take(count), count / 5).filter { it.earned }.map { it.goal to it.target } }
        earned.zipWithNext().forEach { (before, after) -> assertTrue(after.containsAll(before)) }
        assertNull(nextMilestone(emptyList()))
    }
}
