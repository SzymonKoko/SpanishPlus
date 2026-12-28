package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.DueReviewSource
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.review.ReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.Heading
import io.github.szymonkoko.spanishplus.ui.components.Illustration
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.PrimaryButton
import io.github.szymonkoko.spanishplus.ui.components.QuietButton
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import io.github.szymonkoko.spanishplus.ui.components.SaveFailureMessage
import io.github.szymonkoko.spanishplus.ui.components.ScreenWithActions
import io.github.szymonkoko.spanishplus.ui.components.SecondaryButton
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

@Composable
fun ReviewSessionRoute(
    minutes: Int?,
    contentRepository: ContentRepository,
    lessonProgressRepository: LessonProgressRepository,
    dueReviews: DueReviewSource,
    reviewRepository: ReviewRepository,
    learningLogRepository: LearningLogRepository,
    time: TimeSource,
    onClose: () -> Unit,
) {
    val viewModel: ReviewSessionViewModel = viewModel(
        factory = ReviewSessionViewModel.factory(
            minutes, contentRepository, lessonProgressRepository, dueReviews, reviewRepository,
            learningLogRepository, time,
        ),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val saveFailure by viewModel.saveFailure.collectAsStateWithLifecycle()
    val step = (state as? ReviewSessionUiState.InProgress)?.step
    val unsaved = step?.unsaved ?: (state as? ReviewSessionUiState.Finished)?.unsaved ?: false

    var leaving by rememberSaveable { mutableStateOf(false) }
    fun askToLeave() {
        if (step != null || unsaved) leaving = true else onClose()
    }

    BackHandler(enabled = step != null || unsaved) { askToLeave() }
    if (leaving) {
        LeaveDialog(
            unsaved = unsaved,
            savedTextRes = R.string.review_leave_saved,
            onConfirm = { leaving = false; onClose() },
            onDismiss = { leaving = false },
        )
    }
    when (val current = state) {
        ReviewSessionUiState.Loading -> LoadingText(Modifier.padding(Spacing.screen))
        is ReviewSessionUiState.InProgress -> LessonStep(
            state = current.step,
            saveFailure = saveFailure,
            onAnswer = { viewModel.onAnswer(current.step.position, it) },
            onNext = { viewModel.onNext(current.step.position) },
            onStop = ::askToLeave,
        )
        is ReviewSessionUiState.Finished -> ReviewFinished(
            state = current,
            saveFailure = saveFailure,
            onSaveAgain = viewModel::saveProgress,
            onGoOn = viewModel::onExtras,
            onClose = ::askToLeave,
        )
    }
}

@Composable
private fun ReviewFinished(
    state: ReviewSessionUiState.Finished,
    saveFailure: SaveFailure?,
    onSaveAgain: () -> Unit,
    onGoOn: () -> Unit,
    onClose: () -> Unit,
) {
    ScreenWithActions(
        actions = {
            if (saveFailure != null) {
                SaveFailureMessage(saveFailure)
                PrimaryButton(stringResource(R.string.lesson_save_again), onSaveAgain)
            }
            if (state.leftCount > 0) {
                SecondaryButton(stringResource(R.string.review_go_on), onGoOn, Modifier.fillMaxWidth())
            }
            // Only one button is the main one, and after a failed save it is the new try.
            if (saveFailure != null) {
                QuietButton(stringResource(R.string.review_close), onClose, Modifier.fillMaxWidth())
            } else {
                PrimaryButton(stringResource(R.string.review_close), onClose)
            }
        },
    ) {
        Illustration(R.drawable.illustration_session_done)
        Heading(stringResource(R.string.review_finish_title))
        if (state.answered > 0) Body(stringResource(R.string.finish_score, state.correct, state.answered))
        Body(
            if (state.leftCount > 0) {
                stringResource(R.string.review_finish_left, state.leftCount)
            } else {
                stringResource(R.string.review_all_done)
            },
        )
    }
}
