package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.lifecycle.SavedStateHandle
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.FakeLessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.motivation.DaySummary
import io.github.szymonkoko.spanishplus.domain.motivation.FakeLearningLogRepository
import io.github.szymonkoko.spanishplus.domain.placement.FakeContentRepository
import io.github.szymonkoko.spanishplus.domain.review.FakeReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.FakeTime
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.ReviewItem
import io.github.szymonkoko.spanishplus.domain.review.ReviewSchedule
import io.github.szymonkoko.spanishplus.domain.review.introducedItem
import io.github.szymonkoko.spanishplus.domain.review.today
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewSessionViewModelTest {
    private val time = FakeTime()
    private val today = time.today()
    private val savedState = SavedStateHandle()
    private val progress = FakeLessonProgressRepository()

    /** In the order of urgency. */
    private val due = listOf("word.agua", "phrase.gracias", "word.hoy")
    private val reviews = FakeReviewRepository(
        *due.mapIndexed { index, id -> introducedItem(id, today - 9 + index) }.toTypedArray(),
    )

    private val log = FakeLearningLogRepository(reviews)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(minutes: Int? = null, state: SavedStateHandle = savedState): ReviewSessionViewModel {
        val content = FakeContentRepository(bundledCatalog)
        val schedule = ReviewSchedule(content, progress, reviews, time)
        return ReviewSessionViewModel(minutes, content, progress, schedule, reviews, log, time, state).also { viewModel ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        }
    }

    private val ReviewSessionViewModel.step get() = (uiState.value as ReviewSessionUiState.InProgress).step
    private val ReviewSessionViewModel.finished get() = uiState.value as ReviewSessionUiState.Finished

    private fun ReviewSessionViewModel.rate(rating: RecallRating) = onAnswer(step.position, Answer.SelfAssessed(rating))

    @Test
    fun `the session asks what is due, the most urgent first, and reschedules it`() = runTest {
        val viewModel = viewModel()
        assertEquals(SessionPhase.REVIEW, viewModel.step.activity.phase)
        val asked = listOf(RecallRating.HARD, RecallRating.GOOD, RecallRating.EASY).map { rating ->
            viewModel.step.activity.contentId.also { viewModel.rate(rating) }
        }
        assertEquals(due, asked)
        assertEquals(ReviewSessionUiState.Finished(correct = 3, answered = 3, leftCount = 0, canGoOn = false, unsaved = false), viewModel.finished)
        assertTrue(due.map { reviews.item(it)!! }.none { it.isDue(today) })
        assertEquals(due, reviews.recorded.map { it.itemId })
        assertEquals(
            DaySummary(today, goalSeconds = 45, xp = 15, reviews = 3, reviewsCorrect = 3),
            log.days.value.single(),
        )
        assertTrue(reviews.recorded.all { it.wasDue && it.day == today })
        assertEquals(0, viewModel(state = SavedStateHandle()).finished.answered)
    }

    @Test
    fun `a forgotten item comes back once, but only the first answer is recorded`() = runTest {
        val viewModel = viewModel()
        viewModel.rate(RecallRating.AGAIN)
        viewModel.rate(RecallRating.GOOD)
        viewModel.rate(RecallRating.GOOD)
        assertTrue(viewModel.step.activity.retry)
        assertEquals("word.agua", viewModel.step.activity.contentId)
        viewModel.rate(RecallRating.EASY)
        assertEquals(2, viewModel.finished.correct)
        assertEquals(3, reviews.recorded.size)
        assertEquals(RecallRating.AGAIN, reviews.item("word.agua")!!.lastRating)
        assertEquals(today + 1, reviews.item("word.agua")!!.dueDay)
    }

    @Test
    fun `a short session leaves the less urgent items for later`() = runTest {
        val many = bundledCatalog.vocabulary.take(25).mapIndexed { index, word -> introducedItem(word.id, today - 100 + index) }
        reviews.items.value = many
        val viewModel = viewModel(minutes = 5)
        assertEquals(20, viewModel.step.total)
        repeat(20) { viewModel.rate(RecallRating.GOOD) }
        assertEquals(5, viewModel.finished.leftCount)
        assertEquals(many.take(20).map(ReviewItem::itemId), reviews.recorded.map { it.itemId })

        viewModel.onExtras()
        repeat(5) { viewModel.rate(RecallRating.GOOD) }
        assertEquals(25, viewModel.finished.answered)
        assertEquals(0, viewModel.finished.leftCount)
    }

    @Test
    fun `a failed save keeps the answers and their day until they can be stored`() = runTest {
        val viewModel = viewModel()
        reviews.writeError = IOException("No space left on device")
        viewModel.rate(RecallRating.GOOD)
        assertNotNull(viewModel.saveFailure.value)
        assertTrue(viewModel.step.unsaved)
        assertTrue(reviews.recorded.isEmpty())

        time.plusDays(1)
        reviews.writeError = null
        viewModel.saveProgress()
        assertFalse(viewModel.step.unsaved)
        assertEquals(listOf(today), reviews.recorded.map { it.day })
    }

    @Test
    fun `when only the second store fails, sending everything again does not count twice`() = runTest {
        val viewModel = viewModel()
        progress.writeError = IOException("No space left on device")
        viewModel.rate(RecallRating.GOOD)
        assertTrue(viewModel.step.unsaved)
        val scheduled = reviews.item("word.agua")
        assertEquals(1, reviews.recorded.size)

        progress.writeError = null
        viewModel.saveProgress()
        assertFalse(viewModel.step.unsaved)
        assertEquals(1, reviews.recorded.size)
        assertEquals(5, log.xp)
        assertEquals(scheduled, reviews.item("word.agua"))
        assertEquals(setOf("word.agua"), progress.progress.value.results.keys)
    }

    @Test
    fun `the session and unsaved answers survive when Android restarts the process`() = runTest {
        reviews.writeError = IOException("No space left on device")
        val before = viewModel().run {
            rate(RecallRating.GOOD)
            step
        }
        reviews.writeError = null
        val restored = viewModel()
        assertEquals(before.copy(unsaved = false), restored.step)
        assertEquals(listOf("word.agua"), reviews.recorded.map { it.itemId })
    }

    @Test
    fun `unsaved reviews are recovered from a session that is no longer readable`() = runTest {
        reviews.writeError = IOException("No space left on device")
        viewModel().rate(RecallRating.GOOD)
        val key = savedState.keys().single()
        savedState[key] = savedState.get<String>(key)!!.replace("PRACTISE", "RENAMED")
        reviews.writeError = null
        val restored = viewModel()
        assertEquals(listOf("word.agua"), reviews.recorded.map { it.itemId })
        assertEquals(5, log.xp)
        assertEquals("the rest is planned again", due.drop(1).first(), restored.step.activity.contentId)
    }
}
