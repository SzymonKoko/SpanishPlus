package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.DueReviewSource
import io.github.szymonkoko.spanishplus.domain.lesson.Evaluation
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.Session
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPlan
import io.github.szymonkoko.spanishplus.domain.lesson.assembleSession
import io.github.szymonkoko.spanishplus.domain.lesson.lessonStatus
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.learningPath
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.review.ReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import kotlin.random.Random
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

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
    progressRepository: LessonProgressRepository,
    preferencesRepository: UserPreferencesRepository,
    dueReviews: DueReviewSource,
    reviewRepository: ReviewRepository,
    learningLog: LearningLogRepository,
    time: TimeSource,
    savedState: SavedStateHandle,
) : SessionViewModel(progressRepository, reviewRepository, learningLog, time, savedState) {

    private class Stored(
        val catalog: ContentCatalog,
        val dueItemIds: List<String>,
        val placement: PlacementState,
        val progress: LessonProgress,
        val preferences: UserPreferences,
    )

    val uiState: StateFlow<LessonUiState> = combine(
        combine(
            flow { emit(contentRepository.catalog()) },
            flow { emit(dueReviews.dueItemIds()) },
            placementRepository.state,
            progressRepository.progress,
            preferencesRepository.preferences,
            ::Stored,
        ),
        states,
        ::toUiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LessonUiState.Loading)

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

    private fun toUiState(stored: Stored, state: State): LessonUiState {
        val catalog = stored.catalog
        this.catalog = catalog
        val lesson = catalog.item(lessonId) as? Lesson ?: return LessonUiState.Loading
        val progress = stored.progress + state.unsaved
        val status = lessonStatus(catalog, lesson, progress)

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
        return stepOf(catalog, session, state.hasUnsaved) ?: LessonUiState.Finished(
            lesson = lesson,
            status = status,
            correct = session.correctCount,
            answered = session.outcomes.size,
            extraCount = session.extras.size,
            extraSeconds = state.extraSeconds,
            next = learningPath(catalog, stored.placement, progress).next,
            unsaved = state.hasUnsaved,
        )
    }

    companion object {
        val MINUTES_OPTIONS = UserPreferences.DAILY_GOAL_OPTIONS

        fun factory(
            lessonId: String,
            content: ContentRepository,
            placement: PlacementRepository,
            progress: LessonProgressRepository,
            preferences: UserPreferencesRepository,
            dueReviews: DueReviewSource,
            reviews: ReviewRepository,
            learningLog: LearningLogRepository,
            time: TimeSource,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LessonViewModel(
                    lessonId, content, placement, progress, preferences, dueReviews, reviews, learningLog, time,
                    createSavedStateHandle(),
                )
            }
        }
    }
}
