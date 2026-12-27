package io.github.szymonkoko.spanishplus.ui.review

import io.github.szymonkoko.spanishplus.domain.lesson.FakeLessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.lesson.completed
import io.github.szymonkoko.spanishplus.domain.placement.FakeContentRepository
import io.github.szymonkoko.spanishplus.domain.review.FakeReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.FakeTime
import io.github.szymonkoko.spanishplus.domain.review.LEARNED_BEFORE_PER_DAY
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.ReviewSchedule
import io.github.szymonkoko.spanishplus.domain.review.introducedItem
import io.github.szymonkoko.spanishplus.domain.review.rated
import io.github.szymonkoko.spanishplus.domain.review.reviewEvent
import io.github.szymonkoko.spanishplus.domain.review.today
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReviewViewModelTest {
    private val time = FakeTime()
    private val reviews = FakeReviewRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(progress: LessonProgress = LessonProgress()): ReviewViewModel {
        val content = FakeContentRepository(bundledCatalog)
        val schedule = ReviewSchedule(content, FakeLessonProgressRepository(progress), reviews, time)
        return ReviewViewModel(content, schedule, time).also { viewModel ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
            viewModel.onShown()
        }
    }

    private val ReviewViewModel.state get() = uiState.value!!

    @Test
    fun `before the first lesson nothing is due or planned`() = runTest {
        assertEquals(ReviewUiState(due = emptyList(), next = null), viewModel().state)
    }

    @Test
    fun `new items appear on the next day and the screen follows an answer`() = runTest {
        reviews.record(listOf("word.agua", "phrase.gracias").map { reviewEvent(it, time.now()) })
        val viewModel = viewModel()
        assertEquals(ReviewUiState(due = emptyList(), next = NextReview(inDays = 1, count = 2)), viewModel.state)

        time.plusDays(1)
        viewModel.onShown()
        assertEquals(setOf("word.agua", "phrase.gracias"), viewModel.state.due.map { it.item.id }.toSet())
        assertEquals(null, viewModel.state.next)

        reviews.record(listOf(reviewEvent("word.agua", time.now(), RecallRating.GOOD)))
        assertEquals(listOf("phrase.gracias"), viewModel.state.due.map { it.item.id })
        assertEquals(NextReview(inDays = 3, count = 1), viewModel.state.next)
    }

    @Test
    fun `first, due, and overdue reviews are told apart`() = runTest {
        val today = time.today()
        val known = introducedItem("word.agua", today - 4).rated(RecallRating.GOOD, today - 3)
        reviews.addMissing(
            listOf(
                introducedItem("word.hoy", today - 9),
                known,
                known.copy(itemId = "phrase.gracias", dueDay = today - 1),
            ),
        )
        assertEquals(
            mapOf(
                "word.hoy" to DueState.FIRST_REVIEW,
                "word.agua" to DueState.TODAY,
                "phrase.gracias" to DueState.OVERDUE,
            ),
            viewModel().state.due.associate { it.item.id to it.state },
        )
    }

    @Test
    fun `a shorter session is offered only when everything takes longer`() = runTest {
        val state = viewModel(completed(*bundledCatalog.lessons.toTypedArray())).state
        assertEquals(LEARNED_BEFORE_PER_DAY, state.due.size)
        assertEquals(5, state.minutes)
        assertFalse(state.takesLong)
        assertEquals(NextReview(inDays = 1, count = LEARNED_BEFORE_PER_DAY), state.next)
        assertTrue(state.copy(due = state.due + state.due.first()).takesLong)
    }
}
