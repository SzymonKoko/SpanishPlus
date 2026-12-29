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
    matchSpanish(withNumbersAsWords(heard, expected), expected) != TextMatch.DIFFERENT
}

/**
 * Services often write "16 años" for "dieciséis años" and "7:30" for "siete y media". The course teaches
 * numbers up to 1,000, which can also be written as "1.000", and prices such as "200 €".
 *
 * "21" stands for "veintiuno", "veintiún", and "veintiuna", and "200" for "doscientos" and "doscientas". Only
 * the words at the same place in [expected] tell which, and each number in a sentence can need another form.
 */
private fun withNumbersAsWords(text: String, expected: String): String {
    val withoutSigns = text.replace(THOUSANDS_POINT, "").replace("€", " euros")
    val withoutTimes = CLOCK_TIME.replace(withoutSigns) {
        timeInWords(it.groupValues[1].toInt(), it.groupValues[2].toInt())
    }
    val expectedWords = comparable(expected).split(" ")
    val words = mutableListOf<String>()
    for (word in comparable(withoutTimes).split(" ")) {
        val forms = word.toIntOrNull()?.let { number -> NUMBER_FORMS.mapNotNull { numberInWords(number, it)?.split(" ") } }
            .orEmpty()
        val fitting = forms.find { form ->
            val sameRange = expectedWords.drop(words.size).take(form.size)
            matchSpanish(form.joinToString(" "), sameRange.joinToString(" ")) != TextMatch.DIFFERENT
        }
        words += fitting ?: forms.firstOrNull() ?: listOf(word)
    }
    return words.joinToString(" ")
}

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
private fun numberInWords(number: Int, form: NumberForm): String? = when (number) {
    1 -> form.one
    in SMALL_NUMBERS.indices -> SMALL_NUMBERS[number]
    in 21..29 -> "veinti" + numberInWords(number - 20, form)
    in 30..99 -> TENS[number / 10 - 3] + if (number % 10 == 0) "" else " y " + numberInWords(number % 10, form)
    100 -> "cien"
    in 101..999 -> {
        val hundreds = if (number < 200) "ciento" else HUNDREDS[number / 100 - 2] + form.hundredsEnding
        hundreds + if (number % 100 == 0) "" else " " + numberInWords(number % 100, form)
    }
    1000 -> "mil"
    else -> null
}

/** How a number that ends in 1 is said, and how the hundreds from 200 to 900 end. Both depend on the noun. */
private class NumberForm(val one: String, val hundredsEnding: String)

private val NUMBER_FORMS =
    listOf("uno", "un", "una").flatMap { one -> listOf("os", "as").map { NumberForm(one, it) } }

/** The point in "1.000". */
private val THOUSANDS_POINT = Regex("(?<=\\b\\d{1,3})\\.(?=\\d{3}\\b)")

private val CLOCK_TIME = Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b")

private val SMALL_NUMBERS = listOf(
    "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once", "doce",
    "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve", "veinte",
)

private val TENS = listOf("treinta", "cuarenta", "cincuenta", "sesenta", "setenta", "ochenta", "noventa")

private val HUNDREDS = listOf(
    "doscient", "trescient", "cuatrocient", "quinient", "seiscient", "setecient", "ochocient", "novecient",
)
