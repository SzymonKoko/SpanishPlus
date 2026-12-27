package io.github.szymonkoko.spanishplus.data.review

import android.content.Context
import android.database.SQLException
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.ReviewEvent
import io.github.szymonkoko.spanishplus.domain.review.introducedItem
import io.github.szymonkoko.spanishplus.domain.review.rated
import java.io.IOException
import kotlinx.coroutines.flow.Flow

/** The current schedule of one word or phrase. */
@Entity(tableName = "review_item")
internal data class ReviewItemRow(
    @PrimaryKey @ColumnInfo("item_id") val itemId: String,
    @ColumnInfo("introduced_day") val introducedDay: Long,
    @ColumnInfo("scheduled_day") val scheduledDay: Long,
    @ColumnInfo("due_day") val dueDay: Long,
    @ColumnInfo("ease_percent") val easePercent: Int,
    val streak: Int,
    val lapses: Int,
    @ColumnInfo("last_rating") val lastRating: RecallRating?,
)

/** One recall. Rows are only added, never changed. */
@Entity(tableName = "review_history", primaryKeys = ["item_id", "at_millis"], indices = [Index("day")])
internal data class ReviewHistoryRow(
    @ColumnInfo("item_id") val itemId: String,
    @ColumnInfo("at_millis") val atMillis: Long,
    val day: Long,
    val rating: RecallRating,
    @ColumnInfo("was_due") val wasDue: Boolean,
)

@Dao
internal abstract class ReviewDao {
    @Query("SELECT * FROM review_item")
    abstract fun items(): Flow<List<ReviewItemRow>>

    @Query("SELECT * FROM review_item WHERE item_id = :itemId")
    abstract suspend fun item(itemId: String): ReviewItemRow?

    @Query("SELECT * FROM review_history WHERE day BETWEEN :first AND :last ORDER BY at_millis, item_id")
    abstract suspend fun history(first: Long, last: Long): List<ReviewHistoryRow>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun addMissing(items: List<ReviewItemRow>)

    @Upsert
    abstract suspend fun put(item: ReviewItemRow)

    /** Returns -1 when the recall is already stored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun addToHistory(review: ReviewHistoryRow): Long

    @Transaction
    open suspend fun record(events: List<ReviewEvent>) = events.forEach { event ->
        val introduced = introducedItem(event.itemId, event.day)
        val rating = event.rating
        if (rating == null) {
            addMissing(listOf(introduced.toRow()))
        } else {
            val item = item(event.itemId)?.toItem() ?: introduced
            val review = ReviewHistoryRow(
                itemId = event.itemId,
                atMillis = event.atMillis,
                day = event.day,
                rating = rating,
                wasDue = item.isDue(event.day),
            )
            if (addToHistory(review) != -1L) put(item.rated(rating, event.day).toRow())
        }
    }
}

@Database(entities = [ReviewItemRow::class, ReviewHistoryRow::class, LearningLogRow::class], version = 2)
internal abstract class ReviewDatabase : RoomDatabase() {
    abstract fun reviews(): ReviewDao

    abstract fun learningLog(): LearningLogDao
}

internal fun openReviewDatabase(context: Context, fileName: String = "reviews.db"): ReviewDatabase =
    Room.databaseBuilder(context, ReviewDatabase::class.java, fileName).addMigrations(MIGRATION_1_2).build()

/** The rest of the app handles storage errors as [IOException], like those from DataStore. */
internal suspend fun <T> storageErrors(message: String, access: suspend () -> T): T = try {
    access()
} catch (error: SQLException) {
    throw IOException(message, error)
}
