package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.AppText
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.DialogueCard
import io.github.szymonkoko.spanishplus.ui.components.Heading
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.components.isLargeFont
import io.github.szymonkoko.spanishplus.ui.components.labelled
import io.github.szymonkoko.spanishplus.ui.components.spanish
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

/** Shows a word, phrase, grammar note, or dialogue for the first time. */
@Composable
fun NewItemContent(content: StepContent.NewItem, spanishLocale: String) {
    when (val item = content.item) {
        is VocabularyItem -> AppCard {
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
        is Phrase -> AppCard {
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
            Heading(item.titlePl)
            Body(item.bodyPl)
            if (item.table.isNotEmpty()) GrammarTable(item, spanishLocale)
        }
        is Dialogue -> {
            Heading(item.titlePl)
            DialogueCard(item, spanishLocale, showTranslation = true)
            PlayButtons(item.utterances, spokenLabel = item.titlePl)
        }
        // Lessons, exercises, and example sentences are never introduced on their own.
        else -> Unit
    }
    if (content.examples.isNotEmpty()) {
        SectionTitle(R.string.material_examples)
        content.examples.forEach { example ->
            AppCard {
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    Text(spanish(example.es, spanishLocale), style = MaterialTheme.typography.bodyLarge)
                    Note(example.pl)
                }
                PlayButtons(listOf(example.utterance), spokenLabel = example.es)
            }
        }
    }
}

@Composable
private fun SpanishTitle(item: TextItem, spanishLocale: String) {
    Text(
        text = spanish(item.esWithArticle, spanishLocale),
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.semantics { heading() },
    )
    AppText(item.pl, style = MaterialTheme.typography.titleLarge)
    PlayButtons(listOf(item.utterance), spokenLabel = item.es)
}

@Composable
private fun Detail(@StringRes textRes: Int) =
    AppText(stringResource(textRes), style = MaterialTheme.typography.titleSmall)

@Composable
private fun LabelledSpanish(@StringRes labelRes: Int, text: String, spanishLocale: String) {
    Text(
        text = labelled(stringResource(labelRes), spanish(text, spanishLocale)),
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
        variant.notePl?.let { Note(it) }
    }
}

@Composable
private fun GrammarTable(note: GrammarNote, spanishLocale: String) = AppCard {
    note.table.forEachIndexed { index, row ->
        if (index > 0) HorizontalDivider()
        val merged = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
        val spanish = @Composable { modifier: Modifier ->
            Text(
                text = spanish(row.es, spanishLocale),
                modifier = modifier,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            )
        }
        // Three columns would break words of a large font in the middle.
        if (isLargeFont()) {
            Column(merged) {
                Note(row.label)
                spanish(Modifier)
                Note(row.pl)
            }
        } else {
            Row(merged, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Note(row.label, Modifier.weight(1f))
                spanish(Modifier.weight(1f))
                Note(row.pl, Modifier.weight(1f))
            }
        }
    }
}
