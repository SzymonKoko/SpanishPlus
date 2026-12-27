package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.audio.utterance
import io.github.szymonkoko.spanishplus.domain.audio.utterances
import io.github.szymonkoko.spanishplus.domain.content.ContentItem
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.ui.audio.PlayButtons
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.ChoiceQuestion
import io.github.szymonkoko.spanishplus.ui.components.DialogueCard
import io.github.szymonkoko.spanishplus.ui.components.spanish

/** The sound without its text, for a question that must not show the answer. */
@Composable
fun ListeningControls(item: ContentItem) {
    if (item is Dialogue) Body(item.situationPl)
    PlayButtons(
        when (item) {
            is Dialogue -> item.utterances
            is TextItem -> listOf(item.utterance)
            else -> emptyList()
        },
    )
}

/**
 * The text appears after the attempt, or earlier for a learner who cannot listen. The answer remembers
 * that, because reading says nothing about listening.
 */
@Composable
internal fun ColumnScope.ListeningContent(
    content: StepContent.Listening,
    answer: Answer.Chosen?,
    onAnswerChange: (Answer) -> Unit,
    checked: Boolean,
    spanishLocale: String,
) {
    var transcriptShown by rememberSaveable { mutableStateOf(false) }

    Instruction(R.string.exercise_listening)
    ListeningControls(content.item)
    when {
        checked || transcriptShown -> {
            Transcript(content.item, spanishLocale, showTranslation = checked)
            if (!checked) Text(
                stringResource(R.string.exercise_listening_transcript_note),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        else -> TextButton({
            transcriptShown = true
            answer?.let { onAnswerChange(it.copy(withTranscript = true)) }
        }) { Text(stringResource(R.string.exercise_listening_show_transcript)) }
    }
    ChoiceQuestion(
        question = content.payload,
        choiceOrder = content.order,
        selected = answer?.index,
        onSelect = { onAnswerChange(Answer.Chosen(it, withTranscript = transcriptShown)) },
        spanishLocale = spanishLocale,
        enabled = !checked,
    )
}

@Composable
private fun Transcript(item: ContentItem, spanishLocale: String, showTranslation: Boolean) {
    if (item is Dialogue) {
        // The situation is already above the controls.
        DialogueCard(item, spanishLocale, showTranslation, showSituation = false)
    } else if (item is TextItem) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(spanish(item.es, spanishLocale), style = MaterialTheme.typography.titleMedium)
                if (showTranslation) Text(item.pl, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
