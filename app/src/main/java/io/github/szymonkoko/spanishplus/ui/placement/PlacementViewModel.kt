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
import io.github.szymonkoko.spanishplus.domain.content.CourseUnit
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementResult
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.evaluatePlacement
import io.github.szymonkoko.spanishplus.domain.placement.maxPlacementQuestions
import io.github.szymonkoko.spanishplus.domain.placement.nextPlacementQuestion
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

    data class Intro(val maxQuestions: Int) : PlacementUiState

    data class Question(
        val number: Int,
        /** The test is often shorter, because it ends as soon as the start is found. */
        val maxQuestions: Int,
        /** Whether the selected answer ends the test. */
        val isLast: Boolean,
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
        /** The lessons to choose from, in path order. */
        val units: List<PlacementUnit>,
    ) : PlacementUiState

    data object Finished : PlacementUiState

    companion object {
        const val DONT_KNOW = -1

        /** The question is left out of the result, because it says nothing about the learner. */
        const val CANNOT_LISTEN = -2
    }
}

data class PlacementUnit(val unit: CourseUnit, val lessons: List<Lesson>)

/** Runs one attempt. Answers are stored when the last question is answered, not one by one. */
class PlacementViewModel(
    contentRepository: ContentRepository,
    private val placementRepository: PlacementRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** Survives rotation and process death, unlike a restart of the app. */
    private data class Attempt(
        val step: Step,
        /** The questions so far. The last one is on the screen. */
        val asked: List<String> = emptyList(),
        /** Also has the answers to questions the learner went back from, in case they are asked again. */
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

    fun onStartTest() {
        viewModelScope.launch {
            val first = nextPlacementQuestion(catalog.first(), emptyMap()) ?: return@launch
            update { Attempt(Step.QUESTIONS, asked = listOf(first.id)) }
        }
    }

    /** Goes straight to choosing a start. Used only before onboarding is finished. */
    fun onSkipTest() = update { Attempt(Step.SUGGESTION) }

    fun onChoiceSelected(exerciseId: String, choice: Int) =
        update { it.copy(selections = it.selections + (exerciseId to choice)) }

    fun onNext() {
        val state = uiState.value as? PlacementUiState.Question ?: return
        if (state.selected == null) return
        if (state.isLast) return finishTest()
        viewModelScope.launch {
            val catalog = catalog.first()
            update {
                // The UI state can lag behind: a double tap must not skip a question.
                val next = if (it.asked.lastOrNull() == state.exerciseId) nextQuestion(catalog, it) else null
                if (next == null) it else it.copy(asked = it.asked + next.id)
            }
        }
    }

    fun onBack() = update {
        when {
            it.step == Step.QUESTIONS && it.asked.size > 1 -> it.copy(asked = it.asked.dropLast(1))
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
        val finished = attempt.value?.takeIf { it.step == Step.QUESTIONS } ?: return
        // A second save would also reset a start picked right after the first one.
        if (isSaving) return
        saving = viewModelScope.launch {
            val answers = answers(catalog.first(), finished)
                .mapNotNull { (id, correct) -> correct?.let { id to it } }.toMap()
            val saved = saver.save { placementRepository.saveAnswers(answers) }
            if (saved) update { Attempt(Step.SUGGESTION) }
        }
    }

    private fun nextQuestion(catalog: ContentCatalog, attempt: Attempt) =
        nextPlacementQuestion(catalog, answers(catalog, attempt))

    /** Null for a question the learner could not listen to. */
    private fun answers(catalog: ContentCatalog, attempt: Attempt): Map<String, Boolean?> = attempt.asked.associateWith { id ->
        val selected = attempt.selections[id]
        if (selected == PlacementUiState.CANNOT_LISTEN) null
        else selected == (catalog.item(id) as? Exercise)?.question?.correctIndex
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
        Step.INTRO -> PlacementUiState.Intro(maxPlacementQuestions(catalog))
        Step.QUESTIONS -> {
            val exercise = catalog.item(attempt.asked.last()) as? Exercise
                // An update removed the question while the test was open.
                ?: return PlacementUiState.Intro(maxPlacementQuestions(catalog))
            val selected = attempt.selections[exercise.id]
            PlacementUiState.Question(
                number = attempt.asked.size,
                maxQuestions = maxPlacementQuestions(catalog),
                isLast = selected != null && nextQuestion(catalog, attempt) == null,
                exerciseId = exercise.id,
                question = exercise.question,
                dialogue = (exercise.payload as? ExercisePayload.MultipleChoice)?.dialogueId
                    ?.let { catalog.item(it) as? Dialogue },
                heard = (exercise.payload as? ExercisePayload.Listening)?.itemId?.let(catalog::item),
                choiceOrder = choiceOrder(exercise),
                selected = selected,
                spanishLocale = catalog.spanishLocale,
            )
        }
        Step.SUGGESTION -> {
            val result = evaluatePlacement(catalog, stored)
            PlacementUiState.Suggestion(
                result = result,
                selectedStart = catalog.lessons.find { it.id == attempt.selectedStartId } ?: result.suggestedStart,
                units = catalog.units.map { unit ->
                    PlacementUnit(unit, unit.lessons.mapNotNull { catalog.item(it) as? Lesson })
                },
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
