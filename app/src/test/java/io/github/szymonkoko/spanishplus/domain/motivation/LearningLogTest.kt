package io.github.szymonkoko.spanishplus.domain.motivation

import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.review.day
import java.time.ZonedDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LearningLogTest {
    private val evening = ZonedDateTime.parse("2026-03-10T18:00+01:00[Europe/Warsaw]")

    private fun practise(id: String, retry: Boolean = false) =
        Activity(id, SessionPhase.OUTPUT, Activity.Kind.PRACTISE, retry)

    private fun record(
        activity: Activity,
        outcome: Outcome? = Outcome.CORRECT,
        moment: ZonedDateTime = evening,
    ) = learningRecord(bundledCatalog, activity, outcome, moment)

    private suspend fun awards(vararg records: LearningRecord): List<Award> {
        val log = FakeLearningLogRepository()
        log.record(records.toList())
        return log.stored.map { it.second }
    }

    private fun kindOf(id: String, outcome: Outcome = Outcome.CORRECT) = record(practise(id), outcome).kind

    @Test
    fun `every exercise type trains one thing`() {
        assertEquals(LearningKind.RECALL, kindOf("word.agua"))
        assertEquals(LearningKind.PRODUCTION, kindOf("exercise.name-cloze"))
        assertEquals(LearningKind.PRODUCTION, kindOf("exercise.name-question-translate"))
        assertEquals(LearningKind.RECOGNITION, kindOf("exercise.greetings-match"))
        assertEquals(LearningKind.RECOGNITION, kindOf("exercise.greeting-morning-choice"))
        fun shown(id: String) = record(Activity(id, SessionPhase.NEW_MATERIAL, Activity.Kind.INTRODUCE), null).kind
        assertEquals(LearningKind.NEW_ITEM, shown("phrase.hola"))
        assertEquals(LearningKind.NEW_NOTE, shown(bundledCatalog.grammarNotes.first().id))
        assertEquals("every kind that can be answered has points", 0, LearningKind.entries.count { !it.isNew && it.xp <= 0 })
    }

    @Test
    fun `listening with the text shown is not evidence of listening`() = runTest {
        val listening = bundledCatalog.exercises.first { it.id.isListening() }.id
        assertEquals(LearningKind.LISTENING, kindOf(listening))
        assertEquals(LearningKind.RECOGNITION, kindOf(listening, Outcome.WITH_TRANSCRIPT))
        val log = FakeLearningLogRepository()
        log.record(listOf(record(practise(listening), Outcome.WITH_TRANSCRIPT)))
        assertEquals(2, log.xp)
        assertEquals(0, log.days.value.single().listeningCorrect)
        // Listening properly later that day does not pay a second time.
        log.record(listOf(record(practise(listening), moment = evening.plusMinutes(5))))
        assertEquals(2, log.xp)
    }

    private fun String.isListening() = kindOf(this) == LearningKind.LISTENING

    @Test
    fun `a recall card in a lesson and a recall of its word are the same thing`() = runTest {
        val card = record(practise("exercise.nice-to-meet-you-recall"))
        val word = record(practise(card.contentId), moment = evening.plusMinutes(5))
        assertEquals(card.contentId, word.contentId)
        assertEquals(listOf(5, 0), awards(card, word).map { it.xp })
    }

    @Test
    fun `a right first answer earns points and time`() = runTest {
        assertEquals(listOf(Award(first = true, goalSeconds = 25, xp = 10)), awards(record(practise("exercise.name-cloze"))))
        assertEquals(10, awards(record(practise("exercise.name-cloze"), Outcome.ACCENT_SLIP)).single().xp)
    }

    @Test
    fun `a corrected mistake earns only time and further attempts nothing`() = runTest {
        val id = "exercise.name-cloze"
        assertEquals(
            listOf(Award(true, 0, 0), Award(false, 25, 0), Award(false, 0, 0)),
            awards(
                record(practise(id), Outcome.WRONG),
                record(practise(id, retry = true), moment = evening.plusMinutes(1)),
                // A new session on the same day.
                record(practise(id), moment = evening.plusMinutes(9)),
            ),
        )
    }

    @Test
    fun `answering without knowing earns nothing however often`() = runTest {
        val guesses = List(20) { record(practise("exercise.name-cloze"), Outcome.WRONG, evening.plusMinutes(it.toLong())) }
        assertEquals(0, awards(*guesses.toTypedArray()).sumOf { it.xp + it.goalSeconds })
    }

    @Test
    fun `a repeated attempt after the day changed still earns no points`() = runTest {
        val beforeFour = ZonedDateTime.parse("2026-03-11T03:59+01:00[Europe/Warsaw]")
        val wrong = record(practise("exercise.name-cloze"), Outcome.WRONG, beforeFour)
        val corrected = record(practise("exercise.name-cloze", retry = true), moment = beforeFour.plusMinutes(2))
        assertEquals(day("2026-03-10"), wrong.day)
        assertEquals(day("2026-03-11"), corrected.day)
        assertEquals(listOf(0, 0), awards(wrong, corrected).map { it.xp })
    }

    @Test
    fun `the same exercise earns points again on the next learning day`() = runTest {
        val lateNight = ZonedDateTime.parse("2026-03-11T03:59+01:00[Europe/Warsaw]")
        val records = listOf(evening, lateNight, lateNight.plusMinutes(1)).map { record(practise("word.agua"), moment = it) }
        assertEquals(listOf(5, 0, 5), awards(*records.toTypedArray()).map { it.xp })
    }

    @Test
    fun `travelling west does not pay for the same day twice`() = runTest {
        val tokyo = ZonedDateTime.parse("2026-03-11T09:00+09:00[Asia/Tokyo]")
        val losAngeles = tokyo.plusHours(2).withZoneSameInstant(java.time.ZoneId.of("America/Los_Angeles"))
        val back = tokyo.plusHours(20).withZoneSameInstant(java.time.ZoneId.of("America/Los_Angeles"))
        val records = listOf(tokyo, losAngeles, back).map { record(practise("word.agua"), moment = it) }
        assertEquals(listOf("2026-03-11", "2026-03-10", "2026-03-11").map(::day), records.map { it.day })
        // The day in Los Angeles is another calendar day, and the day after that is one already paid for.
        assertEquals(listOf(5, 5, 0), awards(*records.toTypedArray()).map { it.xp })
    }

    @Test
    fun `new material gives time once ever and never points`() = runTest {
        val shown = Activity("phrase.hola", SessionPhase.NEW_MATERIAL, Activity.Kind.INTRODUCE)
        val recalled = record(practise("phrase.hola"), moment = evening.plusMinutes(1))
        assertEquals(
            listOf(Award(true, 20, 0), Award(true, 15, 5), Award(false, 0, 0)),
            awards(record(shown, null), recalled, record(shown, null, evening.plusDays(3))),
        )
    }

    @Test
    fun `storing the same record again changes nothing`() = runTest {
        val log = FakeLearningLogRepository()
        val records = listOf(record(practise("word.agua")))
        repeat(2) { log.record(records) }
        assertEquals(5, log.xp)
    }
}
