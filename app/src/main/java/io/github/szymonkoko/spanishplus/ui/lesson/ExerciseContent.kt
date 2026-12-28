package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.audio.utterance
import io.github.szymonkoko.spanishplus.domain.audio.utterances
import io.github.szymonkoko.spanishplus.domain.content.Language
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.esWithArticle
import io.github.szymonkoko.spanishplus.ui.audio.PlayButtons
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.AppText
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.ChoiceQuestion
import io.github.szymonkoko.spanishplus.ui.components.DialogueCard
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.components.Tile
import io.github.szymonkoko.spanishplus.ui.components.inLanguage
import io.github.szymonkoko.spanishplus.ui.components.labelled
import io.github.szymonkoko.spanishplus.ui.components.polish
import io.github.szymonkoko.spanishplus.ui.components.spanish
import io.github.szymonkoko.spanishplus.ui.theme.Sizes
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

/**
 * Draws one exercise by its type. [answer] is what the learner has entered so far, possibly incomplete,
 * and every change goes to [onAnswerChange]. With [checked] the exercise is read-only.
 */
@Composable
fun ColumnScope.ExerciseContent(
    content: StepContent,
    answer: Answer?,
    onAnswerChange: (Answer) -> Unit,
    /** The text field of a typed answer. It keeps the cursor, which the answer itself does not need. */
    field: TextFieldValue,
    onFieldChange: (TextFieldValue) -> Unit,
    onSubmit: () -> Unit,
    checked: Boolean,
    spanishLocale: String,
) {
    when (content) {
        is StepContent.Translation -> {
            val toSpanish = content.payload.direction == TranslationDirection.POLISH_TO_SPANISH
            SectionTitle(if (toSpanish) R.string.exercise_translate_to_es else R.string.exercise_translate_to_pl)
            Prompt(
                inLanguage(
                    content.payload.prompt,
                    if (toSpanish) Language.POLISH else Language.SPANISH,
                    spanishLocale,
                ),
            )
            TypedAnswer(field, onFieldChange, onSubmit, checked)
        }
        is StepContent.Cloze -> {
            SectionTitle(R.string.exercise_cloze)
            Prompt(spanish(content.payload.textEs, spanishLocale))
            Body(content.payload.pl)
            content.payload.baseFormEs?.let { baseForm ->
                Text(
                    text = labelled(stringResource(R.string.exercise_cloze_base_form), spanish(baseForm, spanishLocale)),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            TypedAnswer(field, onFieldChange, onSubmit, checked)
        }
        is StepContent.Matching -> MatchingContent(
            content = content,
            pairs = (answer as? Answer.Matched)?.pairs.orEmpty(),
            onPairsChange = { onAnswerChange(Answer.Matched(it)) },
            enabled = !checked,
            spanishLocale = spanishLocale,
        )
        is StepContent.Ordering -> {
            OrderingContent(
                content = content,
                picked = (answer as? Answer.Ordered)?.tokens.orEmpty(),
                onPickedChange = { onAnswerChange(Answer.Ordered(it)) },
                enabled = !checked,
                spanishLocale = spanishLocale,
            )
            if (checked) PlayButtons(listOf(content.sentence.utterance), spokenLabel = content.sentence.es)
        }
        is StepContent.Choice -> {
            content.dialogue?.let {
                DialogueCard(it, spanishLocale, showTranslation = checked)
                if (checked) PlayButtons(it.utterances)
            }
            ChoiceQuestion(
                question = content.payload,
                choiceOrder = content.order,
                selected = (answer as? Answer.Chosen)?.index,
                onSelect = { onAnswerChange(Answer.Chosen(it)) },
                spanishLocale = spanishLocale,
                enabled = !checked,
            )
        }
        is StepContent.Listening ->
            ListeningContent(content, answer as? Answer.Chosen, onAnswerChange, checked, spanishLocale)
        // They have no answer to check, so the step screen draws them on its own.
        is StepContent.NewItem, is StepContent.Recall -> Unit
    }
}

@Composable
fun RecallContent(content: StepContent.Recall, revealed: Boolean, explanationPl: String?, spanishLocale: String) {
    val toSpanish = content.direction == TranslationDirection.POLISH_TO_SPANISH
    val es = spanish(content.item.esWithArticle, spanishLocale)
    val pl = polish(content.item.pl)
    SectionTitle(if (toSpanish) R.string.exercise_recall_es else R.string.exercise_recall_pl)
    AppCard {
        Prompt(if (toSpanish) pl else es)
        if (!toSpanish) PlayButtons(listOf(content.item.utterance), spokenLabel = content.item.es)
        if (revealed) {
            HorizontalDivider()
            Prompt(if (toSpanish) es else pl)
            if (toSpanish) PlayButtons(listOf(content.item.utterance), spokenLabel = content.item.es)
            explanationPl?.let { Body(it) }
        }
    }
}

@Composable
private fun Prompt(text: AnnotatedString) = Text(text, style = MaterialTheme.typography.headlineSmall)

@Composable
private fun TypedAnswer(
    field: TextFieldValue,
    onFieldChange: (TextFieldValue) -> Unit,
    onSubmit: () -> Unit,
    checked: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedTextField(
        value = field,
        onValueChange = onFieldChange,
        label = { AppText(stringResource(R.string.exercise_answer_label)) },
        // Not disabled, because the learner compares it with the solution and gray text is hard to read.
        readOnly = checked,
        // A long answer is shown whole next to the solution. While typing, Enter has to submit it.
        singleLine = !checked,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = MaterialTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerLowest,
            unfocusedContainerColor = colors.surfaceContainerLowest,
        ),
        // Corrections would change the answer. Some keyboards still show suggestions.
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The letters that accepted answers need and a Polish keyboard hides. They fit in one row, above the
 * keyboard. "¿" and "¡" are not required in an answer.
 */
internal val SPANISH_LETTERS = listOf("á", "é", "í", "ó", "ú", "ñ")

/** Whether the answer is typed in Spanish. */
internal val StepContent.needsSpanishLetters: Boolean
    get() = this is StepContent.Cloze ||
        this is StepContent.Translation && payload.direction == TranslationDirection.POLISH_TO_SPANISH

/** Belongs to the actions below the content, so that it stays above the keyboard with any font size. */
@Composable
internal fun SpanishLetters(field: TextFieldValue, onFieldChange: (TextFieldValue) -> Unit) =
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SPANISH_LETTERS.forEach { letter ->
            val description = stringResource(R.string.exercise_insert_letter, letter)
            FilledTonalButton(
                onClick = {
                    val start = field.selection.min
                    onFieldChange(
                        TextFieldValue(
                            text = field.text.replaceRange(start, field.selection.max, letter),
                            selection = TextRange(start + letter.length),
                        ),
                    )
                },
                contentPadding = PaddingValues(0.dp),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = Sizes.touchTarget)
                    .semantics { contentDescription = description },
            ) { Text(letter, style = MaterialTheme.typography.titleMedium) }
        }
    }

@Composable
private fun MatchingContent(
    content: StepContent.Matching,
    pairs: Map<String, String>,
    onPairsChange: (Map<String, String>) -> Unit,
    enabled: Boolean,
    spanishLocale: String,
) {
    var selectedEs by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPl by rememberSaveable { mutableStateOf<String?>(null) }

    fun pairUp() {
        val es = selectedEs ?: return
        val pl = selectedPl ?: return
        selectedEs = null
        selectedPl = null
        onPairsChange(pairs + (es to pl))
    }

    SectionTitle(R.string.exercise_matching)
    if (enabled) Note(stringResource(R.string.exercise_matching_hint))
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            content.spanish.forEach { item ->
                MatchTile(
                    text = spanish(item.esWithArticle, spanishLocale),
                    selected = selectedEs == item.id,
                    pairNumber = pairs.keys.indexOf(item.id) + 1,
                    pairedWith = content.polish.find { it.id == pairs[item.id] }?.pl,
                    enabled = enabled,
                    onClick = {
                        if (item.id in pairs) {
                            onPairsChange(pairs - item.id)
                        } else {
                            selectedEs = item.id.takeIf { it != selectedEs }
                            pairUp()
                        }
                    },
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            content.polish.forEach { item ->
                MatchTile(
                    text = polish(item.pl),
                    selected = selectedPl == item.id,
                    pairNumber = pairs.values.indexOf(item.id) + 1,
                    pairedWith = content.spanish.find { pairs[it.id] == item.id }?.esWithArticle,
                    enabled = enabled,
                    onClick = {
                        if (item.id in pairs.values) {
                            onPairsChange(pairs.filterValues { it != item.id })
                        } else {
                            selectedPl = item.id.takeIf { it != selectedPl }
                            pairUp()
                        }
                    },
                )
            }
        }
    }
}

/**
 * The state is written out, so it does not depend on color. [pairNumber] is 0 for an unpaired tile. A screen
 * reader also hears [pairedWith], because a number says nothing without seeing the other tile.
 */
@Composable
private fun MatchTile(
    text: AnnotatedString,
    selected: Boolean,
    pairNumber: Int,
    pairedWith: String?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val state = when {
        pairNumber > 0 -> stringResource(R.string.exercise_matching_pair, pairNumber)
        selected -> stringResource(R.string.exercise_matching_selected)
        else -> null
    }
    val spokenState =
        if (pairedWith == null) state else stringResource(R.string.exercise_matching_paired, pairNumber, pairedWith)
    val stateLine = MaterialTheme.typography.labelMedium.lineHeight
    Tile(
        selected = state != null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { spokenState?.let { stateDescription = it } },
    ) {
        Column(Modifier.heightIn(min = Sizes.touchTarget).padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
            // The line below is always there, so the tiles do not move under the learner's finger. While it is
            // empty, the word sits in the middle of the tile.
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.offset {
                    IntOffset(0, if (state == null) stateLine.roundToPx() / 2 else 0)
                },
            )
            AppText(
                text = state.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun OrderingContent(
    content: StepContent.Ordering,
    picked: List<String>,
    onPickedChange: (List<String>) -> Unit,
    enabled: Boolean,
    spanishLocale: String,
) {
    // A token can occur twice in a sentence, so each picked one removes a single copy.
    val left = content.tokens.toMutableList().apply { picked.forEach { remove(it) } }
    val addLabel = stringResource(R.string.exercise_ordering_add)
    val removeLabel = stringResource(R.string.exercise_ordering_remove)

    SectionTitle(R.string.exercise_ordering)
    Prompt(polish(content.sentence.pl))
    if (enabled) Note(stringResource(R.string.exercise_ordering_hint))
    val sentenceLabel = stringResource(R.string.exercise_ordering_sentence)
    val emptyLabel = stringResource(R.string.exercise_ordering_empty)
    Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.large)) {
        // The tiles are read one by one, so the whole sentence is announced after every change. This is not on the
        // container itself, because a screen reader would then read all tiles again after the sentence. It has a text
        // from the start, because a screen reader skips an empty element and would miss the first word.
        Box(
            Modifier.matchParentSize().semantics {
                liveRegion = LiveRegionMode.Polite
                text = labelled(
                    sentenceLabel,
                    if (picked.isEmpty()) polish(emptyLabel) else spanish(picked.joinToString(" "), spanishLocale),
                )
            },
        )
        WordTiles(Modifier.heightIn(min = 120.dp).padding(Spacing.md)) {
            picked.forEachIndexed { index, token ->
                WordTile(spanish(token, spanishLocale), picked = true, enabled, removeLabel) {
                    onPickedChange(picked.filterIndexed { other, _ -> other != index })
                }
            }
        }
    }
    WordTiles {
        left.forEach { token ->
            WordTile(spanish(token, spanishLocale), picked = false, enabled, addLabel) { onPickedChange(picked + token) }
        }
    }
}

@Composable
private fun WordTiles(modifier: Modifier = Modifier, tiles: @Composable () -> Unit) = FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
) { tiles() }

@Composable
private fun WordTile(
    text: AnnotatedString,
    picked: Boolean,
    enabled: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
) = Tile(
    selected = picked,
    modifier = Modifier
        .clip(MaterialTheme.shapes.medium)
        .clickable(enabled = enabled, onClickLabel = actionLabel, role = Role.Button, onClick = onClick),
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
    )
}
