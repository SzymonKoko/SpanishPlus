package io.github.szymonkoko.spanishplus.data.review

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.szymonkoko.spanishplus.domain.motivation.DaySummary
import io.github.szymonkoko.spanishplus.domain.motivation.EarlierRecord
import io.github.szymonkoko.spanishplus.domain.motivation.LearningKind
import io.github.szymonkoko.spanishplus.domain.motivation.LearningRecord
import io.github.szymonkoko.spanishplus.domain.motivation.award
import kotlinx.coroutines.flow.Flow

/** One thing the learner did and what it was worth then. Rows are only added, never changed. */
@Entity(tableName = "learning_log", primaryKeys = ["content_id", "at_millis"], indices = [Index("day")])
internal data class LearningLogRow(
    @ColumnInfo("content_id") val contentId: String,
    @ColumnInfo("at_millis") val atMillis: Long,
    val day: Long,
    val kind: LearningKind,
    val correct: Boolean,
    @ColumnInfo("first_attempt") val firstAttempt: Boolean,
    @ColumnInfo("goal_seconds") val goalSeconds: Int,
    val xp: Int,
)

@Dao
internal abstract class LearningLogDao {
    /** The review history knows whether a recall was due. It has the same item and moment. */
    @Query(
        """
        SELECT l.day AS day,
            SUM(l.goal_seconds) AS goalSeconds,
            SUM(l.xp) AS xp,
            SUM(l.kind = 'NEW_ITEM' AND l.first_attempt) AS newItems,
            SUM(r.was_due IS 1 AND l.first_attempt) AS reviews,
            SUM(r.was_due IS 1 AND l.first_attempt AND l.correct) AS reviewsCorrect,
            SUM(r.was_due IS NOT 1 AND l.first_attempt AND l.kind NOT IN ('NEW_ITEM', 'NEW_NOTE')) AS practice,
            SUM(r.was_due IS NOT 1 AND l.first_attempt AND l.kind NOT IN ('NEW_ITEM', 'NEW_NOTE') AND l.correct)
                AS practiceCorrect,
            SUM(l.kind = 'LISTENING' AND l.first_attempt AND l.correct) AS listeningCorrect,
            SUM(l.kind = 'PRODUCTION' AND l.first_attempt AND l.correct) AS productionCorrect
        FROM learning_log l
        LEFT JOIN review_history r ON r.item_id = l.content_id AND r.at_millis = l.at_millis
        GROUP BY l.day ORDER BY l.day
        """,
    )
    abstract fun days(): Flow<List<DaySummary>>

    @Query("SELECT kind, day, goal_seconds AS goalSeconds FROM learning_log WHERE content_id = :contentId")
    abstract suspend fun earlier(contentId: String): List<EarlierRecord>

    /** Does nothing when the record is already stored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun add(row: LearningLogRow)

    @Transaction
    open suspend fun record(records: List<LearningRecord>) = records.forEach { record ->
        val award = award(record, earlier(record.contentId))
        add(
            LearningLogRow(
                contentId = record.contentId,
                atMillis = record.atMillis,
                day = record.day,
                kind = record.kind,
                correct = record.correct,
                firstAttempt = award.first,
                goalSeconds = award.goalSeconds,
                xp = award.xp,
            ),
        )
    }
}

/**
 * Adds the learning log. Recalls stored before it have real dates, so they are copied and count like new ones.
 * The numbers are written here as they were in this version, because a migration must not change later.
 */
internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `learning_log` (`content_id` TEXT NOT NULL, `at_millis` INTEGER NOT NULL, " +
                "`day` INTEGER NOT NULL, `kind` TEXT NOT NULL, `correct` INTEGER NOT NULL, " +
                "`first_attempt` INTEGER NOT NULL, `goal_seconds` INTEGER NOT NULL, `xp` INTEGER NOT NULL, " +
                "PRIMARY KEY(`content_id`, `at_millis`))",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_log_day` ON `learning_log` (`day`)")
        val sameDayBefore = "SELECT 1 FROM review_history e WHERE e.item_id = r.item_id AND e.day = r.day " +
            "AND e.at_millis < r.at_millis"
        db.execSQL(
            "INSERT INTO learning_log (content_id, at_millis, day, kind, correct, first_attempt, goal_seconds, xp) " +
                "SELECT r.item_id, r.at_millis, r.day, 'RECALL', r.rating != 'AGAIN', NOT EXISTS ($sameDayBefore), " +
                "CASE WHEN r.rating != 'AGAIN' AND NOT EXISTS ($sameDayBefore AND e.rating != 'AGAIN') THEN 15 ELSE 0 END, " +
                "CASE WHEN r.rating != 'AGAIN' AND NOT EXISTS ($sameDayBefore) THEN 5 ELSE 0 END " +
                "FROM review_history r",
        )
    }
}
