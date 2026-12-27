package io.github.szymonkoko.spanishplus.domain.lesson

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import kotlinx.serialization.Serializable

/**
 * What the learner did in lessons. It refers to content by ID and never copies it, so lesson statuses are
 * recalculated against the bundled catalog and IDs that no longer exist are ignored.
 */
@Serializable
data class LessonProgress(
    /** Words, phrases, grammar notes, and dialogues the learner was shown as new material. */
    val introduced: Set<String> = emptySet(),
    /**
     * The first answer in the latest session, by exercise ID, or by word or phrase ID for a recall of
     * that item alone. A repeated attempt within a session is not stored: the solution was just shown.
     */
    val results: Map<String, Outcome> = emptyMap(),
    /**
     * Lessons that were completed at least once. An update can add an exercise to a lesson and so open it
     * again, but what the learner achieved must stay.
     */
    val completed: Set<String> = emptySet(),
) {
    val isEmpty: Boolean get() = introduced.isEmpty() && results.isEmpty() && completed.isEmpty()

    /** Newer results replace older ones. */
    operator fun plus(newer: LessonProgress) =
        LessonProgress(introduced + newer.introduced, results + newer.results, completed + newer.completed)

    /** Removes what [saved] already contains. A result that has changed since stays. */
    operator fun minus(saved: LessonProgress) = LessonProgress(
        introduced = introduced - saved.introduced,
        results = results.filter { (id, outcome) -> saved.results[id] != outcome },
        completed = completed - saved.completed,
    )
}

enum class LessonStatus { NOT_STARTED, STARTED, COMPLETED }

/** A lesson is completed when all its material was shown and every exercise was answered, right or wrong. */
fun lessonStatus(catalog: ContentCatalog, lesson: Lesson, progress: LessonProgress): LessonStatus {
    val shown = introductions(catalog, lesson).map { it in progress.introduced }
    val answered = lesson.exercises.map { it in progress.results }
    val steps = shown + answered
    return when {
        steps.all { it } -> LessonStatus.COMPLETED
        steps.any { it } -> LessonStatus.STARTED
        else -> LessonStatus.NOT_STARTED
    }
}

/** Every lesson completed now or before, also when an update has opened it again. */
fun completedLessons(catalog: ContentCatalog, progress: LessonProgress): Set<String> =
    progress.completed + catalog.lessons
        .filter { it.id !in progress.completed && lessonStatus(catalog, it, progress) == LessonStatus.COMPLETED }
        .map { it.id }

/**
 * The new items that get their own card. A dialogue with a question is left out: it is first read or heard
 * with the question, and its translation would give the answer away.
 */
internal fun introductions(catalog: ContentCatalog, lesson: Lesson): List<String> {
    val askedAbout = lesson.exercises.mapNotNull {
        when (val payload = (catalog.item(it) as? Exercise)?.payload) {
            is ExercisePayload.MultipleChoice -> payload.dialogueId
            is ExercisePayload.Listening -> payload.itemId
            else -> null
        }
    }
    return lesson.newItems.filterNot { catalog.item(it) is Dialogue && it in askedAbout }
}
