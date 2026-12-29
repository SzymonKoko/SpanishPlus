package io.github.szymonkoko.spanishplus.domain.lesson

import io.github.szymonkoko.spanishplus.domain.content.AudioReference
import io.github.szymonkoko.spanishplus.domain.content.CefrLevel
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.CourseUnit
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.PartOfSpeech
import io.github.szymonkoko.spanishplus.domain.content.Skill
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.learningPath
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.ReviewItem
import io.github.szymonkoko.spanishplus.domain.review.dueItems
import io.github.szymonkoko.spanishplus.domain.review.introducedItem
import io.github.szymonkoko.spanishplus.domain.review.rated
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plays the planned course of 263 lessons day by day with the real rules for sessions and reviews. */
class LongCourseTest {
    private val catalog = course(lessons = 263, wordsPerLesson = 15, exercisesPerLesson = 10)

    private fun course(lessons: Int, wordsPerLesson: Int, exercisesPerLesson: Int): ContentCatalog {
        fun words(lesson: Int) = List(wordsPerLesson) { "word.$lesson-$it" }
        val exercises = List(lessons) { lesson ->
            List(exercisesPerLesson) { number ->
                Exercise(
                    id = "exercise.$lesson-$number",
                    cefr = CefrLevel.A1,
                    topics = emptyList(),
                    skill = Skill.VOCABULARY,
                    practises = listOf(words(lesson)[number]),
                    payload = ExercisePayload.Translation(TranslationDirection.POLISH_TO_SPANISH, "słowo", listOf("palabra")),
                )
            }
        }
        return ContentCatalog(
            spanishLocale = "es-ES",
            topics = emptyList(),
            units = List(lessons) { CourseUnit("unit.$it", "Dział", CefrLevel.A1, listOf("lesson.$it")) },
            vocabulary = List(lessons, ::words).flatten().map {
                VocabularyItem(
                    it, "palabra", "słowo", PartOfSpeech.VERB,
                    cefr = CefrLevel.A1, topics = emptyList(), examples = emptyList(), audio = AudioReference.Unavailable,
                )
            },
            phrases = emptyList(),
            sentences = emptyList(),
            grammarNotes = emptyList(),
            dialogues = emptyList(),
            exercises = exercises.flatten(),
            lessons = List(lessons) { Lesson("lesson.$it", "Lekcja", CefrLevel.A1, emptyList(), words(it), exercises[it].map(Exercise::id)) },
            audioClips = emptyList(),
            placement = emptyList(),
        )
    }

    /** Every tenth day is free, and one recall in eight fails. Returns the last day and the most items due at once. */
    private fun play(minutes: Int): Pair<Int, Int> {
        val random = Random(1)
        val items = HashMap<String, ReviewItem>()
        var progress = LessonProgress()
        var mostDue = 0
        for (day in 0L until 1_500L) {
            val due = dueItems(items.values, day).map { it.itemId }
            mostDue = maxOf(mostDue, due.size)
            if (random.nextInt(10) == 0) continue
            val lesson = learningPath(catalog, PlacementState(startLessonId = "lesson.0"), progress).next
                ?: return day.toInt() to mostDue
            assembleSession(catalog, lesson, progress, due, minutes).activities.forEach { activity ->
                val id = activity.contentId
                if (activity.kind == Activity.Kind.INTRODUCE) {
                    progress += LessonProgress(introduced = setOf(id))
                    items.putIfAbsent(id, introducedItem(id, day))
                } else {
                    progress += LessonProgress(results = mapOf(id to Outcome.CORRECT))
                    val rating = if (random.nextInt(8) == 0) RecallRating.AGAIN else RecallRating.GOOD
                    items[id]?.let { items[id] = it.rated(rating, day) }
                }
            }
        }
        throw AssertionError("the course with $minutes minutes a day does not end")
    }

    @Test
    fun `with half an hour a day the course ends and the due reviews stay under control`() {
        val (days, mostDue) = play(minutes = 30)
        println("30 minutes a day: $days days, at most $mostDue items due")
        assertTrue("$days days", days < 700)
        assertTrue("$mostDue due", mostDue < 800)
    }
}
