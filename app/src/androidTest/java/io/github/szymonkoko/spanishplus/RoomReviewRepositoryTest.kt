package io.github.szymonkoko.spanishplus

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.szymonkoko.spanishplus.data.review.RoomReviewRepository
import io.github.szymonkoko.spanishplus.data.review.openReviewDatabase
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.RecordedReview
import io.github.szymonkoko.spanishplus.domain.review.ReviewEvent
import io.github.szymonkoko.spanishplus.domain.review.ReviewItem
import io.github.szymonkoko.spanishplus.domain.review.dueItems
import io.github.szymonkoko.spanishplus.domain.review.introducedItem
import io.github.szymonkoko.spanishplus.domain.review.rated
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The real database in its own file. Each [withRepository] opens it like a new app process. */
@RunWith(AndroidJUnit4::class)
class RoomReviewRepositoryTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun shown(id: String, day: Long) = ReviewEvent(id, atMillis = day * 1000, day = day)

    private fun recalled(id: String, day: Long, rating: RecallRating, atMillis: Long = day * 1000) =
        ReviewEvent(id, atMillis, day, rating)

    @Before
    @After
    fun deleteFile() {
        context.deleteDatabase(FILE)
    }

    private fun <T> withRepository(block: suspend (RoomReviewRepository) -> T): T {
        val repository = RoomReviewRepository(openReviewDatabase(context, FILE))
        return try {
            runBlocking { block(repository) }
        } finally {
            repository.database.close()
        }
    }

    private suspend fun RoomReviewRepository.stored() = items.first().associateBy { it.itemId }

    @Test
    fun schedulesAndHistorySurviveReopeningTheDatabase() {
        val history = withRepository { repository ->
            assertEquals(emptyMap<String, ReviewItem>(), repository.stored())
            repository.record(listOf(shown("word.agua", 100), shown("phrase.gracias", 100)))
            repository.record(listOf(recalled("word.agua", 100, RecallRating.HARD)))
            repository.record(listOf(recalled("word.agua", 101, RecallRating.GOOD)))
            repository.record(listOf(recalled("word.agua", 104, RecallRating.AGAIN)))
            repository.history(0L..200L)
        }
        assertEquals(
            listOf(
                RecordedReview("word.agua", 100_000, 100, RecallRating.HARD, wasDue = false),
                RecordedReview("word.agua", 101_000, 101, RecallRating.GOOD, wasDue = true),
                RecordedReview("word.agua", 104_000, 104, RecallRating.AGAIN, wasDue = true),
            ),
            history,
        )
        withRepository { repository ->
            val expected = introducedItem("word.agua", 100)
                .rated(RecallRating.HARD, 100).rated(RecallRating.GOOD, 101).rated(RecallRating.AGAIN, 104)
            assertEquals(1, expected.lapses)
            assertEquals(
                mapOf("word.agua" to expected, "phrase.gracias" to introducedItem("phrase.gracias", 100)),
                repository.stored(),
            )
            assertEquals(history, repository.history(0L..200L))
            assertEquals(history.drop(1), repository.history(101L..104L))
        }
    }

    @Test
    fun recordingTheSameEventsAgainChangesNothing() = withRepository { repository ->
        val events = listOf(shown("word.agua", 100), recalled("word.agua", 101, RecallRating.GOOD))
        repository.record(events)
        val stored = repository.stored()
        repository.record(events)
        assertEquals(stored, repository.stored())
        assertEquals(1, repository.history(0L..200L).size)
    }

    @Test
    fun aMissingScheduleNeverReplacesAStoredOne() = withRepository { repository ->
        repository.record(listOf(shown("word.agua", 100)))
        repository.addMissing(listOf(introducedItem("word.agua", 500), introducedItem("word.pan", 500)))
        assertEquals(
            mapOf("word.agua" to introducedItem("word.agua", 100), "word.pan" to introducedItem("word.pan", 500)),
            repository.stored(),
        )
    }

    @Test
    fun aFailedWriteStoresNothingAndIsReportedAsAStorageError() = withRepository { repository ->
        repository.record(listOf(shown("word.agua", 100)))
        // Fails on the second event, after the first one was already written.
        repository.database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER full BEFORE INSERT ON review_history WHEN NEW.item_id = 'word.pan' " +
                "BEGIN SELECT RAISE(ABORT, 'disk full'); END",
        )
        val events = listOf(
            recalled("word.agua", 101, RecallRating.GOOD),
            recalled("word.pan", 101, RecallRating.GOOD),
        )
        assertThrows(IOException::class.java) { runBlocking { repository.record(events) } }
        assertEquals(mapOf("word.agua" to introducedItem("word.agua", 100)), repository.stored())
        assertEquals(emptyList<RecordedReview>(), repository.history(0L..200L))

        repository.database.openHelper.writableDatabase.execSQL("DROP TRIGGER full")
        repository.record(events)
        assertEquals(2, repository.history(0L..200L).size)
    }

    @Test
    fun anUnreadableDatabaseIsEmptyForTheScheduleAndAnErrorForTheHistory() = withRepository { repository ->
        repository.record(listOf(recalled("word.agua", 101, RecallRating.GOOD)))
        repository.database.openHelper.writableDatabase.run {
            execSQL("ALTER TABLE review_item RENAME TO moved_item")
            execSQL("ALTER TABLE review_history RENAME TO moved_history")
        }
        assertEquals(emptyMap<String, ReviewItem>(), repository.stored())
        assertThrows(IOException::class.java) { runBlocking { repository.history(0L..200L) } }
        Unit
    }

    /** The names are in the learner's database, so renaming a rating or a column needs a migration. */
    @Test
    fun theStoredNamesAreStable() {
        withRepository { repository ->
            repository.record(RecallRating.entries.map { recalled("word.${it.name}", 100, it) })
        }
        val file = context.getDatabasePath(FILE).path
        SQLiteDatabase.openDatabase(file, null, SQLiteDatabase.OPEN_READONLY).use { database ->
            val query = "SELECT h.rating, i.last_rating FROM review_history h JOIN review_item i USING (item_id) " +
                "ORDER BY h.item_id"
            database.rawQuery(query, null).use { rows ->
                val names = generateSequence { if (rows.moveToNext()) rows.getString(0) to rows.getString(1) else null }
                assertEquals(listOf("AGAIN", "EASY", "GOOD", "HARD").map { it to it }, names.toList())
            }
        }
    }

    /** Far more than the catalog has. The due list must stay complete and in the same order. */
    @Test
    fun aLargeScheduleIsReadInAStableOrder() {
        val items = List(5_000) { introducedItem("word.$it", 100L + it % 50) }
        val first = withRepository { repository ->
            repository.addMissing(items)
            dueItems(repository.items.first(), 149)
        }
        assertEquals(items.count { it.dueDay <= 149 }, first.size)
        assertEquals(first, withRepository { dueItems(it.items.first(), 149) })
    }

    private companion object {
        const val FILE = "reviews-test.db"
    }
}
