package io.github.szymonkoko.spanishplus.domain.lesson

import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase.CHECK
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase.EXTRA
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase.INPUT
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase.NEW_MATERIAL
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase.OUTPUT
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase.REVIEW
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPlanTest {
    private val catalog = bundledCatalog
    private val cafe = lesson("food-cafe")
    private val greetings = lesson("introductions-greetings")
    private val aboutMe = lesson("introductions-about-me")

    /** More than any session can hold. */
    private val manyDue = catalog.vocabulary.map { it.id }

    private fun plan(
        lesson: Lesson,
        minutes: Int,
        progress: LessonProgress = LessonProgress(),
        due: List<String> = emptyList(),
    ) = assembleSession(catalog, lesson, progress, due, minutes)

    private fun SessionPlan.phases() = activities.map { it.phase }.distinct()

    private fun SessionPlan.ids(phase: SessionPhase) = activities.filter { it.phase == phase }.map { it.contentId }

    /** What the stored progress is after doing the whole session. */
    private fun LessonProgress.after(plan: SessionPlan) = plan.activities.fold(this) { progress, activity ->
        progress + when (activity.kind) {
            Activity.Kind.INTRODUCE -> LessonProgress(introduced = setOf(activity.contentId))
            Activity.Kind.PRACTISE -> LessonProgress(results = mapOf(activity.contentId to Outcome.CORRECT))
        }
    }

    @Test
    fun `a 30-minute session has every step in order and covers the lesson`() {
        val plan = plan(cafe, 30, due = listOf("word.hoy", "phrase.gracias"))
        assertEquals(listOf(REVIEW, NEW_MATERIAL, INPUT, OUTPUT, CHECK), plan.phases())
        assertEquals(listOf("word.hoy", "phrase.gracias"), plan.ids(REVIEW))
        assertTrue(plan.coversLesson)
        assertEquals(LessonStatus.COMPLETED, lessonStatus(catalog, cafe, LessonProgress().after(plan)))
    }

    @Test
    fun `without due items there is no review step and the lesson gets the time`() {
        val plan = plan(cafe, 30)
        assertEquals(listOf(NEW_MATERIAL, INPUT, OUTPUT, CHECK), plan.phases())
        assertTrue(plan.coversLesson)
    }

    @Test
    fun `short sessions give due reviews priority over new material`() {
        val plan = plan(cafe, 5, due = manyDue)
        assertEquals(listOf(REVIEW), plan.phases())
        assertEquals(manyDue.take(plan.activities.size), plan.ids(REVIEW))
        assertTrue(plan.estimatedSeconds in 270..300)
        assertFalse(plan.coversLesson)
        assertEquals(emptyList<Activity>(), plan.extras)
    }

    @Test
    fun `a short session with a few due items uses the rest for the lesson`() {
        val plan = plan(greetings, 5, due = listOf("word.hoy", "word.agua"))
        assertEquals(REVIEW, plan.phases().first())
        assertTrue(plan.ids(NEW_MATERIAL).isNotEmpty())
    }

    @Test
    fun `longer sessions limit reviews and offer the rest as extras`() {
        val plan = plan(greetings, 30, due = manyDue.take(80))
        assertTrue(plan.ids(REVIEW).size * 15 <= 600)
        assertTrue(plan.coversLesson)
        assertEquals(manyDue[plan.ids(REVIEW).size], plan.extras.first().contentId)
        assertTrue(plan.extras.all { it.phase == EXTRA })
    }

    @Test
    fun `the more is due the more time reviews get, but new material always has a part`() {
        val all = (catalog.vocabulary + catalog.phrases).map { it.id }
        fun reviewSeconds(minutes: Int, due: Int) = plan(greetings, minutes, due = all.take(due)).ids(REVIEW).size * 15
        assertEquals("a third, although half of the due items would need less", 600, reviewSeconds(30, 60))
        assertEquals("half of what is due", 900, reviewSeconds(30, 120))
        assertEquals("the limit", 960, reviewSeconds(20, 134))
        assertTrue(plan(greetings, 20, due = all).ids(NEW_MATERIAL).isNotEmpty())
    }

    @Test
    fun `a review session has a limited size and knows how much waits`() {
        val due = List(3_000) { "word.$it" }
        val all = reviewSession(due, minutes = null, seed = 1)
        assertEquals(listOf(MAX_REVIEW_CARDS, 0, 3_000 - MAX_REVIEW_CARDS), listOf(all.queue.size, all.extras.size, all.waiting))
        val short = reviewSession(due, minutes = 5, seed = 1)
        assertEquals(listOf(20, MAX_REVIEW_CARDS - 20, 3_000 - MAX_REVIEW_CARDS), listOf(short.queue.size, short.extras.size, short.waiting))
        assertEquals(0, reviewSession(due.take(30), minutes = 5, seed = 1).waiting)
    }

    @Test
    fun `due IDs that are unknown or cannot be recalled are ignored`() {
        val plan = plan(cafe, 30, due = listOf("word.removed", "grammar.articles", "word.hoy", "word.hoy"))
        assertEquals(listOf("word.hoy"), plan.ids(REVIEW))
    }

    @Test
    fun `no session is longer than the chosen time or empty`() {
        val progresses = listOf(LessonProgress(), completed(*catalog.lessons.toTypedArray()))
        for (lesson in catalog.lessons) for (minutes in listOf(5, 10, 20, 30, 45, 60)) for (progress in progresses) {
            for (due in listOf(emptyList(), manyDue)) {
                val plan = plan(lesson, minutes, progress, due)
                val name = "${lesson.id}, $minutes min"
                assertTrue(name, plan.activities.isNotEmpty())
                assertTrue(name, plan.estimatedSeconds + plan.extraSeconds <= minutes * 60)
                val ids = (plan.activities + plan.extras).map { it.contentId to it.kind }
                assertEquals(name, ids.distinct(), ids)
            }
        }
    }

    @Test
    fun `nothing is practised before it is shown`() = catalog.lessons.forEach { lesson ->
        val shown = mutableSetOf<String>()
        val separately = introductions(catalog, lesson).toSet()
        plan(lesson, 60).activities.forEach { activity ->
            if (activity.kind == Activity.Kind.INTRODUCE) {
                shown += activity.contentId
            } else {
                val item = catalog.item(activity.contentId)
                val needed = (item as? Exercise)?.practises ?: listOf(activity.contentId)
                val missing = needed.filter { it in separately && it !in shown }
                assertEquals(activity.contentId, emptyList<String>(), missing)
            }
        }
    }

    @Test
    fun `short sessions add up to the whole lesson`() = catalog.lessons.forEach { lesson ->
        var progress = LessonProgress()
        var sessions = 0
        while (lessonStatus(catalog, lesson, progress) != LessonStatus.COMPLETED) {
            val plan = plan(lesson, 5, progress)
            // Every session has something to answer, not only new cards.
            assertTrue(lesson.id, plan.activities.any { it.kind == Activity.Kind.PRACTISE })
            progress = progress.after(plan)
            sessions++
            assertTrue(lesson.id, sessions <= 6)
        }
        assertTrue("${lesson.id} fits in $sessions", sessions >= 1)
    }

    @Test
    fun `an interrupted lesson continues with what is left`() {
        val done = LessonProgress(
            introduced = greetings.newItems.toSet(),
            results = mapOf("exercise.greetings-match" to Outcome.WRONG),
        )
        assertEquals(LessonStatus.STARTED, lessonStatus(catalog, greetings, done))
        val plan = plan(greetings, 30, done)
        assertTrue(plan.activities.none { it.kind == Activity.Kind.INTRODUCE })
        val exercises = plan.activities.map { it.contentId }.filter { it.startsWith("exercise.") }
        assertEquals((greetings.exercises - "exercise.greetings-match").toSet(), exercises.toSet())
    }

    @Test
    fun `a dialogue is first heard, then read with its question, and not shown with a translation`() {
        val plan = plan(cafe, 30)
        assertTrue(plan.activities.none { it.contentId == "dialogue.at-the-cafe" })
        assertEquals(listOf("exercise.cafe-price-listening", "exercise.cafe-order-choice"), plan.ids(INPUT))
    }

    @Test
    fun `the check recalls new words first that were not produced in the session`() {
        val plan = plan(cafe, 20)
        val produced = plan.ids(OUTPUT).flatMap { (catalog.item(it) as Exercise).practises }
        val recalled = plan.ids(CHECK).filterNot { it.startsWith("exercise.") }
        assertTrue(recalled.isNotEmpty())
        assertEquals(recalled.sortedBy { it in produced }, recalled)
        assertTrue(recalled.size * 15 <= SessionConfig().maxCheckSeconds)
    }

    @Test
    fun `a completed lesson repeats its exercises with the wrong ones first`() {
        val progress = completed(aboutMe) +
            LessonProgress(results = mapOf("exercise.ser-plural-cloze" to Outcome.WRONG))
        val plan = plan(aboutMe, 30, progress)
        val exercises = plan.ids(NEW_MATERIAL).filter { it.startsWith("exercise.") }
        assertEquals("exercise.ser-plural-cloze", exercises.first())
        assertTrue(plan.activities.map { it.contentId }.containsAll(aboutMe.exercises))
        assertEquals(listOf("grammar.ser-present"), plan.activities.filter { it.kind == Activity.Kind.INTRODUCE }.map { it.contentId })
    }

    @Test
    fun `extras start with earlier mistakes and appear only when there is time`() {
        val progress = completed(greetings, aboutMe) +
            LessonProgress(results = mapOf("exercise.name-cloze" to Outcome.WRONG))
        assertEquals("exercise.name-cloze", plan(lesson("introductions-courtesy"), 30, progress).extras.first().contentId)
        assertEquals(emptyList<Activity>(), plan(lesson("introductions-courtesy"), 10, progress).extras)
    }

    @Test
    fun `new words that did not fit in the check are offered as extras`() {
        val numbers = lesson("numbers-11-20")
        val plan = plan(numbers, 60)
        val asked = (plan.activities + plan.extras).filter { it.kind == Activity.Kind.PRACTISE }.map { it.contentId }
        val words = numbers.newItems.filterNot { it.startsWith("grammar.") }
        assertTrue(plan.extras.isNotEmpty())
        assertEquals(words.toSet(), asked.filterNot { it.startsWith("exercise.") }.toSet())
    }

    @Test
    fun `more time brings more activities`() {
        val sizes = listOf(5, 10, 20, 45).map { minutes ->
            plan(cafe, minutes, completed(*catalog.lessons.take(5).toTypedArray())).let { it.activities.size + it.extras.size }
        }
        assertEquals(sizes.distinct().sorted(), sizes)
    }

    @Test
    fun `the same input gives the same plan`() =
        assertEquals(plan(cafe, 20, due = manyDue), plan(cafe, 20, due = manyDue))

    @Test
    fun `a word is asked as a recall card from Polish`() {
        val card = payloadOf(catalog, Activity("word.agua", REVIEW, Activity.Kind.PRACTISE))
        assertEquals("word.agua", (card as ExercisePayload.RecallCard).itemId)
    }
}
