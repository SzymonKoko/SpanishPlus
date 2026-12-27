package io.github.szymonkoko.spanishplus.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.szymonkoko.spanishplus.domain.content.ChoicePayload
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.Language

/** Marks the language, so a screen reader can use a Spanish voice inside the Polish UI. */
fun spanish(text: String, locale: String): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(localeList = LocaleList(locale))) { append(text) }
}

fun inLanguage(text: String, language: Language, spanishLocale: String): AnnotatedString = when (language) {
    Language.SPANISH -> spanish(text, spanishLocale)
    Language.POLISH -> AnnotatedString(text)
}

/** Scrollable content above actions that stay visible, also above the keyboard. */
@Composable
fun ScreenWithActions(
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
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
fun RadioRow(
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    label: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, enabled = enabled, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        label()
    }
}

@Composable
fun Heading(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.headlineMedium,
    modifier = Modifier.semantics { heading() },
)

@Composable
fun SectionTitle(@StringRes textRes: Int) = Text(
    text = stringResource(textRes),
    style = MaterialTheme.typography.titleMedium,
    modifier = Modifier.semantics { heading() },
)

@Composable
fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)

/** Translations are shown only when they cannot give an answer away. */
@Composable
fun DialogueCard(
    dialogue: Dialogue,
    spanishLocale: String,
    showTranslation: Boolean = false,
    showSituation: Boolean = true,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showSituation) Text(dialogue.situationPl, style = MaterialTheme.typography.labelLarge)
            dialogue.lines.forEach { line ->
                Column {
                    Text(
                        text = buildAnnotatedString {
                            append("${line.speaker}: ")
                            append(spanish(line.es, spanishLocale))
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (showTranslation) Text(line.pl, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** The question with its choices. [moreChoices] can add rows that are not stored in the content. */
@Composable
fun ColumnScope.ChoiceQuestion(
    question: ChoicePayload,
    /** Indexes into the choices, in display order. */
    choiceOrder: List<Int>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    spanishLocale: String,
    enabled: Boolean = true,
    moreChoices: @Composable () -> Unit = {},
) {
    Text(
        text = question.promptPl,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
    )
    question.promptEs?.let {
        Text(spanish(it, spanishLocale), style = MaterialTheme.typography.headlineSmall)
    }
    Column(Modifier.selectableGroup()) {
        choiceOrder.forEach { index ->
            RadioRow(selected = selected == index, onClick = { onSelect(index) }, enabled = enabled) {
                Text(
                    text = inLanguage(question.choices[index], question.choicesLanguage, spanishLocale),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        moreChoices()
    }
}
