package io.github.szymonkoko.spanishplus.domain.lesson

import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Language
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome.ACCENT_SLIP
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome.CORRECT
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome.WRONG
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerEvaluationTest {
    private val catalog = bundledCatalog

    private fun payload(id: String) = (catalog.item("exercise.$id") as Exercise).payload

    private fun check(payload: ExercisePayload, answer: Answer) = evaluate(catalog, payload, answer)

    private fun check(id: String, answer: Answer) = check(payload(id), answer)

    private fun typed(id: String, text: String) = check(id, Answer.Typed(text))

    private fun assertOutcomes(id: String, vararg expected: Pair<String, Outcome>) = expected.forEach { (text, outcome) ->
        assertEquals("$id: \"$text\"", outcome, typed(id, text).outcome)
    }

    // Translation into Spanish

    @Test
    fun `case, punctuation, and spacing do not matter`() = assertOutcomes(
        "name-question-translate",
        "¿Cómo te llamas?" to CORRECT,
        "cómo te llamas" to CORRECT,
        "  CÓMO   te llamas ?!" to CORRECT,
        "Co\u0301mo te llamas" to CORRECT,
    )

    @Test
    fun `every listed variant is accepted and shown as the solution`() {
        val result = typed("phone-broken-translate", "mi celular no funciona")
        assertEquals(Evaluation(CORRECT, Solution.Text("Mi celular no funciona.", Language.SPANISH)), result)
    }

    @Test
    fun `a missing accent is accepted, but never silently`() {
        val result = typed("name-question-translate", "Como te llamas?")
        assertEquals(ACCENT_SLIP, result.outcome)
        assertEquals(AnswerNote.MISSING_ACCENT, result.note)
        assertEquals("¿Cómo te llamas?", (result.solution as Solution.Text).text)
    }

    @Test
    fun `a missing accent that makes another word is wrong and explained`() {
        val result = typed("ser-or-estar-place-cloze", "esta")
        assertEquals(WRONG, result.outcome)
        assertEquals(AnswerNote.MARKS_CHANGE_THE_WORD, result.note)
        assertOutcomes("book-on-table-translate", "El libro esta en la mesa" to WRONG)
        assertOutcomes("coffee-with-milk-translate", "Para mi, un café con leche" to WRONG)
        assertEquals(TextMatch.DIFFERENT_MARKS, matchSpanish("El bebe duerme mucho.", "El bebé duerme mucho."))
    }

    @Test
    fun `an added or moved accent is wrong`() {
        assertOutcomes("trabajar-cloze", "trabajo" to CORRECT, "trabajó" to WRONG)
        assertOutcomes("sixteen-translate", "dieciseis" to ACCENT_SLIP, "dieciseís" to WRONG)
    }

    @Test
    fun `n is never accepted for the letter enye`() {
        val result = typed("age-translate", "Tengo diecinueve anos")
        assertEquals(WRONG to AnswerNote.MARKS_CHANGE_THE_WORD, result.outcome to result.note)
        assertOutcomes("age-translate", "Tengo diecinueve ańos" to WRONG, "tengo diecinueve años" to CORRECT)
    }

    @Test
    fun `typos, other forms, and changed words are wrong without a note`() {
        listOf("Tengo dos hermano", "Tiene dos hermanos", "Tengo hermanos dos", "Tengo dos hermanos mayores", "").forEach {
            val result = typed("two-brothers-translate", it)
            assertEquals(it, WRONG to null, result.outcome to result.note)
            assertEquals("Tengo dos hermanos.", (result.solution as Solution.Text).text)
        }
    }

    @Test
    fun `joining two words changes the answer`() = assertOutcomes(
        "por-que-cloze",
        "Por qué" to CORRECT,
        "por que" to ACCENT_SLIP,
        "Porque" to WRONG,
        "porqué" to WRONG,
    )

    // Translation into Polish

    @Test
    fun `Polish answers may leave out Polish letters but not change words`() {
        assertOutcomes(
            "how-are-you-translate",
            "Jak się masz?" to CORRECT,
            "jak sie masz" to CORRECT,
            "co slychac" to CORRECT,
            "jak on się ma" to WRONG,
        )
        assertOutcomes("small-house-translate", "moj dom jest maly" to CORRECT, "Mój dom jest duży" to WRONG)
        assertEquals(
            Solution.Text("Co słychać?", Language.POLISH),
            typed("how-are-you-translate", "co slychac").solution,
        )
    }

    // The other types

    @Test
    fun `cloze shows the whole sentence with its translation`() {
        val result = typed("water-article-cloze", "la")
        assertEquals(WRONG, result.outcome)
        assertEquals(Solution.Text("El agua está fría.", Language.SPANISH, "Woda jest zimna."), result.solution)
    }

    @Test
    fun `multiple choice accepts only the stored index`() {
        val id = "greeting-morning-choice"
        assertEquals(CORRECT, check(id, Answer.Chosen(1)).outcome)
        val wrong = check(id, Answer.Chosen(0))
        assertEquals(Evaluation(WRONG, Solution.Text("Buenos días.", Language.SPANISH)), wrong)
    }

    @Test
    fun `ordering accepts the listed orders only`() {
        val ordering = payload("to-work-order") as ExercisePayload.SentenceOrdering
        (ordering.alternativeOrders + listOf(ordering.tokens)).forEach {
            assertEquals(CORRECT, check(ordering, Answer.Ordered(it)).outcome)
        }
        val wrong = check(ordering, Answer.Ordered(ordering.tokens.reversed()))
        assertEquals(WRONG, wrong.outcome)
        assertEquals("Voy al trabajo en metro.", (wrong.solution as Solution.Text).text)
    }

    @Test
    fun `matching names the wrong pairs`() {
        val matching = payload("greetings-match") as ExercisePayload.Matching
        val (first, second) = matching.itemIds
        val pairs = matching.itemIds.associateWith { it } + mapOf(first to second, second to first)
        val result = check(matching, Answer.Matched(pairs))
        assertEquals(WRONG, result.outcome)
        val solution = result.solution as Solution.Pairs
        assertEquals(setOf(first, second), solution.wrongIds)
        assertEquals(matching.itemIds, solution.items.map { it.id })
    }

    @Test
    fun `a recall card trusts the learner and shows nouns with their article`() {
        val card = payload("money-recall")
        assertEquals(CORRECT, check(card, Answer.SelfAssessed(RecallRating.GOOD)).outcome)
        val forgotten = check(card, Answer.SelfAssessed(RecallRating.AGAIN))
        assertEquals(Evaluation(WRONG, Solution.Text("el dinero", Language.SPANISH)), forgotten)
        assertEquals("być (gdzieś, w jakimś stanie)", (check("estar-recall", Answer.DontKnow).solution as Solution.Text).text)
    }

    @Test
    fun `an answer of another type is a bug, not a mistake of the learner`() {
        assertThrows(IllegalArgumentException::class.java) { check("money-recall", Answer.Typed("el dinero")) }
        assertThrows(IllegalArgumentException::class.java) { check("trabajar-cloze", Answer.Chosen(0)) }
    }

    @Test
    fun `unfinished answers cannot be checked`() {
        val matching = payload("greetings-match")
        val ordering = payload("to-work-order")
        assertFalse(isComplete(payload("trabajar-cloze"), Answer.Typed(" ¿? ")))
        assertTrue(isComplete(payload("trabajar-cloze"), Answer.Typed("x")))
        assertFalse(isComplete(matching, Answer.Matched(mapOf("phrase.hola" to "phrase.hola"))))
        assertTrue(isComplete(matching, correctAnswer(matching)))
        assertFalse(isComplete(ordering, Answer.Ordered(listOf("voy"))))
        assertTrue(isComplete(ordering, correctAnswer(ordering)))
    }

    @Test
    fun `only an answer that fits the exercise type can be checked`() = catalog.exercises.forEach { exercise ->
        val fitting = correctAnswer(exercise.payload)
        listOf(
            Answer.Typed("x"), Answer.Chosen(0), Answer.SelfAssessed(RecallRating.GOOD),
        ).filter { it::class != fitting::class }.forEach {
            assertFalse("${exercise.id}: $it", isComplete(exercise.payload, it))
        }
        assertTrue(exercise.id, isComplete(exercise.payload, Answer.DontKnow))
    }

    // All bundled exercises

    @Test
    fun `every bundled exercise accepts its own answers and rejects giving up`() {
        assertEquals(
            "every exercise type is in the starter pack",
            ExercisePayload::class.java.declaredClasses.filter { ExercisePayload::class.java.isAssignableFrom(it) }.toSet(),
            catalog.exercises.map { it.payload::class.java }.toSet(),
        )
        catalog.exercises.forEach { exercise ->
            val answer = correctAnswer(exercise.payload)
            assertTrue(exercise.id, isComplete(exercise.payload, answer))
            assertEquals(exercise.id, CORRECT, check(exercise.payload, answer).outcome)
            assertEquals(exercise.id, WRONG, check(exercise.payload, Answer.DontKnow).outcome)
        }
    }

    @Test
    fun `no bundled Spanish answer is silently accepted without its accents`() {
        val accented = catalog.exercises.flatMap { exercise ->
            when (val payload = exercise.payload) {
                is ExercisePayload.Cloze -> payload.acceptedAnswers.map { exercise to it }
                is ExercisePayload.Translation ->
                    if (payload.direction == TranslationDirection.POLISH_TO_SPANISH) {
                        payload.acceptedAnswers.map { exercise to it }
                    } else {
                        emptyList()
                    }
                else -> emptyList()
            }
        }.filter { (_, answer) -> answer.any { it in "áéíóúñ" } }
        assertTrue(accented.size > 10)
        accented.forEach { (exercise, answer) ->
            val plain = answer.map { "aeioun".getOrNull("áéíóúñ".indexOf(it)) ?: it }.joinToString("")
            val result = check(exercise.payload, Answer.Typed(plain))
            assertTrue("$plain: $result", result.outcome != CORRECT && result.note != null)
        }
    }

    // Listening

    private val listening = ExercisePayload.Listening(
        itemId = "phrase.hola",
        promptPl = "Co słyszysz?",
        choicesLanguage = Language.POLISH,
        choices = listOf("Cześć", "Dziękuję", "Przepraszam"),
        correctIndex = 0,
    )

    @Test
    fun `a listening answer counts as listening only without the text`() {
        assertEquals(Outcome.CORRECT, check(listening, Answer.Chosen(0)).outcome)
        assertEquals(Outcome.WITH_TRANSCRIPT, check(listening, Answer.Chosen(0, withTranscript = true)).outcome)
        assertEquals(Outcome.WRONG, check(listening, Answer.Chosen(1, withTranscript = true)).outcome)
        assertEquals(Outcome.WRONG, check(listening, Answer.DontKnow).outcome)
        assertEquals(Solution.Text("Cześć", Language.POLISH), check(listening, Answer.DontKnow).solution)
    }

    @Test
    fun `a listening answer must be one of the choices`() {
        assertTrue(isComplete(listening, Answer.Chosen(2)))
        assertFalse(isComplete(listening, Answer.Chosen(3)))
        assertFalse(isComplete(listening, Answer.Typed("Cześć")))
    }
}
