package io.github.szymonkoko.spanishplus

import androidx.test.platform.app.InstrumentationRegistry
import io.github.szymonkoko.spanishplus.data.review.RoomReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.RecordedReview
import io.github.szymonkoko.spanishplus.domain.review.ReviewItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource

/** Starts with only the [initial] schedules and no history. Give it a lower order than the Compose rule. */
class ReviewStateRule(private val initial: List<ReviewItem> = emptyList()) : ExternalResource() {
    private val repository by lazy {
        val context = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        (context as SpanishPlusApplication).reviewRepository as RoomReviewRepository
    }

    override fun before() {
        allowWrites(true)
        repository.database.clearAllTables()
        runBlocking { repository.addMissing(initial) }
    }

    override fun after() = allowWrites(true)

    /** Without it every write fails in the database itself, as on a full disk. */
    fun allowWrites(allowed: Boolean) =
        repository.database.openHelper.writableDatabase.execSQL("PRAGMA query_only = ${if (allowed) 0 else 1}")

    fun stored(): Map<String, ReviewItem> = runBlocking { repository.items.first().associateBy { it.itemId } }

    fun history(): List<RecordedReview> = runBlocking { repository.history(0..Long.MAX_VALUE) }
}
