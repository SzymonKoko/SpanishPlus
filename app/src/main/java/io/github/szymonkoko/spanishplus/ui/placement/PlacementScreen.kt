package io.github.szymonkoko.spanishplus.ui.placement

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementResult
import io.github.szymonkoko.spanishplus.domain.placement.StartReason
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.AppText
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.CardTone
import io.github.szymonkoko.spanishplus.ui.components.ChoiceQuestion
import io.github.szymonkoko.spanishplus.ui.components.DialogueCard
import io.github.szymonkoko.spanishplus.ui.components.Heading
import io.github.szymonkoko.spanishplus.ui.components.Illustration
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.PrimaryButton
import io.github.szymonkoko.spanishplus.ui.components.ProgressBar
import io.github.szymonkoko.spanishplus.ui.components.QuietButton
import io.github.szymonkoko.spanishplus.ui.components.RadioRow
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import io.github.szymonkoko.spanishplus.ui.components.SaveFailureMessage
import io.github.szymonkoko.spanishplus.ui.components.ScreenWithActions
import io.github.szymonkoko.spanishplus.ui.components.SecondaryButton
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.components.SkillResults
import io.github.szymonkoko.spanishplus.ui.components.UnitHeader
import io.github.szymonkoko.spanishplus.ui.components.labelRes
import io.github.szymonkoko.spanishplus.ui.lesson.ListeningControls
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

/**
 * The placement flow. With [onCancel] it repeats the test from the learning path and can be left
 * without changes; without it, it is the onboarding that ends with choosing a start.
 */
@Composable
fun PlacementRoute(
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    onFinished: () -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    val viewModel: PlacementViewModel =
        viewModel(factory = PlacementViewModel.factory(contentRepository, placementRepository))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val saveFailure by viewModel.saveFailure.collectAsStateWithLifecycle()

    BackHandler(
        enabled = state is PlacementUiState.Question || state is PlacementUiState.Suggestion,
        onBack = viewModel::onBack,
    )
    when (val current = state) {
        PlacementUiState.Loading -> LoadingText(Modifier.padding(Spacing.screen))
        PlacementUiState.Finished -> LaunchedEffect(Unit) { onFinished() }
        is PlacementUiState.Intro -> PlacementIntro(
            state = current,
            onStart = viewModel::onStartTest,
            leaveLabelRes = if (onCancel == null) R.string.placement_skip else R.string.placement_cancel,
            onLeave = onCancel ?: viewModel::onSkipTest,
        )
        is PlacementUiState.Question -> PlacementQuestion(
            state = current,
            saveFailure = saveFailure,
            onSelect = { viewModel.onChoiceSelected(current.exerciseId, it) },
            onNext = viewModel::onNext,
            leaveLabelRes = if (onCancel == null) R.string.placement_skip else R.string.placement_cancel,
            onLeave = onCancel ?: viewModel::onSkipTest,
        )
        is PlacementUiState.Suggestion -> PlacementSuggestion(
            state = current,
            saveFailure = saveFailure,
            onSelect = viewModel::onStartSelected,
            onConfirm = viewModel::onConfirmStart,
            onKeepCurrent = onCancel,
        )
    }
}

@Composable
private fun PlacementIntro(
    state: PlacementUiState.Intro,
    onStart: () -> Unit,
    @StringRes leaveLabelRes: Int,
    onLeave: () -> Unit,
) {
    ScreenWithActions(
        actions = {
            PrimaryButton(stringResource(R.string.placement_start), onStart)
            QuietButton(stringResource(leaveLabelRes), onLeave, Modifier.fillMaxWidth())
        },
    ) {
        Illustration(R.drawable.illustration_placement)
        Heading(stringResource(R.string.placement_intro_title))
        Body(stringResource(R.string.placement_intro_body, state.maxQuestions))
        Body(stringResource(R.string.placement_intro_guessing))
        Body(stringResource(R.string.placement_intro_listening))
        Note(stringResource(R.string.placement_disclaimer))
    }
}

@Composable
private fun PlacementQuestion(
    state: PlacementUiState.Question,
    saveFailure: SaveFailure?,
    onSelect: (Int) -> Unit,
    onNext: () -> Unit,
    @StringRes leaveLabelRes: Int,
    onLeave: () -> Unit,
) = key(state.exerciseId) { // A new question starts scrolled to the top.
    ScreenWithActions(
        actions = {
            SaveFailureMessage(saveFailure)
            PrimaryButton(
                stringResource(if (state.isLast) R.string.placement_finish else R.string.placement_next),
                onNext,
                enabled = state.selected != null,
            )
            QuietButton(stringResource(leaveLabelRes), onLeave, Modifier.fillMaxWidth())
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppText(
                text = stringResource(R.string.placement_question_number, state.number, state.maxQuestions),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            ProgressBar(state.number.toFloat() / state.maxQuestions)
        }
        state.dialogue?.let { DialogueCard(it, state.spanishLocale) }
        state.heard?.let { ListeningControls(it) }
        ChoiceQuestion(
            question = state.question,
            choiceOrder = state.choiceOrder,
            selected = state.selected,
            onSelect = onSelect,
            spanishLocale = state.spanishLocale,
        ) {
            RadioRow(
                selected = state.selected == PlacementUiState.DONT_KNOW,
                onClick = { onSelect(PlacementUiState.DONT_KNOW) },
            ) { Body(stringResource(R.string.placement_dont_know)) }
            if (state.heard != null) {
                RadioRow(
                    selected = state.selected == PlacementUiState.CANNOT_LISTEN,
                    onClick = { onSelect(PlacementUiState.CANNOT_LISTEN) },
                ) { Body(stringResource(R.string.placement_cannot_listen)) }
            }
        }
    }
}

@Composable
private fun PlacementSuggestion(
    state: PlacementUiState.Suggestion,
    saveFailure: SaveFailure?,
    onSelect: (String) -> Unit,
    onConfirm: () -> Unit,
    onKeepCurrent: (() -> Unit)?,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val suggested = state.result.suggestedStart
    ScreenWithActions(
        actions = {
            SaveFailureMessage(saveFailure)
            PrimaryButton(stringResource(R.string.placement_confirm, state.selectedStart.titlePl), onConfirm)
            onKeepCurrent?.let {
                QuietButton(stringResource(R.string.placement_keep_current), it, Modifier.fillMaxWidth())
            }
        },
    ) {
        Heading(stringResource(R.string.placement_result_title))
        AppCard(tone = CardTone.HIGHLIGHT) {
            AppText(suggested.titlePl, style = MaterialTheme.typography.titleLarge)
            Note(stringResource(R.string.lesson_level, stringResource(suggested.cefr.labelRes)))
            Body(reasonFor(state.result))
        }
        if (choosing) {
            SectionTitle(R.string.placement_choose_title)
            LessonChoice(state, onSelect)
        } else {
            SecondaryButton(stringResource(R.string.placement_choose_other), { choosing = true }, Modifier.fillMaxWidth())
        }
        SectionTitle(R.string.skills_title, Modifier.padding(top = Spacing.sm))
        SkillResults(state.result.skills)
        Note(stringResource(R.string.placement_disclaimer))
    }
}

/** One unit is open at a time, so a full course stays short enough to look through. */
@Composable
private fun LessonChoice(state: PlacementUiState.Suggestion, onSelect: (String) -> Unit) {
    val selectedUnit = state.units.find { unit -> unit.lessons.any { it.id == state.selectedStart.id } }?.unit?.id
    var openUnit by rememberSaveable { mutableStateOf(selectedUnit) }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        state.units.forEach { (unit, lessons) ->
            val open = unit.id == openUnit
            UnitHeader(
                title = stringResource(R.string.placement_unit_choice, unit.titlePl, stringResource(unit.cefr.labelRes)),
                note = stringResource(R.string.unit_lessons, lessons.size),
                expanded = open,
                onToggle = { openUnit = if (open) null else unit.id },
            )
            if (open) {
                lessons.forEach { lesson ->
                    RadioRow(selected = lesson.id == state.selectedStart.id, onClick = { onSelect(lesson.id) }) {
                        Body(lesson.titlePl)
                    }
                }
            }
        }
    }
}

@Composable
private fun reasonFor(result: PlacementResult): String = when (result.reason) {
    StartReason.NO_ANSWERS -> stringResource(R.string.placement_reason_no_answers)
    StartReason.GAP -> stringResource(R.string.placement_reason_gap, gapSkills(result))
    StartReason.GAP_IN_UNIT -> stringResource(R.string.placement_reason_gap_in_unit, gapSkills(result))
    StartReason.NOT_CHECKED -> stringResource(R.string.placement_reason_not_checked)
    StartReason.ALL_CONFIRMED -> stringResource(R.string.placement_reason_all_confirmed)
}

@Composable
private fun gapSkills(result: PlacementResult): String =
    result.gapSkills.map { stringResource(it.labelRes).lowercase() }.joinToString()
