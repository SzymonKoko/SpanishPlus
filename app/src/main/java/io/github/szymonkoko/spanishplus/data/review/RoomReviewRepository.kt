package io.github.szymonkoko.spanishplus.data.review

import android.content.Context
import android.database.SQLException
import androidx.room.Room
import io.github.szymonkoko.spanishplus.domain.review.RecordedReview
import io.github.szymonkoko.spanishplus.domain.review.ReviewEvent
import io.github.szymonkoko.spanishplus.domain.review.ReviewItem
import io.github.szymonkoko.spanishplus.domain.review.ReviewRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class RoomReviewRepository internal constructor(internal val database: ReviewDatabase) : ReviewRepository {

    constructor(context: Context, fileName: String = "reviews.db") : this(
        Room.databaseBuilder(context, ReviewDatabase::class.java, fileName).build(),
    )

    private val dao get() = database.reviews()

    override val items: Flow<List<ReviewItem>> = database.reviews().items()
        .map { rows -> rows.map { it.toItem() } }
        // The same as for the other learner data: unreadable means empty, not a crash.
        .catch { error -> if (error is SQLException) emit(emptyList()) else throw error }

    override suspend fun record(events: List<ReviewEvent>) = writing { dao.record(events) }

    override suspend fun addMissing(items: List<ReviewItem>) =
        writing { dao.addMissing(items.map { it.toRow() }) }

    override suspend fun history(days: LongRange): List<RecordedReview> =
        dao.history(days.first, days.last).map {
            RecordedReview(it.itemId, it.atMillis, it.day, it.rating, it.wasDue)
        }

    /** The rest of the app handles storage errors as [IOException], like those from DataStore. */
    private suspend fun writing(write: suspend () -> Unit) = try {
        write()
    } catch (error: SQLException) {
        throw IOException("Reviews cannot be stored", error)
    }
}

internal fun ReviewItemRow.toItem() = ReviewItem(
    itemId = itemId,
    introducedDay = introducedDay,
    scheduledDay = scheduledDay,
    dueDay = dueDay,
    easePercent = easePercent,
    streak = streak,
    lapses = lapses,
    lastRating = lastRating,
)

internal fun ReviewItem.toRow() = ReviewItemRow(
    itemId = itemId,
    introducedDay = introducedDay,
    scheduledDay = scheduledDay,
    dueDay = dueDay,
    easePercent = easePercent,
    streak = streak,
    lapses = lapses,
    lastRating = lastRating,
)
