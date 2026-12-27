package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.DueReviewSource
import io.github.szymonkoko.spanishplus.domain.lesson.Evaluation
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.lesson.Session
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPlan
import io.github.szymonkoko.spanishplus.domain.lesson.assembleSession
import io.github.szymonkoko.spanishplus.domain.lesson.evaluate
import io.github.szymonkoko.spanishplus.domain.lesson.isComplete
import io.github.szymonkoko.spanishplus.domain.lesson.lessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.payloadOf
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.learningPath
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.ui.components.LearnerDataSaver
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

sealed interface LessonUiState {
    data object Loading : LessonUiState

    /** Before a session: the learner sees what fits in the chosen time. */
    data class Start(
        val lesson: Lesson,
        val status: LessonStatus,
        val minutes: Int,
        val plan: SessionPlan,
    ) : LessonUiState

    data class Step(
        /** Counted from 0. Events carry it back, so that a double tap cannot act on the next step. */
        val position: Int,
        val total: Int,
        val activity: Activity,
        val content: StepContent,
        /** The checked answer with its [evaluation]. Null while the learner is still working. */
        val answer: Answer?,
        val evaluation: Evaluation?,
        val explanationPl: String?,
        val spanishLocale: String,
        val unsaved: Boolean,
    ) : LessonUiState

    data class Finished(
        val lesson: Lesson,
        val status: LessonStatus,
        /** First answers in this session only. */
        val correct: Int,
        val answered: Int,
        val extraCount: Int,
        val extraSeconds: Int,
        /** What the learning path points to now. It is the same lesson when that is not completed. */
        val next: Lesson?,
        val unsaved: Boolean,
    ) : LessonUiState
}

/** Runs one session of a lesson. Every answer is saved at once, so an interrupted lesson continues later. */
class LessonViewModel(
    private val lessonId: String,
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    private val progressRepository: LessonProgressRepository,
    preferencesRepository: UserPreferencesRepository,
    dueReviews: DueReviewSource,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** Survives rotation and process death. After the learner closes the app, stored progress is enough. */
    @Serializable
    private data class State(
        /** Null means the daily goal. */
        val minutes: Int? = null,
        val session: Session? = null,
        val extraSeconds: Int = 0,
        /** Answers that could not be stored yet. They are sent again with the next save. */
        val unsaved: LessonProgress = LessonProgress(),
    )

    private class Stored(
        val catalog: ContentCatalog,
        val dueItemIds: List<String>,
        val placement: PlacementState,
        val progress: LessonProgress,
        val preferences: UserPreferences,
    )

    private val saver = LearnerDataSaver()
    val saveFailure: StateFlow<SaveFailure?> = saver.failure
    private var saving: Job? = null

    private var state: State
        get() = restore(savedState[STATE])
        set(value) {
            savedState[STATE] = Json.encodeToString(value)
        }

    private var catalog: ContentCatalog? = null

    val uiState: StateFlow<LessonUiState> = combine(
        combine(
            flow { emit(contentRepository.catalog()) },
            flow { emit(dueReviews.dueItemIds()) },
            placementRepository.state,
            progressRepository.progress,
            preferencesRepository.preferences,
            ::Stored,
        ),
        savedState.getStateFlow<String?>(STATE, null).map(::restore),
        ::toUiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LessonUiState.Loading)

    init {
        // Answers that were not stored before Android closed the app.
        saveProgress()
    }

    fun onMinutesSelected(minutes: Int) {
        state = state.copy(minutes = minutes)
    }

    fun onStart() {
        val plan = (uiState.value as? LessonUiState.Start)?.plan ?: return
        state = state.copy(
            session = Session(plan.activities, plan.extras, seed = Random.nextInt()),
            extraSeconds = plan.extraSeconds,
        )
    }

    /** Checks the answer. For a recall card the learner has already seen the solution, so the session moves on. */
    fun onAnswer(position: Int, answer: Answer) {
        val session = sessionAt(position) ?: return
        val activity = session.current ?: return
        val catalog = catalog ?: return
        val payload = payloadOf(catalog, activity) ?: return
        if (session.answer != null || !isComplete(payload, answer)) return

        val outcome = evaluate(catalog, payload, answer).outcome
        val answered = session.answered(answer, outcome)
        state = state.copy(session = if (payload is ExercisePayload.RecallCard) answered.next() else answered)
        if (!activity.retry) save(LessonProgress(results = mapOf(activity.contentId to outcome)))
    }

    /** Leaves a new item or the feedback on an answer. */
    fun onNext(position: Int) {
        val session = sessionAt(position) ?: return
        val activity = session.current ?: return
        val introduction = activity.kind == Activity.Kind.INTRODUCE
        if (!introduction && session.answer == null) return
        state = state.copy(session = session.next())
        if (introduction) save(LessonProgress(introduced = setOf(activity.contentId)))
    }

    fun onExtras() {
        val session = state.session ?: return
        if (session.current == null) state = state.copy(session = session.withExtras())
    }

    /** Also runs before every later save, so the learner can simply go on after a failure. */
    fun saveProgress() {
        // The running save picks up whatever was added meanwhile.
        if (saving?.isActive == true) return
        saving = viewModelScope.launch {
            // An answer given just before leaving the lesson must still be written.
            withContext(NonCancellable) {
                while (!state.unsaved.isEmpty) {
                    val batch = state.unsaved
                    if (!saver.save { progressRepository.add(batch) }) break
                    state = state.copy(unsaved = state.unsaved - batch)
                }
            }
        }
    }

    private fun save(new: LessonProgress) {
        state = state.copy(unsaved = state.unsaved + new)
        saveProgress()
    }

    private fun sessionAt(position: Int) = state.session?.takeIf { it.position == position }

    private fun toUiState(stored: Stored, state: State): LessonUiState {
        val catalog = stored.catalog
        this.catalog = catalog
        val lesson = catalog.item(lessonId) as? Lesson ?: return LessonUiState.Loading
        val progress = stored.progress + state.unsaved
        val status = lessonStatus(catalog, lesson, progress)
        val unsaved = !state.unsaved.isEmpty

        val session = state.session?.takeIf { fits(catalog, it) }
        if (session == null) {
            val minutes = state.minutes ?: stored.preferences.dailyGoalMinutes
            return LessonUiState.Start(
                lesson = lesson,
                status = status,
                minutes = minutes,
                plan = assembleSession(catalog, lesson, progress, stored.dueItemIds, minutes),
            )
        }
        val activity = session.current ?: return LessonUiState.Finished(
            lesson = lesson,
            status = status,
            correct = session.outcomes.count { it.value != Outcome.WRONG },
            answered = session.outcomes.size,
            extraCount = session.extras.size,
            extraSeconds = state.extraSeconds,
            next = learningPath(catalog, stored.placement, progress).next,
            unsaved = unsaved,
        )
        return LessonUiState.Step(
            position = session.position,
            total = session.queue.size,
            activity = activity,
            content = stepContent(catalog, activity, session.seed),
            answer = session.answer,
            evaluation = session.answer?.let { evaluate(catalog, payloadOf(catalog, activity)!!, it) },
            explanationPl = explanationOf(catalog, activity),
            spanishLocale = catalog.spanishLocale,
            unsaved = unsaved,
        )
    }

    /** A session restored after an app update may refer to content that was removed or changed. */
    private fun fits(catalog: ContentCatalog, session: Session): Boolean {
        val exists = (session.queue + session.extras).all { catalog.item(it.contentId) != null }
        val answer = session.answer ?: return exists
        val payload = session.current?.let { payloadOf(catalog, it) }
        return exists && payload != null && isComplete(payload, answer)
    }

    /**
     * Android can restore a state saved by an older app version. If it is not readable, the lesson starts
     * again from the stored progress, and answers that were not stored yet are still recovered if possible.
     */
    private fun restore(saved: String?): State {
        if (saved == null) return State()
        return try {
            Json.decodeFromString<State>(saved)
        } catch (_: SerializationException) {
            State(unsaved = unsavedIn(saved))
        }
    }

    private fun unsavedIn(saved: String): LessonProgress = try {
        Json.parseToJsonElement(saved).jsonObject["unsaved"]?.let { Json.decodeFromJsonElement<LessonProgress>(it) }
    } catch (_: IllegalArgumentException) { // Also covers SerializationException.
        null
    } ?: LessonProgress()

    companion object {
        private const val STATE = "state"

        /** One choice shorter than the daily goals, for a day with only a few minutes. */
        val MINUTES_OPTIONS = listOf(5) + UserPreferences.DAILY_GOAL_OPTIONS

        fun factory(
            lessonId: String,
            content: ContentRepository,
            placement: PlacementRepository,
            progress: LessonProgressRepository,
            preferences: UserPreferencesRepository,
            dueReviews: DueReviewSource,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LessonViewModel(
                    lessonId, content, placement, progress, preferences, dueReviews, createSavedStateHandle(),
                )
            }
        }
    }
}

/** The exercise's own explanation, or the note of the recalled word or phrase. */
private fun explanationOf(catalog: ContentCatalog, activity: Activity): String? {
    val item = catalog.item(activity.contentId)
    (item as? Exercise)?.explanationPl?.let { return it }
    val recalled = (payloadOf(catalog, activity) as? ExercisePayload.RecallCard)?.itemId?.let(catalog::item)
    return when (recalled) {
        is VocabularyItem -> recalled.notePl
        is Phrase -> recalled.notePl
        else -> null
    }
}
