package io.github.szymonkoko.spanishplus.ui.components

import androidx.annotation.StringRes
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import io.github.szymonkoko.spanishplus.domain.content.Language

private const val UI_LANGUAGE = "pl"

/** Marks the language, so a screen reader can use a Spanish voice inside the Polish UI. */
fun spanish(text: String, locale: String): AnnotatedString = marked(text, locale)

/** Marks the language of the UI, so a screen reader reads it in Polish also on a phone in another language. */
fun polish(text: String): AnnotatedString = marked(text, UI_LANGUAGE)

fun inLanguage(text: String, language: Language, spanishLocale: String): AnnotatedString = when (language) {
    Language.SPANISH -> spanish(text, spanishLocale)
    Language.POLISH -> polish(text)
}

/** A Polish label in front of a Spanish text. Marks do not overlap, so each part has one language. */
fun labelled(label: String, text: AnnotatedString): AnnotatedString = buildAnnotatedString {
    append(polish("$label "))
    append(text)
}

private fun marked(text: String, locale: String) = buildAnnotatedString {
    withStyle(SpanStyle(localeList = LocaleList(locale))) { append(text) }
}

/** Polish text. Use this and not [Text], which would leave the language to the screen reader. */
@Composable
fun AppText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
) = Text(polish(text), modifier, color = color, textAlign = textAlign, style = style)

/** The title of a screen. */
@Composable
fun Heading(text: String) = AppText(
    text = text,
    style = MaterialTheme.typography.headlineMedium,
    modifier = Modifier.semantics { heading() },
)

@Composable
fun SectionTitle(@StringRes textRes: Int, modifier: Modifier = Modifier) = AppText(
    text = stringResource(textRes),
    style = MaterialTheme.typography.titleMedium,
    modifier = modifier.semantics { heading() },
)

@Composable
fun Body(text: String, modifier: Modifier = Modifier) =
    AppText(text, modifier, style = MaterialTheme.typography.bodyLarge)

/** An explanation or a detail next to the main text. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) = AppText(
    text = text,
    modifier = modifier,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
