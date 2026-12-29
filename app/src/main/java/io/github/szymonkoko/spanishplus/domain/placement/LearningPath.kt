package io.github.szymonkoko.spanishplus.domain.placement

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.CourseUnit
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.lessonStatus

/** The bundled lessons in order, seen from the learner's starting point. */
data class LearningPath(
    val units: List<PathUnit>,
    /** The first planned lesson that is not completed. Null when nothing is left from the start onwards. */
    val next: Lesson?,
    /** A different start that the answers point to, or null when there is nothing to suggest. */
    val otherSuggestion: Lesson?,
) {
    val steps: List<PathStep> get() = units.flatMap { it.steps }

    /** Where the learner is now. Null when nothing is left from the start onwards. */
    val currentUnit: PathUnit? get() = units.find { unit -> unit.steps.any { it.lesson.id == next?.id } }
}

data class PathUnit(val unit: CourseUnit, val steps: List<PathStep>) {
    val completedCount: Int get() = steps.count { it.lessonStatus == LessonStatus.COMPLETED }
}

data class PathStep(
    /** The place on the whole path, counted from 1. */
    val number: Int,
    val lesson: Lesson,
    val status: PathStatus,
    val evidence: LessonEvidence,
    val lessonStatus: LessonStatus,
)

enum class PathStatus { BEFORE_START, SKIPPED, PLANNED }

fun learningPath(
    catalog: ContentCatalog,
    state: PlacementState,
    progress: LessonProgress = LessonProgress(),
): LearningPath {
    val result = evaluatePlacement(catalog, state)
    // A start that is not in this catalog, for example after a downgrade, falls back to the suggestion.
    val start = catalog.lessons.find { it.id == state.startLessonId } ?: result.suggestedStart
    val startIndex = catalog.lessons.indexOf(start)
    val steps = catalog.lessons.mapIndexed { index, lesson ->
        PathStep(
            number = index + 1,
            lesson = lesson,
            status = when {
                index < startIndex -> PathStatus.BEFORE_START
                lesson.id in state.skippedLessonIds -> PathStatus.SKIPPED
                else -> PathStatus.PLANNED
            },
            evidence = result.lessons.getValue(lesson.id),
            lessonStatus = lessonStatus(catalog, lesson, progress),
        )
    }
    return LearningPath(
        units = steps.groupBy { catalog.unitOf(it.lesson.id) }.map { (unit, own) -> PathUnit(checkNotNull(unit), own) },
        next = steps.firstOrNull {
            it.status == PathStatus.PLANNED && it.lessonStatus != LessonStatus.COMPLETED
        }?.lesson,
        otherSuggestion = result.suggestedStart
            .takeIf { result.reason != StartReason.NO_ANSWERS && it.id != start.id },
    )
}
