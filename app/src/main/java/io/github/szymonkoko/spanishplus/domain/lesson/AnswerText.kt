package io.github.szymonkoko.spanishplus.domain.lesson

import java.text.Normalizer
import java.util.Locale

/*
 * Comparison of typed answers. The rules and their reasons are in docs/LESSONS.md.
 */

/** Ignores case, punctuation, and spacing, but keeps accents and "ñ". Empty when there is nothing to compare. */
fun comparable(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT)
        .split(NOT_WORD)
        .filter { it.isNotEmpty() }
        .joinToString(" ")

/** From the best match to the worst. */
internal enum class TextMatch {
    SAME,

    /** An accent is missing, but the word is still recognizable as the expected one. */
    MISSING_ACCENT,

    /** Only accents or "ñ" differ, and that makes a different or a misspelled word. */
    DIFFERENT_MARKS,
    DIFFERENT,
}

internal fun matchSpanish(given: String, expected: String): TextMatch {
    val givenText = comparable(given)
    val expectedText = comparable(expected)
    if (givenText == expectedText) return TextMatch.SAME
    if (withoutMarks(givenText) != withoutMarks(expectedText)) return TextMatch.DIFFERENT
    val onlySlips = givenText.split(" ").zip(expectedText.split(" ")).all { (word, expectedWord) ->
        word == expectedWord ||
            (lacksOnlyMarks(word, expectedWord, SPANISH_OPTIONAL_MARKS) && word !in OTHER_WORDS_WITHOUT_ACCENT)
    }
    return if (onlySlips) TextMatch.MISSING_ACCENT else TextMatch.DIFFERENT_MARKS
}

/** Missing Polish letters say nothing about the learner's Spanish, so they are not reported. */
internal fun matchesPolish(given: String, expected: String): Boolean =
    lacksOnlyMarks(comparable(given), comparable(expected), POLISH_OPTIONAL_MARKS)

/** Whether [given] equals [expected], except for letters written without the mark listed in [optional]. */
private fun lacksOnlyMarks(given: String, expected: String, optional: Map<Char, Char>): Boolean =
    given.length == expected.length &&
        given.indices.all { given[it] == expected[it] || given[it] == optional[expected[it]] }

private fun withoutMarks(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(MARK, "")

private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")
private val MARK = Regex("\\p{Mn}+")

/** "ñ" is missing on purpose: it is a separate letter, and "ano" is not "año". */
private val SPANISH_OPTIONAL_MARKS =
    mapOf('á' to 'a', 'é' to 'e', 'í' to 'i', 'ó' to 'o', 'ú' to 'u', 'ü' to 'u')

private val POLISH_OPTIONAL_MARKS = mapOf(
    'ą' to 'a', 'ć' to 'c', 'ę' to 'e', 'ł' to 'l', 'ń' to 'n', 'ó' to 'o', 'ś' to 's', 'ź' to 'z', 'ż' to 'z',
)

/**
 * Words that mean something else than their accented twin, such as "esta" (this) and "está" (is).
 * Question words are not here: inside a question, "donde" cannot be taken for anything but "dónde".
 */
private val OTHER_WORDS_WITHOUT_ACCENT =
    setOf("bebe", "de", "el", "esta", "estas", "mas", "mi", "se", "si", "te", "tu")
