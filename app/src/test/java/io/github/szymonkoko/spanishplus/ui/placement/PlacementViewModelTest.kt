package io.github.szymonkoko.spanishplus.ui.placement

import androidx.lifecycle.SavedStateHandle
import io.github.szymonkoko.spanishplus.domain.content.Skill.READING
import io.github.szymonkoko.spanishplus.domain.placement.FakeContentRepository
import io.github.szymonkoko.spanishplus.domain.placement.FakePlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.StartReason
import io.github.szymonkoko.spanishplus.domain.placement.testCatalog
import io.github.szymonkoko.spanishplus.domain.placement.testCourse
import io.github.szymonkoko.spanishplus.ui.placement.PlacementUiState.Companion.DONT_KNOW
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
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlacementViewModelTest {
    private val catalog = testCourse(3)
    private val repository = FakePlacementRepository()
    private val savedState = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel() =
        PlacementViewModel(FakeContentRepository(catalog), repository, savedState).also { viewModel ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        }

    private val PlacementViewModel.question get() = uiState.value as PlacementUiState.Question
    private val PlacementViewModel.suggestion get() = uiState.value as PlacementUiState.Suggestion

    private fun PlacementViewModel.answer(choice: Int) {
        onChoiceSelected(question.exerciseId, choice)
        onNext()
    }

    @Test
    fun `completing the test saves the answers and suggests the first gap`() = runTest {
        val viewModel = viewModel()
        assertEquals(PlacementUiState.Intro(10), viewModel.uiState.value)
        viewModel.onStartTest()
        viewModel.answer(0)
        viewModel.answer(0)
        viewModel.answer(DONT_KNOW)
        assertFalse(viewModel.question.isLast)
        viewModel.onChoiceSelected(viewModel.question.exerciseId, 1)
        assertTrue(viewModel.question.isLast)
        viewModel.onNext()

        assertEquals(
            PlacementState(
                mapOf(
                    "exercise.1-vocabulary" to true,
                    "exercise.1-grammar" to true,
                    "exercise.2-reading" to false,
                    "exercise.2-listening" to false,
                ),
                adaptive = true,
            ),
            repository.state.value,
        )
        assertEquals("lesson.2", viewModel.suggestion.selectedStart.id)
        assertNull(repository.state.value.startLessonId)

        viewModel.onConfirmStart()
        assertEquals("lesson.2", repository.state.value.startLessonId)
        assertEquals(PlacementUiState.Finished, viewModel.uiState.value)
    }

    @Test
    fun `skipping suggests the beginning, which can be adjusted`() = runTest {
        val viewModel = viewModel()
        viewModel.onSkipTest()
        assertEquals(StartReason.NO_ANSWERS, viewModel.suggestion.result.reason)
        assertEquals("lesson.1", viewModel.suggestion.selectedStart.id)

        viewModel.onStartSelected("lesson.3")
        viewModel.onConfirmStart()
        assertEquals(PlacementState(startLessonId = "lesson.3"), repository.state.value)
    }

    @Test
    fun `a question needs a choice, and going back keeps it`() = runTest {
        val viewModel = viewModel()
        viewModel.onStartTest()
        viewModel.onNext()
        assertEquals(1, viewModel.question.number)

        viewModel.answer(2)
        assertEquals(2 to null, viewModel.question.number to viewModel.question.selected)
        viewModel.onBack()
        assertEquals(1 to 2, viewModel.question.number to viewModel.question.selected)
        viewModel.onBack()
        assertEquals(PlacementUiState.Intro(10), viewModel.uiState.value)
    }

    @Test
    fun `leaving the test halfway saves nothing`() = runTest {
        val viewModel = viewModel()
        viewModel.onStartTest()
        viewModel.answer(0)
        viewModel.onSkipTest()
        assertEquals(emptyMap<String, Boolean>(), repository.state.value.answers)
    }

    @Test
    fun `an attempt continues after the process is recreated`() = runTest {
        viewModel().run {
            onStartTest()
            answer(0)
            onChoiceSelected(question.exerciseId, 1)
        }
        val recreated = viewModel()
        assertEquals(2 to 1, recreated.question.number to recreated.question.selected)
    }

    @Test
    fun `onboarding closed before choosing a start resumes at the suggestion`() = runTest {
        repository.saveAnswers(mapOf("exercise.1-vocabulary" to true, "exercise.1-grammar" to true))
        assertEquals("lesson.2", viewModel().suggestion.selectedStart.id)
    }

    @Test
    fun `repeating the test starts at the introduction and keeps the start until it is confirmed`() = runTest {
        repository.saveAnswers(mapOf("exercise.1-vocabulary" to true))
        repository.startFrom("lesson.3")
        val viewModel = viewModel()
        assertEquals(PlacementUiState.Intro(10), viewModel.uiState.value)
        viewModel.onStartTest()
        repeat(2) { viewModel.answer(DONT_KNOW) }
        assertEquals("lesson.1", viewModel.suggestion.selectedStart.id)
        assertEquals("lesson.3", repository.state.value.startLessonId)
    }

    @Test
    fun `finishing twice saves once and keeps a start picked afterwards`() = runTest {
        val viewModel = viewModel()
        viewModel.onStartTest()
        viewModel.answer(DONT_KNOW)
        viewModel.onChoiceSelected(viewModel.question.exerciseId, DONT_KNOW)

        repository.writes.lock()
        viewModel.onNext()
        viewModel.onNext()
        repository.writes.unlock()

        viewModel.onStartSelected("lesson.2")
        assertEquals(1, repository.answersSaved)
        assertEquals("lesson.2", viewModel.suggestion.selectedStart.id)
    }

    @Test
    fun `confirming twice stores the chosen start and finishes only after the write`() = runTest {
        val viewModel = viewModel()
        viewModel.onSkipTest()
        viewModel.onStartSelected("lesson.2")

        repository.writes.lock()
        viewModel.onConfirmStart()
        viewModel.onConfirmStart()
        assertEquals("lesson.2", viewModel.suggestion.selectedStart.id)
        repository.writes.unlock()

        assertEquals(PlacementState(startLessonId = "lesson.2"), repository.state.value)
        assertEquals(PlacementUiState.Finished, viewModel.uiState.value)
    }

    @Test
    fun `going back from the suggestion keeps the stored start and drops the unconfirmed one`() = runTest {
        repository.startFrom("lesson.3")
        val viewModel = viewModel()
        viewModel.onStartTest()
        repeat(2) { viewModel.answer(DONT_KNOW) }
        viewModel.onStartSelected("lesson.2")
        viewModel.onBack()

        assertEquals(PlacementUiState.Intro(10), viewModel.uiState.value)
        assertEquals("lesson.3", repository.state.value.startLessonId)
        assertEquals(2, repository.state.value.answers.size)
    }

    @Test
    fun `a failed save of the answers stays on the last question and can be retried`() = runTest {
        val viewModel = viewModel()
        viewModel.onStartTest()
        repeat(2) { viewModel.answer(0) }
        viewModel.answer(DONT_KNOW)

        repository.writeError = IOException("No space left on device")
        viewModel.answer(1)
        assertEquals(4 to 1, viewModel.question.number to viewModel.question.selected)
        assertNotNull(viewModel.saveFailure.value)

        repository.writeError = null
        viewModel.onNext()
        assertEquals(listOf(true, true, false, false), repository.state.value.answers.values.toList())
        assertEquals("lesson.2", viewModel.suggestion.selectedStart.id)
        assertNull(viewModel.saveFailure.value)
    }

    @Test
    fun `a failed save of the start keeps the selected lesson and can be retried`() = runTest {
        val viewModel = viewModel()
        viewModel.onSkipTest()
        viewModel.onStartSelected("lesson.2")

        repository.writeError = IOException("No space left on device")
        viewModel.onConfirmStart()
        assertEquals("lesson.2", viewModel.suggestion.selectedStart.id)
        assertNull(repository.state.value.startLessonId)
        assertNotNull(viewModel.saveFailure.value)

        repository.writeError = null
        viewModel.onConfirmStart()
        assertEquals("lesson.2", repository.state.value.startLessonId)
        assertEquals(PlacementUiState.Finished, viewModel.uiState.value)
    }

    @Test
    fun `the start cannot be changed while it is being saved`() = runTest {
        val viewModel = viewModel()
        viewModel.onSkipTest()
        viewModel.onStartSelected("lesson.2")

        repository.writes.lock()
        viewModel.onConfirmStart()
        viewModel.onStartSelected("lesson.3")
        assertEquals("lesson.2", viewModel.suggestion.selectedStart.id)
        viewModel.onConfirmStart()
        repository.writes.unlock()

        assertEquals("lesson.2", repository.state.value.startLessonId)
        assertEquals(PlacementUiState.Finished, viewModel.uiState.value)
    }

    @Test
    fun `the message about a failed save goes away when the learner does something else`() = runTest {
        val viewModel = viewModel()
        viewModel.onSkipTest()
        repository.writeError = IOException("No space left on device")
        viewModel.onConfirmStart()
        assertNotNull(viewModel.saveFailure.value)

        viewModel.onStartSelected("lesson.3")
        assertNull(viewModel.saveFailure.value)
    }

    @Test
    fun `choices are shuffled in a stable order`() {
        catalog.exercises.forEach {
            assertEquals(listOf(0, 1, 2), choiceOrder(it).sorted())
            assertEquals(choiceOrder(it), choiceOrder(it))
        }
    }

    @Test
    fun `a question the learner cannot listen to does not count`() = runTest {
        val viewModel = viewModel()
        viewModel.onStartTest()
        repeat(2) { viewModel.answer(0) }
        viewModel.answer(0)
        assertEquals("exercise.2-listening", viewModel.question.exerciseId)
        viewModel.answer(PlacementUiState.CANNOT_LISTEN)
        assertEquals("exercise.2-vocabulary", viewModel.question.exerciseId)
        viewModel.answer(0)
        repeat(2) { viewModel.answer(DONT_KNOW) }
        assertFalse("exercise.2-listening" in repository.state.value.answers)
        assertEquals("lesson.3" to StartReason.GAP, viewModel.suggestion.selectedStart.id to viewModel.suggestion.result.reason)
    }

    @Test
    fun `another answer to an earlier question leads to other questions`() = runTest {
        val viewModel = viewModel()
        viewModel.onStartTest()
        repeat(2) { viewModel.answer(0) }
        assertEquals("exercise.2-reading", viewModel.question.exerciseId)
        viewModel.onBack()
        viewModel.answer(DONT_KNOW)
        assertEquals("exercise.1-reading", viewModel.question.exerciseId)
        assertEquals(3, viewModel.question.number)
    }

    @Test
    fun `a double tap does not skip a question`() = runTest {
        val viewModel = viewModel()
        viewModel.onStartTest()
        viewModel.answer(0)
        viewModel.onNext()
        assertEquals(2 to null, viewModel.question.number to viewModel.question.selected)
    }

    @Test
    fun `an attempt with a question that an update removed starts again`() = runTest {
        viewModel().run {
            onStartTest()
            answer(0)
        }
        val updated = PlacementViewModel(FakeContentRepository(testCatalog(listOf(READING))), repository, savedState)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { updated.uiState.collect {} }
        assertTrue(updated.uiState.value is PlacementUiState.Intro)
    }
}
