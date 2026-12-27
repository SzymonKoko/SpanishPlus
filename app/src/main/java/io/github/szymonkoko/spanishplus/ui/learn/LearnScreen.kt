package io.github.szymonkoko.spanishplus.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.placement.LessonEvidence
import io.github.szymonkoko.spanishplus.domain.placement.PathStatus
import io.github.szymonkoko.spanishplus.domain.placement.PathStep
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.labelRes

@Composable
fun LearnRoute(
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    lessonProgressRepository: LessonProgressRepository,
    onOpenLesson: (String) -> Unit,
    onTakeTest: () -> Unit,
) {
    val viewModel: LearnViewModel = viewModel(
        factory = LearnViewModel.factory(contentRepository, placementRepository, lessonProgressRepository),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val saveFailure by viewModel.saveFailure.collectAsStateWithLifecycle()
    LearnScreen(
        state = state,
        saveFailure = saveFailure,
        onOpenLesson = onOpenLesson,
        onStartFrom = viewModel::onStartFrom,
        onLessonSkippedChange = viewModel::onLessonSkippedChange,
        onTakeTest = onTakeTest,
    )
}

@Composable
fun LearnScreen(
    state: LearnUiState?,
    saveFailure: SaveFailure?,
    onOpenLesson: (String) -> Unit,
    onStartFrom: (String) -> Unit,
    onLessonSkippedChange: (String, Boolean) -> Unit,
    onTakeTest: () -> Unit,
) {
    ScreenScaffold(titleRes = R.string.learn_title, saveFailure = saveFailure) {
        if (state == null) {
            LoadingText()
            return@ScreenScaffold
        }
        val path = state.path
        Text(
            text = path.next?.let { stringResource(R.string.path_next, it.titlePl) }
                ?: stringResource(R.string.path_nothing_next),
            style = MaterialTheme.typography.titleMedium,
        )
        path.next?.let { lesson ->
            val started = path.steps.any { it.lesson.id == lesson.id && it.lessonStatus == LessonStatus.STARTED }
            Button({ onOpenLesson(lesson.id) }, Modifier.fillMaxWidth()) {
                Text(stringResource(if (started) R.string.path_continue_lesson else R.string.path_start_lesson))
            }
        }
        Text(stringResource(R.string.path_intro), style = MaterialTheme.typography.bodyMedium)

        path.otherSuggestion?.let { lesson ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.path_suggestion, lesson.titlePl),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button({ onStartFrom(lesson.id) }) { Text(stringResource(R.string.path_use_suggestion)) }
                }
            }
        }
        OutlinedButton(onTakeTest, Modifier.fillMaxWidth()) {
            Text(stringResource(if (state.testTaken) R.string.path_repeat_test else R.string.path_take_test))
        }

        path.steps.forEachIndexed { index, step ->
            if (index == 0 || path.steps[index - 1].lesson.cefr != step.lesson.cefr) {
                Text(
                    text = stringResource(R.string.path_level, stringResource(step.lesson.cefr.labelRes)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
            } else {
                HorizontalDivider()
            }
            LessonRow(
                number = index + 1,
                step = step,
                isNext = step.lesson.id == path.next?.id,
                testTaken = state.testTaken,
                onOpenLesson = onOpenLesson,
                onStartFrom = onStartFrom,
                onLessonSkippedChange = onLessonSkippedChange,
            )
        }
    }
}

@Composable
private fun LessonRow(
    number: Int,
    step: PathStep,
    isNext: Boolean,
    testTaken: Boolean,
    onOpenLesson: (String) -> Unit,
    onStartFrom: (String) -> Unit,
    onLessonSkippedChange: (String, Boolean) -> Unit,
) {
    val lesson = step.lesson
    // There is nothing left to plan or skip in it. It can still be opened and repeated.
    val done = step.status == PathStatus.PLANNED && step.lessonStatus == LessonStatus.COMPLETED
    Column {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(
                stringResource(R.string.path_lesson, number, lesson.titlePl),
                style = MaterialTheme.typography.titleMedium,
            )
            if (!done) Text(statusOf(step, isNext), style = MaterialTheme.typography.bodyMedium)
            when (step.lessonStatus) {
                LessonStatus.NOT_STARTED -> Unit
                LessonStatus.STARTED -> Text(
                    stringResource(R.string.path_status_started),
                    style = MaterialTheme.typography.bodyMedium,
                )
                LessonStatus.COMPLETED -> Text(
                    stringResource(R.string.path_status_completed),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (testTaken) Text(evidenceOf(step), style = MaterialTheme.typography.bodyMedium)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LessonAction(R.string.path_open, lesson.titlePl) { onOpenLesson(lesson.id) }
            when (step.status) {
                PathStatus.BEFORE_START -> Unit
                PathStatus.PLANNED -> if (!done) {
                    LessonAction(R.string.path_skip, lesson.titlePl) { onLessonSkippedChange(lesson.id, true) }
                }
                PathStatus.SKIPPED ->
                    LessonAction(R.string.path_restore, lesson.titlePl) { onLessonSkippedChange(lesson.id, false) }
            }
            if (!isNext) LessonAction(R.string.path_start_here, lesson.titlePl) { onStartFrom(lesson.id) }
        }
    }
}

/** The same label repeats on every lesson, so screen readers also get the lesson title. */
@Composable
private fun LessonAction(labelRes: Int, lessonTitle: String, onClick: () -> Unit) {
    val label = stringResource(labelRes)
    TextButton(onClick, Modifier.semantics { contentDescription = "$label: $lessonTitle" }) { Text(label) }
}

@Composable
private fun statusOf(step: PathStep, isNext: Boolean) = stringResource(
    when (step.status) {
        PathStatus.BEFORE_START -> R.string.path_status_before_start
        PathStatus.SKIPPED -> R.string.path_status_skipped
        PathStatus.PLANNED -> if (isNext) R.string.path_status_next else R.string.path_status_planned
    },
)

@Composable
private fun evidenceOf(step: PathStep) = stringResource(
    when (step.evidence) {
        LessonEvidence.CONFIRMED ->
            if (step.status == PathStatus.PLANNED && step.lessonStatus != LessonStatus.COMPLETED) {
                R.string.path_evidence_can_skip
            } else {
                R.string.path_evidence_confirmed
            }
        LessonEvidence.GAP -> R.string.path_evidence_gap
        LessonEvidence.NOT_CHECKED -> R.string.path_evidence_not_checked
    },
)
