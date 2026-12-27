package io.github.szymonkoko.spanishplus.domain.review

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow

internal fun day(date: String): Long = LocalDate.parse(date).toEpochDay()

/** A clock and time zone that only a test moves, such as "2026-03-10T18:00+01:00[Europe/Warsaw]". */
internal class FakeTime(text: String = "2026-03-10T18:00+01:00[Europe/Warsaw]") : TimeSource {
    var moment: ZonedDateTime = ZonedDateTime.parse(text)

    /** Moves the clock after every reading, for tests where moments must differ. */
    var ticks: Duration = Duration.ZERO

    override fun now() = moment.also { moment = it + ticks }

    fun plusDays(days: Long) {
        moment = moment.plusDays(days)
    }
}

/** Behaves like the database, which RoomReviewRepositoryTest checks on a device. */
internal class FakeReviewRepository(vararg initial: ReviewItem) : ReviewRepository {
    override val items = MutableStateFlow(initial.toList())
    val recorded = mutableListOf<RecordedReview>()

    /** Thrown by every write while it is set, like a full disk. */
    var writeError: Exception? = null

    fun item(id: String): ReviewItem? = items.value.find { it.itemId == id }

    override suspend fun record(events: List<ReviewEvent>) {
        writeError?.let { throw it }
        events.forEach { event ->
            val item = item(event.itemId) ?: introducedItem(event.itemId, event.day)
            val rating = event.rating
            if (rating == null) {
                put(item)
            } else if (recorded.none { it.itemId == event.itemId && it.atMillis == event.atMillis }) {
                recorded += RecordedReview(event.itemId, event.atMillis, event.day, rating, item.isDue(event.day))
                put(item.rated(rating, event.day))
            }
        }
    }

    override suspend fun addMissing(items: List<ReviewItem>) {
        writeError?.let { throw it }
        items.filter { item(it.itemId) == null }.forEach(::put)
    }

    override suspend fun history(days: LongRange) = recorded.filter { it.day in days }

    private fun put(item: ReviewItem) {
        items.value = items.value.filter { it.itemId != item.itemId } + item
    }
}
