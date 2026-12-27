package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.audio.utterance
import io.github.szymonkoko.spanishplus.domain.audio.utterances
import io.github.szymonkoko.spanishplus.domain.content.Language
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.esWithArticle
import io.github.szymonkoko.spanishplus.ui.audio.PlayButtons
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.ChoiceQuestion
import io.github.szymonkoko.spanishplus.ui.components.DialogueCard
import io.github.szymonkoko.spanishplus.ui.components.inLanguage
import io.github.szymonkoko.spanishplus.ui.components.spanish

/**
 * Draws one exercise by its type. [answer] is what the learner has entered so far, possibly incomplete,
 * and every change goes to [onAnswerChange]. With [checked] the exercise is read-only.
 */
@Composable
fun ColumnScope.ExerciseContent(
    content: StepContent,
    answer: Answer?,
    onAnswerChange: (Answer) -> Unit,
    onSubmit: () -> Unit,
    checked: Boolean,
    spanishLocale: String,
) {
    when (content) {
        is StepContent.Translation -> {
            val toSpanish = content.payload.direction == TranslationDirection.POLISH_TO_SPANISH
            Instruction(if (toSpanish) R.string.exercise_translate_to_es else R.string.exercise_translate_to_pl)
            Prompt(
                inLanguage(
                    content.payload.prompt,
                    if (toSpanish) Language.POLISH else Language.SPANISH,
                    spanishLocale,
                ),
            )
            TypedAnswer(answer, onAnswerChange, onSubmit, checked, spanishLetters = toSpanish)
        }
        is StepContent.Cloze -> {
            Instruction(R.string.exercise_cloze)
            Prompt(spanish(content.payload.textEs, spanishLocale))
            Body(content.payload.pl)
            content.payload.baseFormEs?.let { baseForm ->
                val label = stringResource(R.string.exercise_cloze_base_form)
                Text(
                    text = buildAnnotatedString {
                        append("$label ")
                        append(spanish(baseForm, spanishLocale))
                    },
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            TypedAnswer(answer, onAnswerChange, onSubmit, checked, spanishLetters = true)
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
    val pl = AnnotatedString(content.item.pl)
    Instruction(if (toSpanish) R.string.exercise_recall_es else R.string.exercise_recall_pl)
    Prompt(if (toSpanish) pl else es)
    if (!toSpanish) PlayButtons(listOf(content.item.utterance), spokenLabel = content.item.es)
    if (revealed) {
        HorizontalDivider()
        Prompt(if (toSpanish) es else pl)
        if (toSpanish) PlayButtons(listOf(content.item.utterance), spokenLabel = content.item.es)
        explanationPl?.let { Body(it) }
    }
}

@Composable
internal fun Instruction(@StringRes textRes: Int) = Text(
    text = stringResource(textRes),
    style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Prompt(text: AnnotatedString) = Text(text, style = MaterialTheme.typography.headlineSmall)

@Composable
private fun TypedAnswer(
    answer: Answer?,
    onAnswerChange: (Answer) -> Unit,
    onSubmit: () -> Unit,
    checked: Boolean,
    spanishLetters: Boolean,
) {
    // Keeps the cursor, which the answer itself does not need.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        val text = (answer as? Answer.Typed)?.text.orEmpty()
        mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }
    fun change(value: TextFieldValue) {
        field = value
        onAnswerChange(Answer.Typed(value.text))
    }
    OutlinedTextField(
        value = field,
        onValueChange = ::change,
        label = { Text(stringResource(R.string.exercise_answer_label)) },
        // Not disabled, because the learner compares it with the solution and gray text is hard to read.
        readOnly = checked,
        singleLine = true,
        // Corrections would change the answer. Some keyboards still show suggestions.
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        modifier = Modifier.fillMaxWidth(),
    )
    if (spanishLetters && !checked) {
        Row {
            SPANISH_LETTERS.forEach { letter ->
                val description = stringResource(R.string.exercise_insert_letter, letter)
                TextButton(
                    onClick = {
                        val start = field.selection.min
                        change(
                            TextFieldValue(
                                text = field.text.replaceRange(start, field.selection.max, letter),
                                selection = TextRange(start + letter.length),
                            ),
                        )
                    },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.weight(1f).semantics { contentDescription = description },
                ) { Text(letter, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

/**
 * The letters that accepted answers need and a Polish keyboard hides. They fit in one row, above the
 * keyboard. "¿" and "¡" are not required in an answer.
 */
internal val SPANISH_LETTERS = listOf("á", "é", "í", "ó", "ú", "ñ")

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

    Instruction(R.string.exercise_matching)
    if (enabled) Text(stringResource(R.string.exercise_matching_hint), style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content.spanish.forEach { item ->
                MatchTile(
                    text = spanish(item.esWithArticle, spanishLocale),
                    selected = selectedEs == item.id,
                    pairNumber = pairs.keys.indexOf(item.id) + 1,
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
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content.polish.forEach { item ->
                MatchTile(
                    text = AnnotatedString(item.pl),
                    selected = selectedPl == item.id,
                    pairNumber = pairs.values.indexOf(item.id) + 1,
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

/** The state is written out, so it does not depend on color. [pairNumber] is 0 for an unpaired tile. */
@Composable
private fun MatchTile(
    text: AnnotatedString,
    selected: Boolean,
    pairNumber: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val state = when {
        pairNumber > 0 -> stringResource(R.string.exercise_matching_pair, pairNumber)
        selected -> stringResource(R.string.exercise_matching_selected)
        else -> null
    }
    val colors = MaterialTheme.colorScheme
    OutlinedCard(
        onClick = onClick,
        enabled = enabled,
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (state == null) colors.surface else colors.secondaryContainer,
            disabledContainerColor = if (state == null) colors.surface else colors.secondaryContainer,
            disabledContentColor = if (state == null) colors.onSurface else colors.onSecondaryContainer,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { state?.let { stateDescription = it } },
    ) {
        Column(Modifier.heightIn(min = 48.dp).padding(12.dp)) {
            Text(text, style = MaterialTheme.typography.bodyLarge)
            // The line is always there, so the tiles do not move under the learner's finger.
            Text(state.orEmpty(), style = MaterialTheme.typography.labelMedium)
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

    Instruction(R.string.exercise_ordering)
    Prompt(AnnotatedString(content.sentence.pl))
    if (enabled) Text(stringResource(R.string.exercise_ordering_hint), style = MaterialTheme.typography.bodyMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        picked.forEachIndexed { index, token ->
            FilledTonalButton(
                onClick = { onPickedChange(picked.filterIndexed { other, _ -> other != index }) },
                enabled = enabled,
                modifier = Modifier.semantics { onClick(label = removeLabel, action = null) },
            ) { Text(spanish(token, spanishLocale), style = MaterialTheme.typography.bodyLarge) }
        }
    }
    HorizontalDivider()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        left.forEach { token ->
            OutlinedButton(
                onClick = { onPickedChange(picked + token) },
                enabled = enabled,
                modifier = Modifier.semantics { onClick(label = addLabel, action = null) },
            ) { Text(spanish(token, spanishLocale), style = MaterialTheme.typography.bodyLarge) }
        }
    }
}
