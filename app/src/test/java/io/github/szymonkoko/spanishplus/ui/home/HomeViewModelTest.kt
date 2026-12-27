package io.github.szymonkoko.spanishplus.ui.home

import io.github.szymonkoko.spanishplus.domain.lesson.FakeLessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.lesson.completed
import io.github.szymonkoko.spanishplus.domain.lesson.lesson
import io.github.szymonkoko.spanishplus.domain.motivation.DaySummary
import io.github.szymonkoko.spanishplus.domain.motivation.FakeLearningLogRepository
import io.github.szymonkoko.spanishplus.domain.motivation.GoalProgress
import io.github.szymonkoko.spanishplus.domain.placement.FakeContentRepository
import io.github.szymonkoko.spanishplus.domain.placement.FakePlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.preferences.FakeUserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.review.FakeReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.FakeTime
import io.github.szymonkoko.spanishplus.domain.review.ReviewSchedule
import io.github.szymonkoko.spanishplus.domain.review.introducedItem
import io.github.szymonkoko.spanishplus.domain.review.today
import java.io.IOException
import java.time.ZoneId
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val greetings = lesson("introductions-greetings")
    private val time = FakeTime()
    private val today = time.today()
    private val reviews = FakeReviewRepository()
    private val log = FakeLearningLogRepository()
    private val preferences = FakeUserPreferencesRepository()
    private var progress = FakeLessonProgressRepository()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(start: String = greetings.id): HomeViewModel {
        val content = FakeContentRepository(bundledCatalog)
        return HomeViewModel(
            content,
            FakePlacementRepository(PlacementState(startLessonId = start)),
            progress,
            ReviewSchedule(content, progress, reviews, time),
            log,
            preferences,
            time,
        ).also { viewModel ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
            viewModel.onShown()
        }
    }

    private val HomeViewModel.state get() = uiState.value!!

    @Test
    fun `right after onboarding the plan is the first lesson`() = runTest {
        val state = viewModel().state
        assertEquals(GoalProgress(seconds = 0, goalMinutes = 30), state.goal)
        assertEquals(0, state.dueCount)
        assertEquals(greetings.id, state.lesson?.lesson?.id)
        assertFalse(state.lesson!!.started)
        assertTrue(state.lesson!!.sessionMinutes in 5..30)
        assertTrue(state.lesson!!.fitsToday)
        assertFalse(state.backAfterBreak)
        assertEquals(0, state.motivation?.streak)
        assertEquals(1, state.motivation?.nextMilestone?.target)
    }

    @Test
    fun `a learner with progress sees due reviews, the started lesson, and today's points`() = runTest {
        progress = FakeLessonProgressRepository(LessonProgress(introduced = setOf("phrase.hola")))
        reviews.addMissing(listOf(introducedItem("phrase.hola", today - 2), introducedItem("word.agua", today)))
        log.days.value = listOf(DaySummary(today - 1, 600, 40), DaySummary(today, 1900, 60))
        val state = viewModel().state
        assertEquals(1, state.dueCount)
        assertEquals(1, state.reviewMinutes)
        assertTrue(state.lesson!!.started)
        assertTrue(state.goal.reached)
        assertEquals(2, state.weekDays)
        assertEquals(41, state.weekMinutes)
        assertEquals(HomeMotivation(2, 60, 100, state.motivation?.nextMilestone), state.motivation)
    }

    @Test
    fun `the lesson waits when due reviews fill the whole session`() = runTest {
        val due = bundledCatalog.phrases.take(13).map { introducedItem(it.id, today - 2) }
        reviews.addMissing(due)
        progress = FakeLessonProgressRepository(LessonProgress(introduced = due.map { it.itemId }.toSet()))
        preferences.setDailyGoalMinutes(5)
        val viewModel = viewModel()
        assertEquals(13, viewModel.state.dueCount)
        assertFalse(viewModel.state.lesson!!.fitsToday)
        assertEquals(4, viewModel.state.reviewSessionMinutes)
        preferences.setDailyGoalMinutes(30)
        assertTrue(viewModel.state.lesson!!.fitsToday)
    }

    @Test
    fun `a session of reviews is as long as the goal allows`() = runTest {
        val due = (bundledCatalog.phrases.map { it.id } + bundledCatalog.vocabulary.map { it.id }).take(48)
        reviews.addMissing(due.map { introducedItem(it, today - 2) })
        progress = FakeLessonProgressRepository(LessonProgress(introduced = due.toSet()))
        preferences.setDailyGoalMinutes(10)
        val viewModel = viewModel()
        assertEquals(12, viewModel.state.reviewMinutes)
        assertFalse(viewModel.state.lesson!!.fitsToday)
        assertEquals(10, viewModel.state.reviewSessionMinutes)
        preferences.setDailyGoalMinutes(30)
        assertEquals(12, viewModel.state.reviewSessionMinutes)
    }

    @Test
    fun `the next day starts a new goal and keeps the streak`() = runTest {
        log.days.value = listOf(DaySummary(today, 1900, 60))
        val viewModel = viewModel()
        assertTrue(viewModel.state.goal.reached)
        time.moment = time.moment.withDayOfMonth(11).withHour(3)
        viewModel.onShown()
        assertTrue("until four it is the same evening", viewModel.state.goal.reached)
        time.moment = time.moment.withHour(4)
        viewModel.onShown()
        assertEquals(0, viewModel.state.goal.seconds)
        assertEquals(1, viewModel.state.motivation?.streak)
        assertEquals(0, viewModel.state.motivation?.xpToday)
        time.plusDays(3)
        viewModel.onShown()
        assertTrue(viewModel.state.backAfterBreak)
        assertEquals(0, viewModel.state.motivation?.streak)
        assertEquals("nothing earned is taken away", 60, viewModel.state.motivation?.xpTotal)
    }

    @Test
    fun `a new time zone changes the day at once`() = runTest {
        log.days.value = listOf(DaySummary(today, 1900, 60))
        val viewModel = viewModel()
        time.moment = time.moment.withZoneSameInstant(ZoneId.of("Pacific/Auckland"))
        viewModel.onShown()
        assertEquals(0, viewModel.state.goal.seconds)
        time.moment = time.moment.withZoneSameInstant(ZoneId.of("Europe/Warsaw"))
        viewModel.onShown()
        assertTrue(viewModel.state.goal.reached)
    }

    @Test
    fun `motivational elements can be turned off and return with everything earned`() = runTest {
        log.days.value = listOf(DaySummary(today, 600, 60))
        val viewModel = viewModel()
        preferences.setShowsMotivation(false)
        assertNull(viewModel.state.motivation)
        assertEquals(10, viewModel.state.goal.minutes)
        preferences.setShowsMotivation(true)
        assertEquals(60, viewModel.state.motivation?.xpTotal)
    }

    @Test
    fun `with every lesson completed there is no lesson to plan`() = runTest {
        progress = FakeLessonProgressRepository(completed(*bundledCatalog.lessons.toTypedArray()))
        assertNull(viewModel().state.lesson)
    }

    @Test
    fun `lessons completed before this version are remembered, also when an update opens them again`() = runTest {
        progress = FakeLessonProgressRepository(completed(greetings))
        val viewModel = viewModel()
        assertEquals(setOf(greetings.id), progress.progress.value.completed)
        assertEquals("without dates there are no points", 0, viewModel.state.motivation?.xpTotal)
        assertEquals(0, viewModel.state.weekDays)
        // An added exercise is an exercise without a result.
        progress.progress.value = progress.progress.value.copy(results = emptyMap())
        assertEquals(greetings.id, viewModel.state.lesson?.lesson?.id)
        viewModel.onShown()
        assertEquals(setOf(greetings.id), progress.progress.value.completed)
    }

    @Test
    fun `a full disk does not stop the dashboard`() = runTest {
        progress = FakeLessonProgressRepository(completed(greetings))
        progress.writeError = IOException("No space left on device")
        reviews.writeError = IOException("No space left on device")
        val viewModel = viewModel()
        assertTrue(viewModel.state.dueCount > 0)
        assertTrue(progress.progress.value.completed.isEmpty())
    }
}
