package io.github.szymonkoko.spanishplus.ui.placement

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.Language
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementResult
import io.github.szymonkoko.spanishplus.domain.placement.StartReason
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import io.github.szymonkoko.spanishplus.ui.components.SaveFailureMessage
import io.github.szymonkoko.spanishplus.ui.components.SkillResults
import io.github.szymonkoko.spanishplus.ui.components.labelRes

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
        PlacementUiState.Loading -> LoadingText(Modifier.padding(24.dp))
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
    PlacementLayout(
        actions = {
            Button(onStart, Modifier.fillMaxWidth()) { Text(stringResource(R.string.placement_start)) }
            TextButton(onLeave, Modifier.fillMaxWidth()) { Text(stringResource(leaveLabelRes)) }
        },
    ) {
        Heading(stringResource(R.string.placement_intro_title))
        Body(stringResource(R.string.placement_intro_body, state.questionCount))
        Body(stringResource(R.string.placement_intro_guessing))
        Body(stringResource(R.string.placement_intro_listening))
        Body(stringResource(R.string.placement_disclaimer))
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
    val question = state.question
    PlacementLayout(
        actions = {
            SaveFailureMessage(saveFailure)
            Button(onNext, Modifier.fillMaxWidth(), enabled = state.selected != null) {
                Text(
                    stringResource(
                        if (state.number < state.total) R.string.placement_next else R.string.placement_finish,
                    ),
                )
            }
            TextButton(onLeave, Modifier.fillMaxWidth()) { Text(stringResource(leaveLabelRes)) }
        },
    ) {
        Text(
            text = stringResource(R.string.placement_question_number, state.number, state.total),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        LinearProgressIndicator(
            progress = { state.number.toFloat() / state.total },
            // The text above already says it.
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        )
        state.dialogue?.let { dialogue ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(dialogue.situationPl, style = MaterialTheme.typography.labelLarge)
                    dialogue.lines.forEach { line ->
                        Text(
                            text = buildAnnotatedString {
                                append("${line.speaker}: ")
                                append(spanish(line.es, state.spanishLocale))
                            },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        }
        Text(
            text = question.promptPl,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        question.promptEs?.let {
            Text(spanish(it, state.spanishLocale), style = MaterialTheme.typography.headlineSmall)
        }
        Column(Modifier.selectableGroup()) {
            state.choiceOrder.forEach { index ->
                val choice = question.choices[index]
                RadioRow(selected = state.selected == index, onClick = { onSelect(index) }) {
                    Text(
                        text = when (question.choicesLanguage) {
                            Language.SPANISH -> spanish(choice, state.spanishLocale)
                            Language.POLISH -> AnnotatedString(choice)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            RadioRow(
                selected = state.selected == PlacementUiState.DONT_KNOW,
                onClick = { onSelect(PlacementUiState.DONT_KNOW) },
            ) {
                Text(stringResource(R.string.placement_dont_know), style = MaterialTheme.typography.bodyLarge)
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
    PlacementLayout(
        actions = {
            SaveFailureMessage(saveFailure)
            Button(onConfirm, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.placement_confirm, state.selectedStart.titlePl))
            }
            onKeepCurrent?.let {
                TextButton(it, Modifier.fillMaxWidth()) { Text(stringResource(R.string.placement_keep_current)) }
            }
        },
    ) {
        Heading(stringResource(R.string.placement_result_title))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(suggested.titlePl, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.lesson_level, stringResource(suggested.cefr.labelRes)),
                    style = MaterialTheme.typography.labelLarge,
                )
                Body(reasonFor(state.result))
            }
        }
        if (choosing) {
            Text(
                text = stringResource(R.string.placement_choose_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Column(Modifier.selectableGroup()) {
                state.lessons.forEachIndexed { index, lesson ->
                    RadioRow(selected = lesson.id == state.selectedStart.id, onClick = { onSelect(lesson.id) }) {
                        Text(
                            stringResource(
                                R.string.placement_lesson_choice,
                                index + 1,
                                lesson.titlePl,
                                stringResource(lesson.cefr.labelRes),
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        } else {
            OutlinedButton({ choosing = true }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.placement_choose_other))
            }
        }
        Text(
            text = stringResource(R.string.skills_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        SkillResults(state.result.skills)
        Body(stringResource(R.string.placement_disclaimer))
    }
}

@Composable
private fun reasonFor(result: PlacementResult): String = when (result.reason) {
    StartReason.NO_ANSWERS -> stringResource(R.string.placement_reason_no_answers)
    StartReason.GAP -> {
        val skills = result.gapSkills.map { stringResource(it.labelRes).lowercase() }
        stringResource(R.string.placement_reason_gap, skills.joinToString())
    }
    StartReason.NOT_CHECKED -> stringResource(R.string.placement_reason_not_checked)
    StartReason.ALL_CONFIRMED -> stringResource(R.string.placement_reason_all_confirmed)
}

/** Scrollable content above actions that stay visible. */
@Composable
private fun PlacementLayout(
    actions: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
            content = actions,
        )
    }
}

@Composable
private fun RadioRow(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        label()
    }
}

@Composable
private fun Heading(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.headlineMedium,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)

/** Marks the language, so a screen reader can use a Spanish voice inside the Polish UI. */
private fun spanish(text: String, locale: String): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(localeList = LocaleList(locale))) { append(text) }
}
