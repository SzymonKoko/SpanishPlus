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
fun wasUnderstood(expected: String, alternatives: List<String>): Boolean = alternatives.any { heard ->
    // "21" stands for "veintiuno", "veintiún", and "veintiuna". Only the expected text tells which.
    listOf("uno", "un", "una").any { one ->
        matchSpanish(withNumbersAsWords(heard, one), expected) != TextMatch.DIFFERENT
    }
}

/**
 * Services often write "16 años" for "dieciséis años" and "7:30" for "siete y media". The course teaches
 * numbers up to 100. [one] is how a number that ends in 1 is said here.
 */
private fun withNumbersAsWords(text: String, one: String): String =
    comparable(CLOCK_TIME.replace(text) { timeInWords(it.groupValues[1].toInt(), it.groupValues[2].toInt()) })
        .split(" ")
        .joinToString(" ") { word -> word.toIntOrNull()?.let { numberInWords(it, one) } ?: word }

/** 7:45 is "ocho menos cuarto". The numbers left here become words later, together with all others. */
private fun timeInWords(hour: Int, minute: Int): String {
    fun part(minutes: Int) = when (minutes) {
        15 -> "cuarto"
        30 -> "media"
        else -> "$minutes"
    }

    fun onClock(hour: Int) = (hour + 11) % 12 + 1
    return when {
        minute == 0 -> "${onClock(hour)}"
        minute <= 30 -> "${onClock(hour)} y ${part(minute)}"
        else -> "${onClock(hour + 1)} menos ${part(60 - minute)}"
    }
}

/** Accents may be missing, because they do not matter here. Null for numbers that the course does not teach. */
private fun numberInWords(number: Int, one: String): String? = when (number) {
    1 -> one
    in SMALL_NUMBERS.indices -> SMALL_NUMBERS[number]
    in 21..29 -> "veinti" + numberInWords(number - 20, one)
    in 30..99 -> TENS[number / 10 - 3] + if (number % 10 == 0) "" else " y " + numberInWords(number % 10, one)
    100 -> "cien"
    else -> null
}

private val CLOCK_TIME = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b")

private val SMALL_NUMBERS = listOf(
    "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce",
    "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve", "veinte",
)

private val TENS = listOf("treinta", "cuarenta", "cincuenta", "sesenta", "setenta", "ochenta", "noventa")
