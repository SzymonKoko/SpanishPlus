package io.github.szymonkoko.spanishplus.ui.speaking

import androidx.lifecycle.SavedStateHandle
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionFailure
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionResult
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionSupport
import io.github.szymonkoko.spanishplus.domain.audio.SpeechRecognition
import io.github.szymonkoko.spanishplus.domain.lesson.FakeLessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.lesson.completed
import io.github.szymonkoko.spanishplus.domain.lesson.lesson
import io.github.szymonkoko.spanishplus.domain.placement.FakeContentRepository
import kotlinx.coroutines.CompletableDeferred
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
class SpeakingViewModelTest {
    private class FakeRecognition(var support: RecognitionSupport) : SpeechRecognition {
        var answer = CompletableDeferred<RecognitionResult>()
        var microphoneOn = false
        var started = 0

        override suspend fun support() = support

        override suspend fun listen(): RecognitionResult {
            started++
            microphoneOn = true
            try {
                return answer.await()
            } finally {
                microphoneOn = false
            }
        }
    }

    private val greetings = lesson("introductions-greetings")
    private val recognition = FakeRecognition(RecognitionSupport.ON_DEVICE)
    private val progress = FakeLessonProgressRepository(completed(greetings))
    private val savedState = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel() = SpeakingViewModel(
        greetings.id, FakeContentRepository(bundledCatalog), progress, recognition, savedState,
    ).also { viewModel ->
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.checkSupport()
    }

    private val SpeakingViewModel.prompt get() = uiState.value as SpeakingUiState.Prompt

    @Test
    fun `without a recognition service every item can still be practised`() = runTest {
        recognition.support = RecognitionSupport.UNAVAILABLE
        val viewModel = viewModel()
        val before = progress.progress.value
        repeat(viewModel.prompt.total) {
            assertEquals(RecognitionSupport.UNAVAILABLE, viewModel.prompt.support)
            viewModel.onListen()
            assertEquals(Attempt.None, viewModel.prompt.attempt)
            viewModel.onNext(it)
        }
        assertEquals(SpeakingUiState.Finished, viewModel.uiState.value)
        assertEquals(0, recognition.started)
        assertEquals("speaking never changes the progress", before, progress.progress.value)
    }

    @Test
    fun `what was heard is compared with the model`() = runTest {
        val viewModel = viewModel()
        viewModel.onListen()
        assertEquals(Attempt.Listening, viewModel.prompt.attempt)
        recognition.answer.complete(RecognitionResult.Heard(listOf("ola", "hola")))
        assertEquals(Attempt.Heard("ola", understood = true), viewModel.prompt.attempt)

        recognition.answer = CompletableDeferred(RecognitionResult.Heard(listOf("cola")))
        viewModel.onListen()
        assertEquals(Attempt.Heard("cola", understood = false), viewModel.prompt.attempt)
    }

    @Test
    fun `a failure is shown and can be followed by another attempt or the next item`() = runTest {
        val viewModel = viewModel()
        recognition.answer.complete(RecognitionResult.Failed(RecognitionFailure.NETWORK))
        viewModel.onListen()
        assertEquals(Attempt.Failed(RecognitionFailure.NETWORK), viewModel.prompt.attempt)
        viewModel.onListen()
        assertEquals(2, recognition.started)
        viewModel.onNext(0)
        assertEquals(1 to Attempt.None, viewModel.prompt.position to viewModel.prompt.attempt)
    }

    @Test
    fun `the microphone goes off when the learner leaves or goes on`() = runTest {
        val viewModel = viewModel()
        viewModel.onListen()
        assertTrue(recognition.microphoneOn)
        viewModel.onStopListening()
        assertFalse(recognition.microphoneOn)
        assertEquals(Attempt.None, viewModel.prompt.attempt)

        viewModel.onListen()
        viewModel.onNext(0)
        assertFalse(recognition.microphoneOn)
        assertEquals(Attempt.None, viewModel.prompt.attempt)
    }

    @Test
    fun `a double tap does not skip an item, and the position survives a restart of the process`() = runTest {
        viewModel().run {
            onNext(0)
            onNext(0)
            assertEquals(1, prompt.position)
        }
        assertEquals(1, viewModel().prompt.position)
    }

    @Test
    fun `a lesson that was not started has nothing to say`() = runTest {
        progress.progress.value = LessonProgress()
        assertEquals(SpeakingUiState.Empty, viewModel().uiState.value)
    }
}
