package io.github.szymonkoko.spanishplus.domain.lesson

import io.github.szymonkoko.spanishplus.domain.content.ChoicePayload
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload.Cloze
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload.Listening
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload.Matching
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload.MultipleChoice
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload.RecallCard
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload.SentenceOrdering
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload.Translation
import io.github.szymonkoko.spanishplus.domain.content.Language
import io.github.szymonkoko.spanishplus.domain.content.Sentence
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What the learner did. It may still be incomplete while they are working on it; see [isComplete]. */
@Serializable
sealed interface Answer {
    /** For translation and cloze. */
    @Serializable
    @SerialName("typed")
    data class Typed(val text: String) : Answer

    /** For multiple choice and listening: an index into the choices as they are stored. */
    @Serializable
    @SerialName("chosen")
    data class Chosen(
        val index: Int,
        /** The learner read the text of a listening exercise before answering. */
        val withTranscript: Boolean = false,
    ) : Answer

    /** For sentence ordering. */
    @Serializable
    @SerialName("ordered")
    data class Ordered(val tokens: List<String>) : Answer

    /** For matching: the ID of the Spanish side to the ID of the Polish side picked for it. */
    @Serializable
    @SerialName("matched")
    data class Matched(val pairs: Map<String, String>) : Answer

    /** For recall cards. Only the learner knows what they recalled. */
    @Serializable
    @SerialName("self-assessed")
    data class SelfAssessed(val rating: RecallRating) : Answer

    /** Shows the solution without guessing. Works for every exercise type. */
    @Serializable
    @SerialName("dont-know")
    data object DontKnow : Answer
}

/** Stored with the learner's progress, so the serial names must not change. */
@Serializable
enum class Outcome {
    @SerialName("correct") CORRECT,

    /** Accepted, but the learner was shown that an accent is missing. */
    @SerialName("accent-slip") ACCENT_SLIP,

    /** Right, but the text of a listening exercise was read first, so it says nothing about listening. */
    @SerialName("with-transcript") WITH_TRANSCRIPT,
    @SerialName("wrong") WRONG,
}

data class Evaluation(val outcome: Outcome, val solution: Solution, val note: AnswerNote? = null)

enum class AnswerNote {
    MISSING_ACCENT,

    /** The answer is wrong only because of an accent or "ñ". */
    MARKS_CHANGE_THE_WORD,
}

/** What to show as correct after an attempt. */
sealed interface Solution {
    data class Text(val text: String, val language: Language, val translationPl: String? = null) : Solution

    data class Pairs(val items: List<TextItem>, val wrongIds: Set<String>) : Solution
}

/**
 * Whether there is enough to check. An empty or half-finished answer is not evaluated as a mistake, and
 * neither is one that does not belong to the exercise type.
 */
fun isComplete(payload: ExercisePayload, answer: Answer): Boolean = when (answer) {
    is Answer.Typed -> (payload is Translation || payload is Cloze) && comparable(answer.text).isNotEmpty()
    is Answer.Ordered -> payload is SentenceOrdering && answer.tokens.size == payload.tokens.size
    is Answer.Matched -> payload is Matching && answer.pairs.size == payload.itemIds.size
    is Answer.Chosen -> payload is ChoicePayload && answer.index in payload.choices.indices
    is Answer.SelfAssessed -> payload is RecallCard
    Answer.DontKnow -> true
}

/**
 * Compares [answer] with a validated [payload].
 *
 * @throws IllegalArgumentException if the kind of answer does not belong to the exercise type.
 */
fun evaluate(catalog: ContentCatalog, payload: ExercisePayload, answer: Answer): Evaluation = when (payload) {
    is Translation -> when (payload.direction) {
        TranslationDirection.POLISH_TO_SPANISH ->
            evaluateSpanish(answer, payload.acceptedAnswers) { Solution.Text(it, Language.SPANISH) }
        TranslationDirection.SPANISH_TO_POLISH -> {
            val matched = answer.typed()?.let { given -> payload.acceptedAnswers.find { matchesPolish(given, it) } }
            Evaluation(
                outcome = outcome(matched != null),
                solution = Solution.Text(matched ?: payload.acceptedAnswers.first(), Language.POLISH),
            )
        }
    }
    is Cloze -> evaluateSpanish(answer, payload.acceptedAnswers) {
        Solution.Text(payload.textEs.replace(Cloze.BLANK, it), Language.SPANISH, payload.pl)
    }
    is SentenceOrdering -> {
        val sentence = catalog.item(payload.sentenceId) as Sentence
        val orders = payload.alternativeOrders + listOf(payload.tokens)
        Evaluation(
            outcome = outcome(answer.asKind<Answer.Ordered>()?.tokens in orders),
            solution = Solution.Text(sentence.es, Language.SPANISH, sentence.pl),
        )
    }
    is MultipleChoice -> evaluateChoice(payload, answer)
    is Listening -> {
        val evaluation = evaluateChoice(payload, answer)
        val read = answer.asKind<Answer.Chosen>()?.withTranscript == true
        if (read && evaluation.outcome == Outcome.CORRECT) {
            evaluation.copy(outcome = Outcome.WITH_TRANSCRIPT)
        } else {
            evaluation
        }
    }
    is Matching -> {
        val pairs = answer.asKind<Answer.Matched>()?.pairs.orEmpty()
        val wrong = payload.itemIds.filter { pairs[it] != it }.toSet()
        Evaluation(
            outcome = outcome(wrong.isEmpty()),
            solution = Solution.Pairs(payload.itemIds.map { catalog.item(it) as TextItem }, wrong),
        )
    }
    is RecallCard -> {
        val item = catalog.item(payload.itemId) as TextItem
        val rating = answer.asKind<Answer.SelfAssessed>()?.rating ?: RecallRating.AGAIN
        Evaluation(
            outcome = outcome(rating != RecallRating.AGAIN),
            solution = when (payload.direction) {
                TranslationDirection.POLISH_TO_SPANISH -> Solution.Text(item.esWithArticle, Language.SPANISH)
                TranslationDirection.SPANISH_TO_POLISH -> Solution.Text(item.pl, Language.POLISH)
            },
        )
    }
}

/** Nouns are shown with their article, because the gender has to be learned with the word. */
val TextItem.esWithArticle: String
    get() = (this as? VocabularyItem)?.article?.let { "$it $es" } ?: es

private fun evaluateChoice(payload: ChoicePayload, answer: Answer) = Evaluation(
    outcome = outcome(answer.asKind<Answer.Chosen>()?.index == payload.correctIndex),
    solution = Solution.Text(payload.choices[payload.correctIndex], payload.choicesLanguage),
)

private fun evaluateSpanish(
    answer: Answer,
    accepted: List<String>,
    solution: (String) -> Solution,
): Evaluation {
    val given = answer.typed() ?: return Evaluation(Outcome.WRONG, solution(accepted.first()))
    // The first of the closest answers: the order of TextMatch goes from the best to the worst.
    val (closest, match) = accepted.map { it to matchSpanish(given, it) }.minBy { it.second }
    return when (match) {
        TextMatch.SAME -> Evaluation(Outcome.CORRECT, solution(closest))
        TextMatch.MISSING_ACCENT -> Evaluation(Outcome.ACCENT_SLIP, solution(closest), AnswerNote.MISSING_ACCENT)
        TextMatch.DIFFERENT_MARKS -> Evaluation(Outcome.WRONG, solution(closest), AnswerNote.MARKS_CHANGE_THE_WORD)
        TextMatch.DIFFERENT -> Evaluation(Outcome.WRONG, solution(closest))
    }
}

private fun outcome(correct: Boolean) = if (correct) Outcome.CORRECT else Outcome.WRONG

private fun Answer.typed(): String? = asKind<Answer.Typed>()?.text

/** Null for "I don't know". Any other kind of answer is a programming error, not a wrong answer. */
private inline fun <reified T : Answer> Answer.asKind(): T? {
    if (this == Answer.DontKnow) return null
    require(this is T) { "${this::class.simpleName} does not answer this exercise type" }
    return this
}
