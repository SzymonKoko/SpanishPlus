package io.github.szymonkoko.spanishplus.domain.lesson

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Dialogue
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.GrammarNote
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.domain.content.Skill
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.review.canBeReviewed
import kotlinx.serialization.Serializable

/** The steps of a session, in order. */
enum class SessionPhase { REVIEW, NEW_MATERIAL, INPUT, OUTPUT, CHECK, EXTRA }

/** One screen of a session. It holds an ID, so what is shown always comes from the catalog. */
@Serializable
data class Activity(
    val contentId: String,
    val phase: SessionPhase,
    val kind: Kind,
    /** Asked again in the same session after a wrong answer. */
    val retry: Boolean = false,
) {
    enum class Kind {
        /** Shows a new item. There is nothing to answer. */
        INTRODUCE,

        /** Asks an exercise, or a recall card made for a single word or phrase. */
        PRACTISE,
    }
}

data class SessionPlan(
    val activities: List<Activity>,
    /** Offered after [activities] when the chosen time is not used up. */
    val extras: List<Activity>,
    /** An estimate for [activities] only. */
    val estimatedSeconds: Int,
    val extraSeconds: Int,
    /** False when the chosen time is too short, so a later session continues the lesson. */
    val coversLesson: Boolean,
)

/** How the time is divided. The values are a starting point, not a measured optimum. */
data class SessionConfig(
    /** Up to this length, due reviews may take the whole session and there are no extras. */
    val shortSessionMinutes: Int = 10,
    /** The part of a longer session that due reviews may always take. */
    val minReviewShare: Double = 1.0 / 3,
    /**
     * The largest part they may take when more is due. Without it the due reviews of a long course would grow
     * for ever, and without a limit there would be no new material.
     */
    val maxReviewShare: Double = 0.8,
    /** The part of the due reviews that a longer session tries to finish. */
    val dueShare: Double = 0.5,
    /** The part of the time left after reviews that is kept for the retrieval check. */
    val checkShare: Double = 0.15,
    val maxCheckSeconds: Int = 180,
    /** With less time than this left after reviews, the lesson is not touched. */
    val minLessonSeconds: Int = 120,
    val minExtraSeconds: Int = 120,
)

/** The exercise behind a [Activity.Kind.PRACTISE] activity. Null for an introduction or an unknown ID. */
fun payloadOf(catalog: ContentCatalog, activity: Activity): ExercisePayload? {
    if (activity.kind != Activity.Kind.PRACTISE) return null
    return when (val item = catalog.item(activity.contentId)) {
        is Exercise -> item.payload
        is VocabularyItem, is Phrase ->
            ExercisePayload.RecallCard(item.id, TranslationDirection.POLISH_TO_SPANISH)
        else -> null
    }
}

/**
 * A session of reviews only. With [minutes] it takes the beginning of [dueItemIds] that fits, and offers
 * the rest when the learner is finished. After a long break thousands of items can be due, and Android keeps
 * the running session in memory of a limited size, so everything above [MAX_REVIEW_CARDS] waits for another one.
 */
fun reviewSession(dueItemIds: List<String>, minutes: Int?, seed: Int): Session {
    val reviews = dueItemIds.distinct().map { Activity(it, SessionPhase.REVIEW, Activity.Kind.PRACTISE) }
    val count = if (minutes == null) reviews.size else minutes * 60 / RECALL_SECONDS
    val cards = reviews.take(MAX_REVIEW_CARDS)
    return Session(cards.take(count), extras = cards.drop(count), seed = seed, waiting = reviews.size - cards.size)
}

/** An hour of recall cards, the longest daily goal. */
const val MAX_REVIEW_CARDS = 240

/** A rough estimate for one recall card. */
const val RECALL_SECONDS = 15

/** The estimated time for [count] recall cards, rounded up. */
fun recallMinutes(count: Int): Int = (count * RECALL_SECONDS + 59) / 60

/** Deterministic: the same input always gives the same plan. The rules are in docs/LESSONS.md. */
fun assembleSession(
    catalog: ContentCatalog,
    lesson: Lesson,
    progress: LessonProgress,
    dueItemIds: List<String>,
    minutes: Int,
    config: SessionConfig = SessionConfig(),
): SessionPlan = SessionAssembler(catalog, lesson, progress, minutes, config).assemble(dueItemIds)

private class SessionAssembler(
    private val catalog: ContentCatalog,
    private val lesson: Lesson,
    private val progress: LessonProgress,
    minutes: Int,
    private val config: SessionConfig,
) {
    private val seconds = minutes * 60
    private val short = minutes <= config.shortSessionMinutes
    private val repeated = lessonStatus(catalog, lesson, progress) == LessonStatus.COMPLETED

    fun assemble(dueItemIds: List<String>): SessionPlan {
        val due = dueItemIds.distinct().filter(catalog::canBeReviewed).map { practise(it, SessionPhase.REVIEW) }
        val review = due.within(if (short) seconds else reviewSeconds(due))

        val left = seconds - secondsOf(review)
        val checkSeconds = (left * config.checkShare).toInt()
        val pending = if (repeated) lessonAgain() else restOfLesson()
        val lessonPart =
            if (left < config.minLessonSeconds) emptyList() else pending.within(left - checkSeconds)
        val recalls = recalls(lessonPart, except = review)
        val check =
            if (lessonPart.isEmpty()) emptyList() else recalls.within(minOf(checkSeconds, config.maxCheckSeconds))

        // The sort is stable, so the order within a phase stays as it was.
        val activities = (review + lessonPart + check).sortedBy { it.phase }
        val used = secondsOf(activities)
        val extras = extras(due, recalls, activities, seconds - used)
        return SessionPlan(
            activities = activities,
            extras = extras,
            estimatedSeconds = used,
            extraSeconds = secondsOf(extras),
            coversLesson = lessonPart.size == pending.size,
        )
    }

    private fun reviewSeconds(due: List<Activity>): Int = (secondsOf(due) * config.dueShare)
        .coerceIn(seconds * config.minReviewShare, seconds * config.maxReviewShare).toInt()

    /** Each exercise follows as soon as everything it practises was shown, so practice breaks up new material. */
    private fun restOfLesson(): List<Activity> = buildList {
        val unseen = introductions(catalog, lesson).filterNot { it in progress.introduced }.toMutableList()
        val waiting = lesson.exercises.filterNot { it in progress.results }
            .mapNotNull { catalog.item(it) as? Exercise }
            .toMutableList()

        fun addReadyExercises() {
            val ready = waiting.filter { exercise -> exercise.practises.none { it in unseen } }
            waiting -= ready
            ready.forEach { add(practise(it.id, phaseOf(it))) }
        }
        addReadyExercises()
        while (unseen.isNotEmpty()) {
            add(introduce(unseen.removeAt(0)))
            addReadyExercises()
        }
    }

    /** A completed lesson: its grammar and all exercises, starting with those that went wrong last time. */
    private fun lessonAgain(): List<Activity> {
        val notes = if (short) emptyList() else lesson.newItems.filter { catalog.item(it) is GrammarNote }
        val exercises = lesson.exercises.mapNotNull { catalog.item(it) as? Exercise }
        return notes.map(::introduce) +
            exercises.sortedBy { !wentWrong(it.id) }.map { practise(it.id, phaseOf(it)) }
    }

    /** Recall cards for the lesson's words and phrases, first for those not yet produced in this session. */
    private fun recalls(lessonPart: List<Activity>, except: List<Activity>): List<Activity> {
        val shown = progress.introduced +
            lessonPart.filter { it.kind == Activity.Kind.INTRODUCE }.map { it.contentId }
        val exercises = lessonPart.mapNotNull { catalog.item(it.contentId) as? Exercise }
        val onRecallCards = exercises.mapNotNull { (it.payload as? ExercisePayload.RecallCard)?.itemId }
        val produced = exercises.filter { phaseOf(it) == SessionPhase.OUTPUT }.flatMap { it.practises }
        return lesson.newItems
            .filter { catalog.canBeReviewed(it) && it in shown }
            .filter { repeated || it !in progress.results }
            .filterNot { id -> id in onRecallCards || except.any { it.contentId == id } }
            .sortedWith(compareBy({ !wentWrong(it) }, { it in produced }))
            .map { practise(it, SessionPhase.CHECK) }
    }

    private fun extras(
        due: List<Activity>,
        recalls: List<Activity>,
        planned: List<Activity>,
        secondsLeft: Int,
    ): List<Activity> {
        if (short || secondsLeft < config.minExtraSeconds) return emptyList()
        val answeredElsewhere = catalog.lessons.filter { it.id != lesson.id }
            .asReversed()
            .flatMap { it.exercises }
            .filter { it in progress.results }
        val (wrong, right) = answeredElsewhere.partition(::wentWrong)
        // A word that was only introduced has not been asked yet, so it may still be recalled.
        val asked = planned.filter { it.kind == Activity.Kind.PRACTISE }.map { it.contentId }.toSet()
        return (due.map { it.contentId } + wrong + recalls.map { it.contentId } + right)
            .distinct()
            .filterNot { it in asked }
            .map { practise(it, SessionPhase.EXTRA) }
            .within(secondsLeft)
    }

    private fun wentWrong(id: String) = progress.results[id] == Outcome.WRONG

    private fun introduce(id: String) = Activity(
        contentId = id,
        phase = if (catalog.item(id) is Dialogue) SessionPhase.INPUT else SessionPhase.NEW_MATERIAL,
        kind = Activity.Kind.INTRODUCE,
    )

    private fun practise(id: String, phase: SessionPhase) = Activity(id, phase, Activity.Kind.PRACTISE)

    /** The longest beginning that fits. */
    private fun List<Activity>.within(limit: Int): List<Activity> {
        var total = 0
        return takeWhile { activity ->
            total += estimatedSeconds(catalog, activity)
            total <= limit
        }
    }

    private fun secondsOf(activities: List<Activity>) = activities.sumOf { estimatedSeconds(catalog, it) }
}

private fun phaseOf(exercise: Exercise): SessionPhase = when (val payload = exercise.payload) {
    is ExercisePayload.RecallCard -> SessionPhase.CHECK
    is ExercisePayload.SentenceOrdering -> SessionPhase.OUTPUT
    is ExercisePayload.Translation -> when (payload.direction) {
        TranslationDirection.POLISH_TO_SPANISH -> SessionPhase.OUTPUT
        TranslationDirection.SPANISH_TO_POLISH -> SessionPhase.INPUT
    }
    is ExercisePayload.MultipleChoice, is ExercisePayload.Cloze, is ExercisePayload.Matching ->
        if (exercise.skill == Skill.READING) SessionPhase.INPUT else SessionPhase.NEW_MATERIAL
    is ExercisePayload.Listening -> SessionPhase.INPUT
}

/** Rough estimates for a beginner, including reading the feedback. */
fun estimatedSeconds(catalog: ContentCatalog, activity: Activity): Int = when (val payload = payloadOf(catalog, activity)) {
    null -> when (catalog.item(activity.contentId)) {
        is GrammarNote -> 75
        is Dialogue -> 60
        else -> 20
    }
    is ExercisePayload.RecallCard -> RECALL_SECONDS
    is ExercisePayload.Matching -> 10 * payload.itemIds.size
    is ExercisePayload.Cloze -> 25
    is ExercisePayload.Translation -> 40
    is ExercisePayload.SentenceOrdering -> 35
    is ExercisePayload.MultipleChoice -> if (payload.dialogueId == null) 25 else 70
    is ExercisePayload.Listening -> if (catalog.item(payload.itemId) is Dialogue) 70 else 30
}
