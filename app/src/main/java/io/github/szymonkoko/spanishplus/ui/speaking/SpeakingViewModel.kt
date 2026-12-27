package io.github.szymonkoko.spanishplus.ui.speaking

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionFailure
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionResult
import io.github.szymonkoko.spanishplus.domain.audio.RecognitionSupport
import io.github.szymonkoko.spanishplus.domain.audio.SpeechRecognition
import io.github.szymonkoko.spanishplus.domain.audio.speakingItems
import io.github.szymonkoko.spanishplus.domain.audio.wasUnderstood
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SpeakingUiState {
    data object Loading : SpeakingUiState

    /** Nothing from the lesson was shown yet. */
    data object Empty : SpeakingUiState

    data class Prompt(
        /** Counted from 0. */
        val position: Int,
        val total: Int,
        val item: TextItem,
        /** Null until the phone answers. */
        val support: RecognitionSupport?,
        val attempt: Attempt,
        val spanishLocale: String,
    ) : SpeakingUiState

    data object Finished : SpeakingUiState
}

sealed interface Attempt {
    data object None : Attempt

    data object Listening : Attempt

    data class Heard(val text: String, val understood: Boolean) : Attempt

    data class Failed(val reason: RecognitionFailure) : Attempt
}

/**
 * Optional practice after a lesson. Nothing is stored and nothing depends on it. The microphone is only a
 * help: without it the learner says the text aloud and compares it with the model.
 */
class SpeakingViewModel(
    lessonId: String,
    contentRepository: ContentRepository,
    progressRepository: LessonProgressRepository,
    private val recognition: SpeechRecognition,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private class Material(val items: List<TextItem>, val spanishLocale: String)

    private val position: StateFlow<Int> = savedState.getStateFlow(POSITION, 0)
    private val support = MutableStateFlow<RecognitionSupport?>(null)
    private val attempt = MutableStateFlow<Attempt>(Attempt.None)
    private var listening: Job? = null

    val uiState: StateFlow<SpeakingUiState> = combine(
        flow {
            val catalog = contentRepository.catalog()
            val lesson = catalog.item(lessonId) as? Lesson
            val introduced = progressRepository.progress.first().introduced
            emit(Material(lesson?.let { speakingItems(catalog, it, introduced) }.orEmpty(), catalog.spanishLocale))
        },
        position,
        support,
        attempt,
    ) { material, position, support, attempt ->
        val item = material.items.getOrNull(position)
        when {
            material.items.isEmpty() -> SpeakingUiState.Empty
            item == null -> SpeakingUiState.Finished
            else -> SpeakingUiState.Prompt(
                position, material.items.size, item, support, attempt, material.spanishLocale,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SpeakingUiState.Loading)

    /** Runs again when the learner comes back, for example after installing a language. */
    fun checkSupport() {
        if (listening?.isActive == true) return
        viewModelScope.launch { support.value = recognition.support() }
    }

    /** Needs the microphone permission. */
    fun onListen() {
        val prompt = uiState.value as? SpeakingUiState.Prompt ?: return
        if (listening?.isActive == true || prompt.support in listOf(null, RecognitionSupport.UNAVAILABLE)) return
        attempt.value = Attempt.Listening
        listening = viewModelScope.launch {
            attempt.value = when (val result = recognition.listen()) {
                is RecognitionResult.Heard -> Attempt.Heard(
                    text = result.alternatives.first(),
                    understood = wasUnderstood(prompt.item.es, result.alternatives),
                )
                is RecognitionResult.Failed -> Attempt.Failed(result.reason)
            }
        }
    }

    /** Also when the app goes to the background, so the microphone is never on without the learner seeing it. */
    fun onStopListening() {
        listening?.cancel()
        if (attempt.value == Attempt.Listening) attempt.value = Attempt.None
    }

    /** [from] is the position the learner saw, so a double tap does not skip an item. */
    fun onNext(from: Int) {
        if (position.value != from) return
        onStopListening()
        attempt.value = Attempt.None
        savedState[POSITION] = from + 1
    }

    companion object {
        private const val POSITION = "position"

        fun factory(
            lessonId: String,
            content: ContentRepository,
            progress: LessonProgressRepository,
            recognition: SpeechRecognition,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { SpeakingViewModel(lessonId, content, progress, recognition, createSavedStateHandle()) }
        }
    }
}
