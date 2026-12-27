package io.github.szymonkoko.spanishplus.ui.placement

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.content.ChoicePayload
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentItem
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementResult
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.evaluatePlacement
import io.github.szymonkoko.spanishplus.ui.components.LearnerDataSaver
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import java.io.Serializable
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PlacementUiState {
    data object Loading : PlacementUiState

    data class Intro(val questionCount: Int) : PlacementUiState

    data class Question(
        val number: Int,
        val total: Int,
        val exerciseId: String,
        val question: ChoicePayload,
        /** Shown above the question. */
        val dialogue: Dialogue?,
        /** Played instead of shown. */
        val heard: ContentItem?,
        /** Indexes into the choices of [question], in display order. */
        val choiceOrder: List<Int>,
        /** An index into the choices, [DONT_KNOW], [CANNOT_LISTEN], or null before the learner picks something. */
        val selected: Int?,
        val spanishLocale: String,
    ) : PlacementUiState

    data class Suggestion(
        val result: PlacementResult,
        val selectedStart: Lesson,
        val lessons: List<Lesson>,
    ) : PlacementUiState

    data object Finished : PlacementUiState

    companion object {
        const val DONT_KNOW = -1

        /** The question is left out of the result, because it says nothing about the learner. */
        const val CANNOT_LISTEN = -2
    }
}

/** Runs one attempt. Answers are stored when the last question is answered, not one by one. */
class PlacementViewModel(
    contentRepository: ContentRepository,
    private val placementRepository: PlacementRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** Survives rotation and process death, unlike a restart of the app. */
    private data class Attempt(
        val step: Step,
        val questionIndex: Int = 0,
        val selections: Map<String, Int> = emptyMap(),
        val selectedStartId: String? = null,
    ) : Serializable

    private enum class Step { INTRO, QUESTIONS, SUGGESTION, FINISHED }

    private val catalog = flow { emit(contentRepository.catalog()) }
    private val attempt: StateFlow<Attempt?> = savedState.getStateFlow(ATTEMPT, null)

    private var saving: Job? = null
    private val isSaving get() = saving?.isActive == true

    private val saver = LearnerDataSaver()
    val saveFailure: StateFlow<SaveFailure?> = saver.failure

    val uiState: StateFlow<PlacementUiState> = combine(
        catalog,
        placementRepository.state,
        attempt,
        ::toUiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlacementUiState.Loading)

    init {
        if (attempt.value == null) {
            viewModelScope.launch {
                val stored = placementRepository.state.first()
                // The app was closed after the last question but before choosing a start.
                val unfinished = stored.startLessonId == null && stored.answers.isNotEmpty()
                savedState[ATTEMPT] = Attempt(if (unfinished) Step.SUGGESTION else Step.INTRO)
            }
        }
    }

    fun onStartTest() = update { Attempt(Step.QUESTIONS) }

    /** Goes straight to choosing a start. Used only before onboarding is finished. */
    fun onSkipTest() = update { Attempt(Step.SUGGESTION) }

    fun onChoiceSelected(exerciseId: String, choice: Int) =
        update { it.copy(selections = it.selections + (exerciseId to choice)) }

    fun onNext() {
        val state = uiState.value as? PlacementUiState.Question ?: return
        if (state.selected == null) return
        if (state.number < state.total) {
            // Not an increment, so that a double tap cannot skip a question.
            update { it.copy(questionIndex = state.number) }
        } else {
            finishTest()
        }
    }

    fun onBack() = update {
        when {
            it.step == Step.QUESTIONS && it.questionIndex > 0 -> it.copy(questionIndex = it.questionIndex - 1)
            else -> Attempt(Step.INTRO)
        }
    }

    fun onStartSelected(lessonId: String) {
        // The flow ends when the confirmed start is saved, so a change made meanwhile would be lost.
        if (isSaving) return
        update { it.copy(selectedStartId = lessonId) }
    }

    fun onConfirmStart() {
        val state = uiState.value as? PlacementUiState.Suggestion ?: return
        if (isSaving) return
        saving = viewModelScope.launch {
            val saved = saver.save { placementRepository.startFrom(state.selectedStart.id) }
            if (saved) update { it.copy(step = Step.FINISHED) }
        }
    }

    private fun finishTest() {
        // The UI state can lag behind: a second tap must not save the answers of the reset attempt.
        val selections = attempt.value?.takeIf { it.step == Step.QUESTIONS }?.selections ?: return
        // A second save would also reset a start picked right after the first one.
        if (isSaving) return
        saving = viewModelScope.launch {
            val questions = catalog.first().placementExercises
            val answers = questions.filter { selections[it.id] != PlacementUiState.CANNOT_LISTEN }
                .associate { it.id to (selections[it.id] == it.question.correctIndex) }
            val saved = saver.save { placementRepository.saveAnswers(answers) }
            if (saved) update { Attempt(Step.SUGGESTION) }
        }
    }

    private fun update(change: (Attempt) -> Attempt) {
        // The learner moved on, so the message would no longer describe the last action.
        saver.clearFailure()
        attempt.value?.let { savedState[ATTEMPT] = change(it) }
    }

    private fun toUiState(
        catalog: ContentCatalog,
        stored: PlacementState,
        attempt: Attempt?,
    ): PlacementUiState = when (attempt?.step) {
        null -> PlacementUiState.Loading
        Step.INTRO -> PlacementUiState.Intro(catalog.placementExercises.size)
        Step.QUESTIONS -> {
            val exercise = catalog.placementExercises[attempt.questionIndex]
            PlacementUiState.Question(
                number = attempt.questionIndex + 1,
                total = catalog.placementExercises.size,
                exerciseId = exercise.id,
                question = exercise.question,
                dialogue = (exercise.payload as? ExercisePayload.MultipleChoice)?.dialogueId
                    ?.let { catalog.item(it) as? Dialogue },
                heard = (exercise.payload as? ExercisePayload.Listening)?.itemId?.let(catalog::item),
                choiceOrder = choiceOrder(exercise),
                selected = attempt.selections[exercise.id],
                spanishLocale = catalog.spanishLocale,
            )
        }
        Step.SUGGESTION -> {
            val result = evaluatePlacement(catalog, stored.answers)
            PlacementUiState.Suggestion(
                result = result,
                selectedStart = catalog.lessons.find { it.id == attempt.selectedStartId } ?: result.suggestedStart,
                lessons = catalog.lessons,
            )
        }
        Step.FINISHED -> PlacementUiState.Finished
    }

    companion object {
        private const val ATTEMPT = "attempt"

        fun factory(content: ContentRepository, placement: PlacementRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { PlacementViewModel(content, placement, createSavedStateHandle()) } }
    }
}

/** Content validation guarantees that placement uses only exercises with choices. */
private val Exercise.question get() = payload as ChoicePayload

/** Shuffled, but always the same for one exercise, so the choices do not move after a rotation. */
internal fun choiceOrder(exercise: Exercise): List<Int> =
    exercise.question.choices.indices.shuffled(Random(exercise.id.hashCode()))
