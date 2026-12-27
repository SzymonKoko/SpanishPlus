package io.github.szymonkoko.spanishplus.domain.review

import io.github.szymonkoko.spanishplus.domain.lesson.FakeLessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.lesson.completed
import io.github.szymonkoko.spanishplus.domain.lesson.lesson
import io.github.szymonkoko.spanishplus.domain.placement.FakeContentRepository
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewScheduleTest {
    private val catalog = bundledCatalog
    private val time = FakeTime()
    private val reviews = FakeReviewRepository()
    private val greetings = lesson("introductions-greetings")
    private val everything = completed(*catalog.lessons.toTypedArray())
    private val reviewable = everything.introduced.filter(catalog::canBeReviewed)

    private fun schedule(progress: LessonProgress = LessonProgress(), repository: ReviewRepository = reviews) =
        ReviewSchedule(FakeContentRepository(catalog), FakeLessonProgressRepository(progress), repository, time)

    @Test
    fun `without lessons nothing is due and nothing is stored`() = runTest {
        assertEquals(emptyList<String>(), schedule().dueItemIds())
        assertEquals(emptyList<ReviewItem>(), reviews.items.value)
    }

    @Test
    fun `items learned before the scheduler are due at once, the wrong ones first`() = runTest {
        val expected = greetings.newItems.filter(catalog::canBeReviewed)
        val forgotten = expected.last()
        val progress = completed(greetings) + LessonProgress(results = mapOf(forgotten to Outcome.WRONG))
        assertTrue(expected.size <= LEARNED_BEFORE_PER_DAY)
        assertEquals(expected.toSet(), schedule(progress).dueItemIds().toSet())
        assertEquals(expected.toSet(), reviews.items.value.map { it.itemId }.toSet())

        val planned = learnedWithoutSchedule(catalog, progress, emptySet(), time.today()).map { it.itemId }
        assertEquals(listOf(forgotten) + (expected - forgotten), planned)
        assertTrue("words and phrases only", planned.none { it.startsWith("grammar.") || it.startsWith("dialogue.") })
    }

    @Test
    fun `many items learned before the scheduler are spread over days and none is missing`() = runTest {
        val schedule = schedule(everything)
        assertEquals(LEARNED_BEFORE_PER_DAY, schedule.dueItemIds().size)
        val perDay = reviews.items.value.groupingBy { it.dueDay - time.today() }.eachCount()
        assertTrue(perDay.values.all { it <= LEARNED_BEFORE_PER_DAY })
        assertEquals(reviewable.size, perDay.values.sum())
        assertEquals((0L until perDay.size).toSet(), perDay.keys)

        time.plusDays(1)
        assertEquals("the days are fixed once", 2 * LEARNED_BEFORE_PER_DAY, schedule.dueItemIds().size)
    }

    @Test
    fun `an existing schedule is never replaced`() = runTest {
        val known = introducedItem("phrase.hola", time.today()).rated(RecallRating.EASY, time.today())
        reviews.addMissing(listOf(known))
        val due = schedule(completed(greetings)).dueItemIds()
        assertTrue("phrase.hola" !in due && due.isNotEmpty())
        assertEquals(known, reviews.item("phrase.hola"))
    }

    @Test
    fun `items learned before are due even when their schedule cannot be stored`() = runTest {
        reviews.writeError = IOException("No space left on device")
        val schedule = schedule(completed(greetings))
        val due = schedule.dueItemIds()
        assertTrue(due.isNotEmpty())
        assertEquals(emptyList<ReviewItem>(), reviews.items.value)
        reviews.writeError = null
        assertEquals(due, schedule.dueItemIds())
        assertEquals(due.size, reviews.items.value.size)
    }

    @Test
    fun `a later retry plans every item from its own day, without a pile of overdue ones`() = runTest {
        reviews.writeError = IOException("No space left on device")
        val schedule = schedule(everything)
        schedule.dueItemIds()
        time.plusDays(3)
        reviews.writeError = null
        assertEquals(LEARNED_BEFORE_PER_DAY, schedule.dueItemIds().size)
        assertEquals(reviewable.toSet(), reviews.items.value.map { it.itemId }.toSet())
        assertEquals(time.today(), reviews.items.value.minOf { it.dueDay })
    }

    @Test
    fun `IDs that no longer exist or cannot be reviewed are ignored but kept`() = runTest {
        reviews.addMissing(listOf("word.removed", "grammar.articles", "word.agua").map { introducedItem(it, time.today() - 5) })
        val schedule = schedule(LessonProgress(introduced = setOf("word.removed-too")))
        assertEquals(listOf("word.agua"), schedule.dueItemIds())
        assertEquals(listOf("word.agua"), schedule.items.first().map { it.itemId })
        assertEquals(3, reviews.items.value.size)
    }

    @Test
    fun `words and phrases are scheduled independently`() = runTest {
        reviews.record(
            listOf("word.agua", "phrase.gracias").map { reviewEvent(it, time.now()) },
        )
        time.plusDays(1)
        val schedule = schedule()
        assertEquals(setOf("word.agua", "phrase.gracias"), schedule.dueItemIds().toSet())
        reviews.record(listOf(reviewEvent("word.agua", time.now(), RecallRating.GOOD)))
        assertEquals(listOf("phrase.gracias"), schedule.dueItemIds())
        time.plusDays(3)
        assertEquals(listOf("phrase.gracias", "word.agua"), schedule.dueItemIds())
    }
}
