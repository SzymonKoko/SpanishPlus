package io.github.szymonkoko.spanishplus.domain.placement

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.Skill

/** The longest possible test, however many lessons there are. */
const val MAX_PLACEMENT_QUESTIONS = 20

/** So many right answers mean that a unit is known, and so many wrong ones that it is not. */
internal const val DECIDING_ANSWERS = 2

/**
 * The next question of an adaptive test, or null when the start is found. [answers] has the questions asked
 * so far: true for a right answer, false for a wrong one, null when the learner could not listen.
 *
 * The test looks for the last known unit like a search in a sorted list: a known unit moves it forward, an
 * unknown one back. Deterministic: the same catalog and answers always give the same question. The rules are
 * in docs/PLACEMENT.md.
 */
fun nextPlacementQuestion(catalog: ContentCatalog, answers: Map<String, Boolean?>): Exercise? {
    if (answers.size >= MAX_PLACEMENT_QUESTIONS) return null
    val canListen = answers.none { it.value == null }

    /** Null while the answers do not decide and another question can be asked. */
    fun isKnown(unit: Int): Boolean? {
        val questions = catalog.placementByUnit[unit]
        val right = questions.count { answers[it.id] == true }
        val wrong = questions.count { answers[it.id] == false }
        return when {
            right >= DECIDING_ANSWERS -> true
            wrong >= DECIDING_ANSWERS -> false
            questions.any { it.canBeAsked(answers, canListen) } -> null
            else -> false
        }
    }

    var first = 0
    var end = catalog.placementByUnit.size
    while (first < end) {
        val unit = first + probe(end - first, anyKnown = first > 0)
        when (isKnown(unit)) {
            true -> first = unit + 1
            false -> end = unit
            null -> return question(catalog, unit, answers, canListen)
        }
    }
    return null
}

/** The longest test that this catalog can lead to. */
fun maxPlacementQuestions(catalog: ContentCatalog): Int {
    fun units(size: Int, anyKnown: Boolean): Int {
        if (size == 0) return 0
        val probe = probe(size, anyKnown)
        return 1 + maxOf(units(probe, anyKnown), units(size - probe - 1, anyKnown = true))
    }
    // One question can be lost, because the learner cannot listen. No other listening question follows it.
    val questions = units(catalog.placementByUnit.size, anyKnown = false) * (2 * DECIDING_ANSWERS - 1) + 1
    return minOf(questions, MAX_PLACEMENT_QUESTIONS)
}

/**
 * Which of the [size] possible units to ask about. The middle one is the fastest, but before anything is known
 * it is an earlier one: most learners who take the test are beginners, and difficult questions discourage them.
 */
private fun probe(size: Int, anyKnown: Boolean) = if (anyKnown) (size - 1) / 2 else (size - 1) / 4

private fun Exercise.canBeAsked(answers: Map<String, Boolean?>, canListen: Boolean) =
    id !in answers && (canListen || skill != Skill.LISTENING)

/** Prefers the skill that was asked the least so far, so the result says something about every skill. */
private fun question(catalog: ContentCatalog, unit: Int, answers: Map<String, Boolean?>, canListen: Boolean): Exercise {
    val asked = answers.keys.mapNotNull { (catalog.item(it) as? Exercise)?.skill }.groupingBy { it }.eachCount()
    return catalog.placementByUnit[unit].filter { it.canBeAsked(answers, canListen) }.minBy { asked[it.skill] ?: 0 }
}
