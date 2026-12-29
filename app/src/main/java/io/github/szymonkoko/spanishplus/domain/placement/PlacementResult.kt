package io.github.szymonkoko.spanishplus.domain.placement

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.Skill

/** What the answers say about each skill and where to start. The rules are in docs/PLACEMENT.md. */
data class PlacementResult(
    /** One entry per [Skill], also for skills that were not assessed. There is no overall score. */
    val skills: List<SkillResult>,
    val suggestedStart: Lesson,
    val reason: StartReason,
    /**
     * The skills with a wrong answer in [suggestedStart], or in the rest of its unit for
     * [StartReason.GAP_IN_UNIT]. Empty for other reasons.
     */
    val gapSkills: Set<Skill>,
    /** Every lesson in the catalog by ID. */
    val lessons: Map<String, LessonEvidence>,
)

data class SkillResult(
    val skill: Skill,
    val correct: Int,
    val answered: Int,
    /** The earliest lesson with a wrong answer for this skill. */
    val firstGap: Lesson?,
    /** Whether the catalog has any exercise for this skill. */
    val hasContent: Boolean,
) {
    val assessed: Boolean get() = answered > 0
}

enum class LessonEvidence {
    /** Every answer about the lesson was correct. */
    CONFIRMED,

    /** At least one answer was wrong or "I don't know". */
    GAP,

    /** No answer says anything about the lesson. */
    NOT_CHECKED,
}

enum class StartReason {
    /** There are no answers, so the path starts at the beginning. */
    NO_ANSWERS,
    GAP,

    /** The lesson had no question, but later lessons of its unit had wrong answers. */
    GAP_IN_UNIT,

    /** Everything earlier was confirmed and this is the first lesson without a question. */
    NOT_CHECKED,

    /** Every lesson was confirmed, so only the end of the path is left to suggest. */
    ALL_CONFIRMED,
}

/** Deterministic: the same catalog and answers always give the same result. Needs at least one lesson. */
fun evaluatePlacement(catalog: ContentCatalog, state: PlacementState): PlacementResult {
    val answered = catalog.lessons.flatMap { lesson ->
        lesson.exercises.mapNotNull { id ->
            val exercise = catalog.item(id) as? Exercise
            val correct = state.answers[id]
            if (exercise == null || correct == null) null else AnsweredExercise(lesson, exercise.skill, correct)
        }
    }
    val byLesson = answered.groupBy { it.lesson.id }
    val evidence = catalog.lessons.associate { lesson ->
        val about = byLesson[lesson.id]
        lesson.id to when {
            about == null -> LessonEvidence.NOT_CHECKED
            about.all { it.correct } -> LessonEvidence.CONFIRMED
            else -> LessonEvidence.GAP
        }
    }
    val possible = if (state.adaptive) lessonsAfterKnownUnits(catalog, answered) else catalog.lessons
    val firstUnconfirmed = possible.firstOrNull { evidence[it.id] != LessonEvidence.CONFIRMED }
    val start = firstUnconfirmed ?: catalog.lessons.last()

    fun wrongSkills(about: List<AnsweredExercise>) = about.filter { !it.correct }.map { it.skill }.toSet()
    val gapInLesson = wrongSkills(byLesson[start.id].orEmpty())
    val gapInUnit = catalog.unitOf(start.id)?.takeIf { state.adaptive }
        ?.let { unit -> wrongSkills(unit.lessons.flatMap { byLesson[it].orEmpty() }) }.orEmpty()
    val reason = when {
        answered.isEmpty() -> StartReason.NO_ANSWERS
        firstUnconfirmed == null -> StartReason.ALL_CONFIRMED
        gapInLesson.isNotEmpty() -> StartReason.GAP
        gapInUnit.isNotEmpty() -> StartReason.GAP_IN_UNIT
        else -> StartReason.NOT_CHECKED
    }
    return PlacementResult(
        skills = Skill.entries.map { skill ->
            val ofSkill = answered.filter { it.skill == skill }
            SkillResult(
                skill = skill,
                correct = ofSkill.count { it.correct },
                answered = ofSkill.size,
                firstGap = ofSkill.firstOrNull { !it.correct }?.lesson,
                hasContent = catalog.exercises.any { it.skill == skill },
            )
        },
        suggestedStart = start,
        reason = reason,
        gapSkills = when (reason) {
            StartReason.GAP -> gapInLesson
            StartReason.GAP_IN_UNIT -> gapInUnit
            else -> emptySet()
        },
        lessons = evidence,
    )
}

/** An adaptive test asks about a few units only. When one of them is known, all before it count as known too. */
private fun lessonsAfterKnownUnits(catalog: ContentCatalog, answered: List<AnsweredExercise>): List<Lesson> {
    val right = answered.filter { it.correct }.groupingBy { catalog.unitOf(it.lesson.id) }.eachCount()
    val lastKnown = catalog.units.indexOfLast { unit -> (right[unit] ?: 0) >= DECIDING_ANSWERS }
    val known = catalog.units.take(lastKnown + 1).flatMap { it.lessons }.toSet()
    return catalog.lessons.filterNot { it.id in known }
}

private class AnsweredExercise(val lesson: Lesson, val skill: Skill, val correct: Boolean)
