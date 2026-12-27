package io.github.szymonkoko.spanishplus.domain.lesson

import io.github.szymonkoko.spanishplus.domain.lesson.Outcome.CORRECT
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome.WRONG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionTest {
    private fun activity(id: String, phase: SessionPhase = SessionPhase.OUTPUT) =
        Activity(id, phase, Activity.Kind.PRACTISE)

    private val session = Session(
        queue = listOf(activity("exercise.a"), activity("exercise.b")),
        extras = listOf(activity("exercise.c", SessionPhase.EXTRA)),
        seed = 1,
    )

    @Test
    fun `a wrong answer comes back once at the end and the first answer counts`() {
        val asked = session.answered(Answer.DontKnow, WRONG).next().answered(Answer.Chosen(0), CORRECT).next()
        assertEquals(activity("exercise.a").copy(retry = true), asked.current)

        val finished = asked.answered(Answer.DontKnow, WRONG).next()
        assertNull(finished.current)
        assertEquals(3, finished.queue.size)
        assertEquals(mapOf("exercise.a" to WRONG, "exercise.b" to CORRECT), finished.outcomes)
        val corrected = asked.answered(Answer.Chosen(0), CORRECT)
        assertEquals(WRONG, corrected.outcomes["exercise.a"])
    }

    @Test
    fun `an answer cannot be changed after it was checked`() {
        val answered = session.answered(Answer.DontKnow, WRONG)
        assertEquals(answered, answered.answered(Answer.Chosen(0), CORRECT))
    }

    @Test
    fun `extras continue a finished session once`() {
        val finished = session.next().next()
        assertEquals(finished, finished.next())
        val more = finished.withExtras()
        assertEquals("exercise.c", more.current?.contentId)
        assertEquals(more, more.withExtras())
    }
}
