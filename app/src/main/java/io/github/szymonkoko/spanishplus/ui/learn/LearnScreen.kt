package io.github.szymonkoko.spanishplus.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.AppText
import io.github.szymonkoko.spanishplus.ui.components.Badge
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.CardTone
import io.github.szymonkoko.spanishplus.ui.components.IconBadge
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.PrimaryButton
import io.github.szymonkoko.spanishplus.ui.components.QuietButton
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.SecondaryButton
import io.github.szymonkoko.spanishplus.ui.components.labelRes
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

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
        AppCard(tone = CardTone.HIGHLIGHT) {
            AppText(
                text = path.next?.let { stringResource(R.string.path_next, it.titlePl) }
                    ?: stringResource(R.string.path_nothing_next),
                style = MaterialTheme.typography.titleMedium,
            )
            path.next?.let { lesson ->
                val started = path.steps.any { it.lesson.id == lesson.id && it.lessonStatus == LessonStatus.STARTED }
                PrimaryButton(
                    stringResource(if (started) R.string.path_continue_lesson else R.string.path_start_lesson),
                    { onOpenLesson(lesson.id) },
                )
            }
        }
        path.otherSuggestion?.let { lesson ->
            AppCard {
                Body(stringResource(R.string.path_suggestion, lesson.titlePl))
                SecondaryButton(stringResource(R.string.path_use_suggestion), { onStartFrom(lesson.id) })
            }
        }
        Note(stringResource(R.string.path_intro))
        SecondaryButton(
            text = stringResource(if (state.testTaken) R.string.path_repeat_test else R.string.path_take_test),
            onClick = onTakeTest,
            modifier = Modifier.fillMaxWidth(),
        )

        path.steps.forEachIndexed { index, step ->
            if (index == 0 || path.steps[index - 1].lesson.cefr != step.lesson.cefr) {
                AppText(
                    text = stringResource(R.string.path_level, stringResource(step.lesson.cefr.labelRes)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = Spacing.sm).semantics { heading() },
                )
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
    AppCard {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            LessonBadge(number, step, isNext)
            Column(Modifier.weight(1f)) {
                AppText(
                    stringResource(R.string.path_lesson, number, lesson.titlePl),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (!done) Note(statusOf(step, isNext))
                when (step.lessonStatus) {
                    LessonStatus.NOT_STARTED -> Unit
                    LessonStatus.STARTED -> Note(stringResource(R.string.path_status_started))
                    LessonStatus.COMPLETED -> Note(stringResource(R.string.path_status_completed))
                }
                if (testTaken) Note(evidenceOf(step))
            }
        }
        FlowRow {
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
    QuietButton(label, onClick, Modifier.semantics { contentDescription = "$label: $lessonTitle" })
}

/** The number of the lesson, or a check mark for a completed one. The text next to it says the same. */
@Composable
private fun LessonBadge(number: Int, step: PathStep, isNext: Boolean) {
    val colors = MaterialTheme.colorScheme
    if (step.lessonStatus == LessonStatus.COMPLETED) {
        IconBadge(R.drawable.ic_check)
    } else {
        Badge(container = if (isNext) colors.primary else colors.surfaceContainerHigh) {
            Text(
                text = number.toString(),
                // The badge does not grow with the font. The title repeats the number at full size.
                style = MaterialTheme.typography.titleMedium.copy(fontSize = with(LocalDensity.current) { 17.dp.toSp() }),
                color = if (isNext) colors.onPrimary else colors.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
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
