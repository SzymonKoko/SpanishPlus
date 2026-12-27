package io.github.szymonkoko.spanishplus.domain.audio

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.lesson.TextMatch
import io.github.szymonkoko.spanishplus.domain.lesson.comparable
import io.github.szymonkoko.spanishplus.domain.lesson.matchSpanish

/** Enough for a few minutes of speaking. */
private const val MAX_SPEAKING_ITEMS = 8

/**
 * Complete phrases and example sentences from what the learner was already shown in [lesson]. A phrase with
 * a slot ("…") cannot be said as it is, so it is left out.
 */
fun speakingItems(catalog: ContentCatalog, lesson: Lesson, introduced: Set<String>): List<TextItem> {
    val shown = lesson.newItems.filter { it in introduced }.mapNotNull(catalog::item)
    val phrases = shown.filterIsInstance<Phrase>()
    val examples = shown.filterIsInstance<VocabularyItem>()
        .mapNotNull { word -> word.examples.firstNotNullOfOrNull { catalog.item(it) as? TextItem } }
    return (phrases + examples).filterNot { "…" in it.es }.distinctBy { it.id }.take(MAX_SPEAKING_ITEMS)
}

/**
 * Whether the service understood what was meant. It says nothing about the accent or the quality of the
 * pronunciation. Accents in the spelling are the service's choice, so they do not matter.
 */
fun wasUnderstood(expected: String, alternatives: List<String>): Boolean = alternatives.any {
    matchSpanish(withNumbersAsWords(it), expected) != TextMatch.DIFFERENT
}

/** Services often write "16 años" for "dieciséis años". The course teaches numbers up to 20. */
private fun withNumbersAsWords(text: String): String =
    comparable(text).split(" ").joinToString(" ") { word -> word.toIntOrNull()?.let(NUMBERS::getOrNull) ?: word }

private val NUMBERS = listOf(
    "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce",
    "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve", "veinte",
)
