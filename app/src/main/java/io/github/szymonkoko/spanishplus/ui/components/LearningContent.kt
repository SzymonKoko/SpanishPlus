package io.github.szymonkoko.spanishplus.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.szymonkoko.spanishplus.domain.content.ChoicePayload
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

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
                .padding(horizontal = Spacing.screen, vertical = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            content = content,
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screen, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            content = actions,
        )
    }
}

/** Translations are shown only when they cannot give an answer away. */
@Composable
fun DialogueCard(
    dialogue: Dialogue,
    spanishLocale: String,
    showTranslation: Boolean = false,
    showSituation: Boolean = true,
) = AppCard {
    if (showSituation) Note(dialogue.situationPl)
    dialogue.lines.forEach { line ->
        Column {
            Text(
                text = labelled("${line.speaker}:", spanish(line.es, spanishLocale)),
                style = MaterialTheme.typography.bodyLarge,
            )
            if (showTranslation) Note(line.pl)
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
    AppText(
        text = question.promptPl,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
    )
    question.promptEs?.let {
        Text(spanish(it, spanishLocale), style = MaterialTheme.typography.headlineSmall)
    }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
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
