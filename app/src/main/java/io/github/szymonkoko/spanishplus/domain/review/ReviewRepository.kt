package io.github.szymonkoko.spanishplus.domain.review

import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** Something the learner did with one word or phrase that the schedule has to know about. */
@Serializable
data class ReviewEvent(
    val itemId: String,
    /** Milliseconds since 1970. Together with [itemId] it identifies a recall. */
    val atMillis: Long,
    /** The local day at that moment. It stays right when the event is stored later or in another time zone. */
    val day: Long,
    /** Null when the item was only shown as new material. */
    val rating: RecallRating? = null,
)

fun reviewEvent(itemId: String, moment: ZonedDateTime, rating: RecallRating? = null) =
    ReviewEvent(itemId, moment.toInstant().toEpochMilli(), learningDay(moment), rating)

/** One recall in the learning history. */
data class RecordedReview(
    val itemId: String,
    val atMillis: Long,
    val day: Long,
    val rating: RecallRating,
    /** False for extra practice before the due day. */
    val wasDue: Boolean,
)

interface ReviewRepository {
    /** The schedule of every item that has one. Empty when the database cannot be read. */
    val items: Flow<List<ReviewItem>>

    /**
     * Updates the schedule and the history together. Storing the same events again changes nothing, so a
     * save can be repeated when it is not known whether it succeeded.
     *
     * @throws java.io.IOException if the events cannot be stored. Nothing is stored then.
     */
    suspend fun record(events: List<ReviewEvent>)

    /**
     * Adds schedules for items that have none. An existing schedule never changes.
     *
     * @throws java.io.IOException if they cannot be stored.
     */
    suspend fun addMissing(items: List<ReviewItem>)

    /**
     * All recalls on [days], the oldest first.
     *
     * @throws java.io.IOException if the history cannot be read.
     */
    suspend fun history(days: LongRange): List<RecordedReview>
}
