package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.DueReviewSource
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.reviewSession
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.review.ReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import kotlin.random.Random
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ReviewSessionUiState {
    data object Loading : ReviewSessionUiState

    data class InProgress(val step: LessonUiState.Step) : ReviewSessionUiState

    data class Finished(
        /** First answers in this session only. */
        val correct: Int,
        val answered: Int,
        /** Due items that were not in this session. */
        val leftCount: Int,
        /** Whether some of them can be added to this session. */
        val canGoOn: Boolean,
        val unsaved: Boolean,
    ) : ReviewSessionUiState
}

/** Reviews what is due without a lesson. It starts at once, because the review tab already showed what waits. */
class ReviewSessionViewModel(
    /** Null means everything that is due. */
    minutes: Int?,
    contentRepository: ContentRepository,
    progressRepository: LessonProgressRepository,
    dueReviews: DueReviewSource,
    reviewRepository: ReviewRepository,
    learningLog: LearningLogRepository,
    time: TimeSource,
    savedState: SavedStateHandle,
) : SessionViewModel(progressRepository, reviewRepository, learningLog, time, savedState) {

    val uiState: StateFlow<ReviewSessionUiState> =
        combine(flow { emit(contentRepository.catalog()) }, states) { catalog, state ->
            this.catalog = catalog
            val session = state.session?.takeIf { fits(catalog, it) }
                ?: return@combine ReviewSessionUiState.Loading
            stepOf(catalog, session, state.hasUnsaved)?.let { ReviewSessionUiState.InProgress(it) }
                ?: ReviewSessionUiState.Finished(
                    correct = session.correctCount,
                    answered = session.outcomes.size,
                    leftCount = session.extras.size + session.waiting,
                    canGoOn = session.extras.isNotEmpty(),
                    unsaved = state.hasUnsaved,
                )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReviewSessionUiState.Loading)

    init {
        viewModelScope.launch {
            val catalog = contentRepository.catalog()
            if (state.session?.takeIf { fits(catalog, it) } == null) {
                val due = dueReviews.dueItemIds()
                state = state.copy(session = reviewSession(due, minutes, seed = Random.nextInt()))
            }
        }
    }

    companion object {
        fun factory(
            minutes: Int?,
            content: ContentRepository,
            progress: LessonProgressRepository,
            dueReviews: DueReviewSource,
            reviews: ReviewRepository,
            learningLog: LearningLogRepository,
            time: TimeSource,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ReviewSessionViewModel(
                    minutes, content, progress, dueReviews, reviews, learningLog, time, createSavedStateHandle(),
                )
            }
        }
    }
}
