package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.audio.utterance
import io.github.szymonkoko.spanishplus.domain.audio.utterances
import io.github.szymonkoko.spanishplus.domain.content.ContentItem
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.ui.audio.PlayButtons
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.ChoiceQuestion
import io.github.szymonkoko.spanishplus.ui.components.DialogueCard
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.QuietButton
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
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

    SectionTitle(R.string.exercise_listening)
    ListeningControls(content.item)
    when {
        checked || transcriptShown -> {
            Transcript(content.item, spanishLocale, showTranslation = checked)
            if (!checked) Note(stringResource(R.string.exercise_listening_transcript_note))
        }
        else -> QuietButton(stringResource(R.string.exercise_listening_show_transcript), {
            transcriptShown = true
            answer?.let { onAnswerChange(it.copy(withTranscript = true)) }
        })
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
        AppCard {
            Text(spanish(item.es, spanishLocale), style = MaterialTheme.typography.titleMedium)
            if (showTranslation) Note(item.pl)
        }
    }
}
