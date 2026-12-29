package io.github.szymonkoko.spanishplus.ui.learn

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import io.github.szymonkoko.spanishplus.domain.content.CefrLevel
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.placement.LearningPath
import io.github.szymonkoko.spanishplus.domain.placement.LessonEvidence
import io.github.szymonkoko.spanishplus.domain.placement.PathStatus
import io.github.szymonkoko.spanishplus.domain.placement.PathStep
import io.github.szymonkoko.spanishplus.domain.placement.PathUnit
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.AppText
import io.github.szymonkoko.spanishplus.ui.components.Badge
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.CardTone
import io.github.szymonkoko.spanishplus.ui.components.Heading
import io.github.szymonkoko.spanishplus.ui.components.IconBadge
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.PrimaryButton
import io.github.szymonkoko.spanishplus.ui.components.QuietButton
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import io.github.szymonkoko.spanishplus.ui.components.SaveFailureMessage
import io.github.szymonkoko.spanishplus.ui.components.SecondaryButton
import io.github.szymonkoko.spanishplus.ui.components.UnitHeader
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
    Column(Modifier.fillMaxSize()) {
        if (state == null) {
            Column(Modifier.weight(1f).padding(horizontal = Spacing.screen, vertical = Spacing.lg)) {
                Heading(stringResource(R.string.learn_title))
                LoadingText(Modifier.padding(top = Spacing.lg))
            }
        } else {
            Path(state, onOpenLesson, onStartFrom, onLessonSkippedChange, onTakeTest, Modifier.weight(1f))
        }
        SaveFailureMessage(saveFailure, Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.sm))
    }
}

/** One row of the list below the introduction. */
private sealed interface PathRow {
    val key: String

    data class Level(val level: CefrLevel) : PathRow {
        override val key get() = level.name
    }

    data class Unit(val unit: PathUnit, val expanded: Boolean) : PathRow {
        override val key get() = unit.unit.id
    }

    data class Lesson(val step: PathStep) : PathRow {
        override val key get() = step.lesson.id
    }
}

private fun rowsOf(path: LearningPath, isExpanded: (PathUnit) -> Boolean): List<PathRow> = buildList {
    path.units.forEachIndexed { index, unit ->
        if (path.units.getOrNull(index - 1)?.unit?.cefr != unit.unit.cefr) add(PathRow.Level(unit.unit.cefr))
        val expanded = isExpanded(unit)
        add(PathRow.Unit(unit, expanded))
        if (expanded) unit.steps.forEach { add(PathRow.Lesson(it)) }
    }
}

/**
 * The whole course can have hundreds of lessons, so only the rows on the screen are drawn, and only the current
 * unit is open until the learner opens another one.
 */
@Composable
private fun Path(
    state: LearnUiState,
    onOpenLesson: (String) -> Unit,
    onStartFrom: (String) -> Unit,
    onLessonSkippedChange: (String, Boolean) -> Unit,
    onTakeTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val path = state.path
    val nextId = path.next?.id
    val currentUnitId = path.currentUnit?.unit?.id
    /** What the learner opened or closed, by unit ID. */
    var toggled by rememberSaveable { mutableStateOf(emptyMap<String, Boolean>()) }
    val rows = rowsOf(path) { toggled[it.unit.id] ?: (it.unit.id == currentUnitId) }

    /** The row above the next lesson, so the learner sees where it belongs. The first lesson shows the introduction. */
    fun position(): Int {
        val next = rows.indexOfFirst { it.key == nextId }
        return if (nextId == path.steps.first().lesson.id) 0 else next.coerceAtLeast(0)
    }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = position())
    var shownNextId by rememberSaveable { mutableStateOf(nextId) }
    val nextIsHidden = nextId != null && rows.none { it.key == nextId }
    LaunchedEffect(nextId, nextIsHidden) {
        if (nextId == shownNextId) return@LaunchedEffect
        if (nextIsHidden) {
            // The learner closed this unit earlier. Once it is open, the effect runs again and scrolls.
            currentUnitId?.let { toggled = toggled - it }
            return@LaunchedEffect
        }
        shownNextId = nextId
        list.scrollToItem(position())
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = list,
        contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item(key = "introduction") { Introduction(state, onStartFrom, onTakeTest) }
        items(rows, key = { it.key }, contentType = { it::class }) { row ->
            when (row) {
                is PathRow.Level -> AppText(
                    text = stringResource(R.string.path_level, stringResource(row.level.labelRes)),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = Spacing.sm).semantics { heading() },
                )
                is PathRow.Unit -> UnitHeader(
                    title = row.unit.unit.titlePl,
                    note = progressOf(row.unit),
                    expanded = row.expanded,
                    onToggle = { toggled = toggled + (row.unit.unit.id to !row.expanded) },
                )
                is PathRow.Lesson -> LessonRow(
                    step = row.step,
                    isNext = row.key == nextId,
                    testTaken = state.testTaken,
                    onOpenLesson = onOpenLesson,
                    onStartFrom = onStartFrom,
                    onLessonSkippedChange = onLessonSkippedChange,
                )
            }
        }
    }
}

@Composable
private fun Introduction(state: LearnUiState, onStartFrom: (String) -> Unit, onTakeTest: () -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Heading(stringResource(R.string.learn_title))
        if (state.path.next == null) {
            AppCard(tone = CardTone.HIGHLIGHT) { Body(stringResource(R.string.path_nothing_next)) }
        }
        state.path.otherSuggestion?.let { lesson ->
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
    }

@Composable
private fun progressOf(unit: PathUnit): String = when {
    unit.completedCount == 0 && unit.steps.all { it.status == PathStatus.BEFORE_START } ->
        stringResource(R.string.unit_before_start, unit.steps.size)
    else -> stringResource(R.string.unit_progress, unit.completedCount, unit.steps.size)
}

@Composable
private fun LessonRow(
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
    AppCard(tone = if (isNext) CardTone.HIGHLIGHT else CardTone.PLAIN) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            LessonBadge(step, isNext)
            Column(Modifier.weight(1f)) {
                AppText(
                    stringResource(R.string.path_lesson, step.number, lesson.titlePl),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (!done) Note(statusOf(step, isNext))
                when (step.lessonStatus) {
                    LessonStatus.NOT_STARTED -> Unit
                    LessonStatus.STARTED -> Note(stringResource(R.string.path_status_started))
                    LessonStatus.COMPLETED -> Note(stringResource(R.string.path_status_completed))
                }
                if (testTaken) evidenceOf(step)?.let { Note(stringResource(it)) }
            }
        }
        if (isNext) {
            val started = step.lessonStatus == LessonStatus.STARTED
            PrimaryButton(
                stringResource(if (started) R.string.path_continue_lesson else R.string.path_start_lesson),
                { onOpenLesson(lesson.id) },
            )
        }
        FlowRow {
            if (!isNext) LessonAction(R.string.path_open, lesson.titlePl) { onOpenLesson(lesson.id) }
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
private fun LessonBadge(step: PathStep, isNext: Boolean) {
    val colors = MaterialTheme.colorScheme
    if (step.lessonStatus == LessonStatus.COMPLETED) {
        IconBadge(R.drawable.ic_check)
    } else {
        Badge(container = if (isNext) colors.primary else colors.surfaceContainerHigh) {
            Text(
                text = step.number.toString(),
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

/** Null when the test asked nothing about the lesson, which is true for most of a long course. */
@StringRes
private fun evidenceOf(step: PathStep): Int? = when (step.evidence) {
    LessonEvidence.CONFIRMED ->
        if (step.status == PathStatus.PLANNED && step.lessonStatus != LessonStatus.COMPLETED) {
            R.string.path_evidence_can_skip
        } else {
            R.string.path_evidence_confirmed
        }
    LessonEvidence.GAP -> R.string.path_evidence_gap
    LessonEvidence.NOT_CHECKED -> null
}
