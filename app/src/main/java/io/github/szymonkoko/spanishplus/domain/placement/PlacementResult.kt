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
    /** The skills with a wrong answer in [suggestedStart]. Empty unless [reason] is [StartReason.GAP]. */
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

    /** Everything earlier was confirmed and this is the first lesson without a question. */
    NOT_CHECKED,

    /** Every lesson was confirmed, so only the end of the path is left to suggest. */
    ALL_CONFIRMED,
}

/** Deterministic: the same catalog and answers always give the same result. Needs at least one lesson. */
fun evaluatePlacement(catalog: ContentCatalog, answers: Map<String, Boolean>): PlacementResult {
    val answered: List<AnsweredExercise> = catalog.lessons.flatMap { lesson ->
        lesson.exercises.mapNotNull { id ->
            val exercise = catalog.item(id) as? Exercise
            val correct = answers[id]
            if (exercise == null || correct == null) null else AnsweredExercise(lesson, exercise.skill, correct)
        }
    }
    val evidence = catalog.lessons.associate { lesson ->
        val about = answered.filter { it.lesson.id == lesson.id }
        lesson.id to when {
            about.isEmpty() -> LessonEvidence.NOT_CHECKED
            about.all { it.correct } -> LessonEvidence.CONFIRMED
            else -> LessonEvidence.GAP
        }
    }
    val firstUnconfirmed = catalog.lessons.firstOrNull { evidence[it.id] != LessonEvidence.CONFIRMED }
    val start = firstUnconfirmed ?: catalog.lessons.last()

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
        reason = when {
            answered.isEmpty() -> StartReason.NO_ANSWERS
            firstUnconfirmed == null -> StartReason.ALL_CONFIRMED
            evidence[start.id] == LessonEvidence.GAP -> StartReason.GAP
            else -> StartReason.NOT_CHECKED
        },
        gapSkills = answered.filter { it.lesson.id == start.id && !it.correct }.map { it.skill }.toSet(),
        lessons = evidence,
    )
}

private class AnsweredExercise(val lesson: Lesson, val skill: Skill, val correct: Boolean)
