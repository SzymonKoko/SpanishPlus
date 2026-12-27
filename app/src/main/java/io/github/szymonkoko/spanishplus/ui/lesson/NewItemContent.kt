package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.audio.utterance
import io.github.szymonkoko.spanishplus.domain.audio.utterances
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.GrammarNote
import io.github.szymonkoko.spanishplus.domain.content.GrammaticalGender
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.domain.content.Region
import io.github.szymonkoko.spanishplus.domain.content.RegionalVariant
import io.github.szymonkoko.spanishplus.domain.content.Register
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.lesson.esWithArticle
import io.github.szymonkoko.spanishplus.ui.audio.PlayButtons
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.DialogueCard
import io.github.szymonkoko.spanishplus.ui.components.spanish

/** Shows a word, phrase, grammar note, or dialogue for the first time. */
@Composable
fun NewItemContent(content: StepContent.NewItem, spanishLocale: String) {
    when (val item = content.item) {
        is VocabularyItem -> {
            SpanishTitle(item, spanishLocale)
            item.gender?.let {
                Detail(
                    when (it) {
                        GrammaticalGender.MASCULINE -> R.string.material_gender_masculine
                        GrammaticalGender.FEMININE -> R.string.material_gender_feminine
                    },
                )
            }
            item.feminineEs?.let { LabelledSpanish(R.string.material_feminine_form, it, spanishLocale) }
            Variants(item.regionalVariants, spanishLocale)
            item.notePl?.let { Body(it) }
        }
        is Phrase -> {
            SpanishTitle(item, spanishLocale)
            when (item.register) {
                Register.NEUTRAL -> Unit
                Register.INFORMAL -> Detail(R.string.material_register_informal)
                Register.FORMAL -> Detail(R.string.material_register_formal)
            }
            Variants(item.regionalVariants, spanishLocale)
            item.notePl?.let { Body(it) }
        }
        is GrammarNote -> {
            Title(item.titlePl)
            Body(item.bodyPl)
            if (item.table.isNotEmpty()) GrammarTable(item, spanishLocale)
        }
        is Dialogue -> {
            Title(item.titlePl)
            DialogueCard(item, spanishLocale, showTranslation = true)
            PlayButtons(item.utterances, spokenLabel = item.titlePl)
        }
        // Lessons, exercises, and example sentences are never introduced on their own.
        else -> Unit
    }
    if (content.examples.isNotEmpty()) {
        Text(
            text = stringResource(R.string.material_examples),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        content.examples.forEach { example ->
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(spanish(example.es, spanishLocale), style = MaterialTheme.typography.bodyLarge)
                Text(example.pl, style = MaterialTheme.typography.bodyMedium)
            }
            PlayButtons(listOf(example.utterance), spokenLabel = example.es)
        }
    }
}

@Composable
private fun Title(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.headlineSmall,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun SpanishTitle(item: TextItem, spanishLocale: String) {
    Text(
        text = spanish(item.esWithArticle, spanishLocale),
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.semantics { heading() },
    )
    Text(item.pl, style = MaterialTheme.typography.titleLarge)
    PlayButtons(listOf(item.utterance), spokenLabel = item.es)
}

@Composable
private fun Detail(@StringRes textRes: Int) =
    Text(stringResource(textRes), style = MaterialTheme.typography.labelLarge)

@Composable
private fun LabelledSpanish(@StringRes labelRes: Int, text: String, spanishLocale: String) {
    val label = stringResource(labelRes)
    Text(
        text = buildAnnotatedString {
            append("$label ")
            append(spanish(text, spanishLocale))
        },
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun Variants(variants: List<RegionalVariant>, spanishLocale: String) = variants.forEach { variant ->
    Column {
        LabelledSpanish(
            when (variant.region) {
                Region.SPAIN -> R.string.material_region_spain
                Region.LATIN_AMERICA -> R.string.material_region_latin_america
            },
            variant.es,
            spanishLocale,
        )
        variant.notePl?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun GrammarTable(note: GrammarNote, spanishLocale: String) = Column {
    note.table.forEachIndexed { index, row ->
        if (index > 0) HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(row.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                text = spanish(row.es, spanishLocale),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(row.pl, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
