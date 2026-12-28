package io.github.szymonkoko.spanishplus

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.szymonkoko.spanishplus.data.review.ReviewDatabase
import io.github.szymonkoko.spanishplus.data.review.RoomLearningLogRepository
import io.github.szymonkoko.spanishplus.data.review.RoomReviewRepository
import io.github.szymonkoko.spanishplus.data.review.openReviewDatabase
import io.github.szymonkoko.spanishplus.domain.motivation.DaySummary
import io.github.szymonkoko.spanishplus.domain.motivation.LearningKind
import io.github.szymonkoko.spanishplus.domain.motivation.LearningRecord
import io.github.szymonkoko.spanishplus.domain.motivation.Streak
import io.github.szymonkoko.spanishplus.domain.motivation.streak
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.ReviewEvent
import io.github.szymonkoko.spanishplus.domain.review.ReviewItem
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The real database in its own file. */
@RunWith(AndroidJUnit4::class)
class RoomLearningLogRepositoryTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    @After
    fun deleteFile() {
        context.deleteDatabase(FILE)
    }

    private fun <T> withDatabase(block: suspend (ReviewDatabase) -> T): T {
        val database = openReviewDatabase(context, FILE)
        return try {
            runBlocking { block(database) }
        } finally {
            database.close()
        }
    }

    private fun <T> withLog(block: suspend (RoomLearningLogRepository) -> T): T =
        withDatabase { block(RoomLearningLogRepository(it)) }

    private fun record(
        id: String,
        atMillis: Long,
        kind: LearningKind = LearningKind.PRODUCTION,
        correct: Boolean = true,
        repeated: Boolean = false,
        day: Long = 100,
    ) = LearningRecord(id, atMillis, day, kind, correct, repeated, seconds = 20)

    @Test
    fun everyDayIsSummedUpAndSurvivesReopeningTheDatabase() {
        val expected = listOf(
            DaySummary(
                day = 100, goalSeconds = 80, xp = 15, newItems = 1, practice = 3, practiceCorrect = 2,
                listeningCorrect = 1, productionCorrect = 1,
            ),
            DaySummary(day = 101, goalSeconds = 20, xp = 10, practice = 1, practiceCorrect = 1, productionCorrect = 1),
        )
        withLog { log ->
            log.record(
                listOf(
                    record("word.agua", 1, LearningKind.NEW_ITEM),
                    record("exercise.a", 2),
                    record("exercise.b", 3, LearningKind.LISTENING),
                    record("exercise.c", 4, correct = false),
                    record("exercise.c", 5, repeated = true),
                    // Neither a second round on the same day nor material shown again is worth anything.
                    record("exercise.a", 6),
                    record("word.agua", 7, LearningKind.NEW_ITEM, day = 101),
                    record("exercise.a", 8, day = 101),
                ),
            )
            assertEquals(expected, log.days.first())
        }
        assertEquals(expected, withLog { it.days.first() })
    }

    @Test
    fun recallsOfDueItemsAreCountedAsReviews() = withDatabase { database ->
        val reviews = RoomReviewRepository(database)
        val log = RoomLearningLogRepository(database)
        reviews.addMissing(listOf(ReviewItem("word.agua", 90, 90, 95), ReviewItem("word.pan", 90, 90, 95)))
        val ratings = mapOf("word.agua" to RecallRating.GOOD, "word.pan" to RecallRating.AGAIN, "word.hoy" to RecallRating.EASY)
        ratings.entries.forEachIndexed { index, (id, rating) ->
            reviews.record(listOf(ReviewEvent(id, index.toLong(), 100, rating)))
            log.record(listOf(record(id, index.toLong(), LearningKind.RECALL, correct = rating != RecallRating.AGAIN)))
        }
        assertEquals(
            listOf(
                DaySummary(
                    100, goalSeconds = 40, xp = 10, reviews = 2, reviewsCorrect = 1, practice = 1, practiceCorrect = 1,
                ),
            ),
            log.days.first(),
        )
    }

    @Test
    fun aRepeatedOrFailedSaveNeverAwardsTwice() = withDatabase { database ->
        val log = RoomLearningLogRepository(database)
        val records = listOf(record("exercise.a", 1), record("exercise.b", 2))
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER full BEFORE INSERT ON learning_log WHEN NEW.content_id = 'exercise.b' " +
                "BEGIN SELECT RAISE(ABORT, 'disk full'); END",
        )
        assertThrows(IOException::class.java) { runBlocking { log.record(records) } }
        assertEquals("nothing is stored in part", emptyList<DaySummary>(), log.days.first())
        database.openHelper.writableDatabase.execSQL("DROP TRIGGER full")
        repeat(2) { log.record(records) }
        assertEquals(20, log.days.first().single().xp)
    }

    /** The names are in the learner's database, so renaming one needs a migration. */
    @Test
    fun theStoredNamesAreStable() = withDatabase { database ->
        RoomLearningLogRepository(database)
            .record(LearningKind.entries.mapIndexed { index, kind -> record("item.$index", index.toLong(), kind) })
        database.openHelper.readableDatabase.query("SELECT kind FROM learning_log ORDER BY at_millis").use { rows ->
            val names = generateSequence { if (rows.moveToNext()) rows.getString(0) else null }.toList()
            assertEquals(
                listOf("NEW_ITEM", "NEW_NOTE", "RECALL", "LISTENING", "PRODUCTION", "UNDERSTANDING", "RECOGNITION"),
                names,
            )
        }
    }

    /** Several years of daily learning. Only one short row per day leaves the database. */
    @Test
    fun aLongHistoryIsSummedUpByDay() = withDatabase { database ->
        database.openHelper.writableDatabase.execSQL(
            "WITH RECURSIVE n(i) AS (SELECT 0 UNION ALL SELECT i + 1 FROM n WHERE i < 99999) " +
                "INSERT INTO learning_log SELECT 'exercise.' || (i % 100), i, i / 100, 'PRODUCTION', 1, 1, 20, 10 FROM n",
        )
        val days = RoomLearningLogRepository(database).days.first()
        assertEquals(1_000, days.size)
        assertEquals(1_000_000, days.sumOf { it.xp })
    }

    /** Version 1 exactly as it was released. Room checks the migrated tables when it opens them. */
    @Test
    fun recallsFromVersionOneKeepTheirScheduleAndCountOnTheirRealDays() {
        val file = context.getDatabasePath(FILE)
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            VERSION_1.forEach(old::execSQL)
            old.execSQL("INSERT INTO review_item VALUES ('word.agua', 90, 101, 109, 250, 2, 0, 'GOOD')")
            listOf(
                "'word.agua', 1, 100, 'GOOD', 1",
                "'word.agua', 2, 100, 'EASY', 0",
                "'word.pan', 3, 100, 'AGAIN', 1",
                "'word.pan', 4, 100, 'GOOD', 0",
                "'word.agua', 5, 101, 'HARD', 0",
            ).forEach { old.execSQL("INSERT INTO review_history VALUES ($it)") }
            old.version = 1
        }
        withDatabase { database ->
            assertEquals(
                listOf(
                    DaySummary(100, goalSeconds = 30, xp = 5, reviews = 2, reviewsCorrect = 1),
                    DaySummary(101, goalSeconds = 15, xp = 5, practice = 1, practiceCorrect = 1),
                ),
                RoomLearningLogRepository(database).days.first(),
            )
            val reviews = RoomReviewRepository(database)
            assertEquals(5, reviews.history(0L..200L).size)
            assertEquals(ReviewItem("word.agua", 90, 101, 109, 250, 2, 0, RecallRating.GOOD), reviews.items.first().single())
        }
    }

    /**
     * Version 2 exactly as it is on the phones of learners, with 300 days of learning. Room refuses to open it
     * when the tables have changed without a new version and a migration.
     */
    @Test
    fun thousandsOfReviewsAndTheStreakFromTheReleasedVersionStay() {
        val file = context.getDatabasePath(FILE)
        file.parentFile!!.mkdirs()
        val numbers = "WITH RECURSIVE n(i) AS (SELECT 0 UNION ALL SELECT i + 1 FROM n WHERE i < 29999)"
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            VERSION_2.forEach(old::execSQL)
            old.execSQL("INSERT INTO review_item VALUES ('word.agua', 90, 380, 400, 265, 4, 1, 'EASY')")
            old.execSQL("$numbers INSERT INTO review_history SELECT 'word.' || (i % 100), i, 100 + i / 100, 'GOOD', 1 FROM n")
            old.execSQL("$numbers INSERT INTO learning_log SELECT 'word.' || (i % 100), i, 100 + i / 100, 'RECALL', 1, 1, 15, 5 FROM n")
            old.version = 2
        }
        withDatabase { database ->
            val reviews = RoomReviewRepository(database)
            assertEquals(ReviewItem("word.agua", 90, 380, 400, 265, 4, 1, RecallRating.EASY), reviews.items.first().single())
            assertEquals(30_000, reviews.history(100L..399L).size)
            val days = RoomLearningLogRepository(database).days.first()
            assertEquals(List(300) { DaySummary(100L + it, goalSeconds = 1_500, xp = 500, reviews = 100, reviewsCorrect = 100) }, days)
            assertEquals(Streak(current = 300, longest = 300), streak(days, today = 400))
        }
    }

    private companion object {
        const val FILE = "learning-log-test.db"

        /** From app/schemas, version 1. */
        val VERSION_1 = listOf(
            "CREATE TABLE `review_item` (`item_id` TEXT NOT NULL, `introduced_day` INTEGER NOT NULL, " +
                "`scheduled_day` INTEGER NOT NULL, `due_day` INTEGER NOT NULL, `ease_percent` INTEGER NOT NULL, " +
                "`streak` INTEGER NOT NULL, `lapses` INTEGER NOT NULL, `last_rating` TEXT, PRIMARY KEY(`item_id`))",
            "CREATE TABLE `review_history` (`item_id` TEXT NOT NULL, `at_millis` INTEGER NOT NULL, " +
                "`day` INTEGER NOT NULL, `rating` TEXT NOT NULL, `was_due` INTEGER NOT NULL, " +
                "PRIMARY KEY(`item_id`, `at_millis`))",
            "CREATE INDEX `index_review_history_day` ON `review_history` (`day`)",
        )

        /** From app/schemas, version 2. */
        val VERSION_2 = VERSION_1 + listOf(
            "CREATE TABLE `learning_log` (`content_id` TEXT NOT NULL, `at_millis` INTEGER NOT NULL, " +
                "`day` INTEGER NOT NULL, `kind` TEXT NOT NULL, `correct` INTEGER NOT NULL, " +
                "`first_attempt` INTEGER NOT NULL, `goal_seconds` INTEGER NOT NULL, `xp` INTEGER NOT NULL, " +
                "PRIMARY KEY(`content_id`, `at_millis`))",
            "CREATE INDEX `index_learning_log_day` ON `learning_log` (`day`)",
            "CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)",
            "INSERT INTO room_master_table VALUES (42, '6af28feace793fc70595db75290f1c3a')",
        )
    }
}
