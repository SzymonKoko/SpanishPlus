package io.github.szymonkoko.spanishplus.domain.motivation

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.TranslationDirection
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.lesson.estimatedSeconds
import io.github.szymonkoko.spanishplus.domain.lesson.payloadOf
import io.github.szymonkoko.spanishplus.domain.review.canBeReviewed
import io.github.szymonkoko.spanishplus.domain.review.learningDay
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * What an activity trains and the points for a right answer. The harder it is to guess, the more it gives.
 * The database stores the names, so they must not change. The rules are in docs/MOTIVATION.md.
 */
@Serializable
enum class LearningKind(val xp: Int) {
    /** A word or phrase shown for the first time. There is nothing to answer, so there are no points. */
    NEW_ITEM(0),

    /** The same for a grammar note or a dialogue. */
    NEW_NOTE(0),

    /** A word or phrase recalled from memory. */
    RECALL(5),

    /** A question about something heard, without reading the text first. */
    LISTENING(5),

    /** Spanish written or put together by the learner. */
    PRODUCTION(10),

    /** Spanish translated into Polish. */
    UNDERSTANDING(5),

    /** Picking from given answers, which can also be a lucky guess. */
    RECOGNITION(2),
    ;

    val isNew: Boolean get() = this == NEW_ITEM || this == NEW_NOTE
}

/** One thing the learner did, before it is known what it is worth. [contentId] and [atMillis] identify it. */
@Serializable
data class LearningRecord(
    /** For a recall, the word or phrase, whatever card asked for it. */
    val contentId: String,
    val atMillis: Long,
    /** The local learning day at that moment. It stays right when the record is stored later. */
    val day: Long,
    val kind: LearningKind,
    /** Always true for new material. */
    val correct: Boolean,
    /** Asked again in the same session, after the solution was shown. */
    val repeated: Boolean,
    /** The estimate that the session plan also uses. It is not a measured time. */
    val seconds: Int,
)

/** The [outcome] is null for new material that was only shown. */
fun learningRecord(
    catalog: ContentCatalog,
    activity: Activity,
    outcome: Outcome?,
    moment: ZonedDateTime,
): LearningRecord {
    val payload = payloadOf(catalog, activity)
    return LearningRecord(
        contentId = (payload as? ExercisePayload.RecallCard)?.itemId ?: activity.contentId,
        atMillis = moment.toInstant().toEpochMilli(),
        day = learningDay(moment),
        kind = when (payload) {
            null -> if (catalog.canBeReviewed(activity.contentId)) LearningKind.NEW_ITEM else LearningKind.NEW_NOTE
            is ExercisePayload.RecallCard -> LearningKind.RECALL
            is ExercisePayload.Listening ->
                if (outcome == Outcome.WITH_TRANSCRIPT) LearningKind.RECOGNITION else LearningKind.LISTENING
            is ExercisePayload.SentenceOrdering, is ExercisePayload.Cloze -> LearningKind.PRODUCTION
            is ExercisePayload.Translation -> when (payload.direction) {
                TranslationDirection.POLISH_TO_SPANISH -> LearningKind.PRODUCTION
                TranslationDirection.SPANISH_TO_POLISH -> LearningKind.UNDERSTANDING
            }
            is ExercisePayload.MultipleChoice, is ExercisePayload.Matching -> LearningKind.RECOGNITION
        },
        correct = outcome != Outcome.WRONG,
        repeated = activity.retry,
        seconds = estimatedSeconds(catalog, activity),
    )
}

/** An earlier record of the same content, as far as it matters for [award]. */
data class EarlierRecord(val kind: LearningKind, val day: Long, val goalSeconds: Int)

/** What a record is worth. It is stored with the record, so a later change of the rules takes nothing away. */
data class Award(
    /** Whether this was the first attempt of the day, or the first time that new material was shown. */
    val first: Boolean,
    val goalSeconds: Int,
    val xp: Int,
)

/**
 * Time for the daily goal is given once a day for each exercise that ends with a right answer, also after a
 * correction. Points are only for the first attempt of the day, so guessing until it is right gains nothing.
 * New material counts once ever.
 */
fun award(record: LearningRecord, earlier: List<EarlierRecord>): Award {
    val same = earlier.filter { it.kind.isNew == record.kind.isNew && (record.kind.isNew || it.day == record.day) }
    val first = same.isEmpty() && !record.repeated
    val credited = same.any { it.goalSeconds > 0 }
    return Award(
        first = first,
        goalSeconds = if (record.correct && !credited) record.seconds else 0,
        xp = if (record.correct && first) record.kind.xp else 0,
    )
}

/** Everything the learner did on one learning day. Repeated attempts are left out of the counts. */
data class DaySummary(
    val day: Long,
    val goalSeconds: Int = 0,
    val xp: Int = 0,
    /** Words and phrases shown for the first time. */
    val newItems: Int = 0,
    /** Recalls of words and phrases that were due. */
    val reviews: Int = 0,
    val reviewsCorrect: Int = 0,
    /** All other answers: exercises, and recalls of items that were not due. */
    val practice: Int = 0,
    val practiceCorrect: Int = 0,
    val listeningCorrect: Int = 0,
    val productionCorrect: Int = 0,
)

interface LearningLogRepository {
    /** One summary for every day with a record, the oldest first. Empty when the database cannot be read. */
    val days: Flow<List<DaySummary>>

    /**
     * Stores the records with their awards. Storing the same record again changes nothing, so a save can be
     * repeated when it is not known whether it succeeded.
     *
     * @throws java.io.IOException if they cannot be stored. Nothing is stored then.
     */
    suspend fun record(records: List<LearningRecord>)
}
