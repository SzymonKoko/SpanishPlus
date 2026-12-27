package io.github.szymonkoko.spanishplus.domain.review

import io.github.szymonkoko.spanishplus.domain.review.RecallRating.AGAIN
import io.github.szymonkoko.spanishplus.domain.review.RecallRating.EASY
import io.github.szymonkoko.spanishplus.domain.review.RecallRating.GOOD
import io.github.szymonkoko.spanishplus.domain.review.RecallRating.HARD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewItemTest {
    private val today = day("2026-03-10")

    /** Due today after [interval] days. */
    private fun due(interval: Int, ease: Int = 250, streak: Int = 2, id: String = "word.agua") = ReviewItem(
        itemId = id,
        introducedDay = today - 100,
        scheduledDay = today - interval,
        dueDay = today,
        easePercent = ease,
        streak = streak,
        lastRating = GOOD,
    )

    /** The intervals when every answer is [rating] and comes exactly on the due day. */
    private fun intervals(rating: RecallRating, count: Int): List<Int> {
        var item = introducedItem("word.agua", today)
        return List(count) {
            item = item.rated(rating, item.dueDay)
            item.intervalDays
        }
    }

    @Test
    fun `a new item is due on the next day`() {
        val item = introducedItem("word.agua", today)
        assertFalse(item.isDue(today))
        assertTrue(item.isDue(today + 1))
        assertEquals(1, item.intervalDays)
        assertEquals(0, item.streak)
    }

    @Test
    fun `the intervals grow with success, and faster for easier answers`() {
        assertEquals(listOf(3, 8, 20, 50, 125, 313, 365, 365), intervals(GOOD, 8))
        assertEquals(listOf(4, 14, 51, 195), intervals(EASY, 4))
        assertEquals(listOf(1, 1, 1), intervals(HARD, 3))
    }

    @Test
    fun `each rating leads to a different next date`() {
        fun after(rating: RecallRating) = due(10).rated(rating, today)
        assertEquals(today + 1, after(AGAIN).dueDay)
        assertEquals(today + 12, after(HARD).dueDay)
        assertEquals(today + 25, after(GOOD).dueDay)
        assertEquals(today + 33, after(EASY).dueDay)
        assertEquals(listOf(230, 235, 250, 265), RecallRating.entries.map { after(it).easePercent })
        RecallRating.entries.forEach { assertEquals(it, after(it).lastRating) }
        assertEquals(3, after(GOOD).streak)
    }

    @Test
    fun `an easier answer never gives a shorter interval and success never shortens it`() {
        for (interval in 1..365) for (ease in listOf(130, 200, 250, 300)) for (late in listOf(0, 1, 5, 400)) {
            val item = due(interval, ease)
            val (hard, good, easy) = listOf(HARD, GOOD, EASY).map { item.rated(it, today + late).intervalDays }
            val name = "interval $interval, ease $ease, late $late: $hard, $good, $easy"
            assertTrue(name, hard <= good && good <= easy && hard >= interval && easy <= 365)
            if (interval < 364) assertTrue(name, good > interval && easy > good || easy == 365)
        }
    }

    @Test
    fun `forgetting a known item is a lapse and slows its later growth`() {
        val lapsed = due(20).rated(AGAIN, today)
        assertEquals(1, lapsed.lapses)
        assertEquals(0, lapsed.streak)
        assertEquals(230, lapsed.easePercent)
        assertEquals(today + 1, lapsed.dueDay)

        val again = lapsed.rated(AGAIN, today + 1)
        assertEquals("not known again yet, so it is the same lapse", 1, again.lapses)
        assertEquals(230, again.easePercent)
        assertEquals(today + 2, again.dueDay)

        val recovered = again.rated(GOOD, today + 2)
        assertEquals(2, recovered.intervalDays)
        assertEquals(1, recovered.streak)
        assertEquals(2, recovered.rated(AGAIN, today + 4).lapses)
    }

    @Test
    fun `a new item that was never recalled does not lapse`() {
        val failed = introducedItem("word.agua", today).rated(AGAIN, today)
        assertEquals(0, failed.lapses)
        assertEquals(250, failed.easePercent)
        assertEquals(today + 1, failed.dueDay)
    }

    @Test
    fun `the ease stays within its limits`() {
        assertEquals(130, due(5, ease = 135).rated(AGAIN, today).easePercent)
        assertEquals(130, due(5, ease = 135).rated(HARD, today).easePercent)
        assertEquals(300, due(5, ease = 295).rated(EASY, today).easePercent)
    }

    @Test
    fun `a late success counts partly, up to a limit`() {
        assertEquals(25, due(10).rated(GOOD, today).intervalDays)
        assertEquals("10 days and half of 6", 33, due(10).rated(GOOD, today + 6).intervalDays)
        assertEquals("at most twice the interval", 50, due(10).rated(GOOD, today + 20).intervalDays)
        assertEquals(50, due(10).rated(GOOD, today + 3000).intervalDays)
        assertEquals("a late failure is an ordinary one", 1, due(10).rated(AGAIN, today + 30).intervalDays)
    }

    @Test
    fun `practice on the day of the lesson does not postpone the first review`() {
        val item = introducedItem("word.agua", today)
        listOf(HARD, GOOD).forEach { rating ->
            assertEquals(item.copy(lastRating = rating), item.rated(rating, today).copy(lastRating = rating))
        }
        val known = item.rated(EASY, today)
        assertEquals("easy at once: probably known before", today + 4, known.dueDay)
        assertEquals("only the first answer has this effect", known, known.rated(EASY, today))
    }

    @Test
    fun `an early success counts only the days that passed`() {
        val item = due(10)
        assertEquals("2 days prove 5, less than what is left", item, item.rated(GOOD, today - 8))
        assertEquals("8 days prove 20", today - 2 + 20, item.rated(GOOD, today - 2).dueDay)
        val repeated = item.rated(GOOD, today - 2)
        assertEquals("a second time on the same day gains nothing", repeated, repeated.rated(GOOD, today - 2))
    }

    @Test
    fun `an early failure brings the item back tomorrow`() {
        val failed = due(10).rated(AGAIN, today - 5)
        assertEquals(today - 4, failed.dueDay)
        assertEquals(1, failed.lapses)
    }

    @Test
    fun `the most overdue items for their interval come first`() {
        val items = listOf(
            due(30, id = "word.long").copy(scheduledDay = today - 33, dueDay = today - 3),
            due(3, id = "word.short").copy(scheduledDay = today - 6, dueDay = today - 3),
            due(5, id = "word.today"),
            due(5, id = "word.difficult").copy(lapses = 2),
            due(5, id = "word.also-today"),
            introducedItem("word.new", today),
        )
        val expected = listOf("word.short", "word.long", "word.difficult", "word.also-today", "word.today")
        assertEquals(expected, dueItems(items, today).map { it.itemId })
        assertEquals("the order does not depend on the input", expected, dueItems(items.reversed(), today).map { it.itemId })
    }

    @Test
    fun `an overdue item stays due until it is reviewed`() {
        val item = introducedItem("word.agua", today)
        assertTrue((1L..500L).all { item.isDue(today + it) })
        assertEquals(499, item.daysOverdue(today + 500))
    }

    @Test
    fun `an item scheduled with a wrong clock in the future is due and keeps its interval`() {
        val future = due(10).copy(scheduledDay = today + 1000, dueDay = today + 1010)
        assertTrue(future.isDue(today))
        assertEquals(today + 25, future.rated(GOOD, today).dueDay)
        assertFalse("one day ahead can come from travelling", due(10).copy(scheduledDay = today + 1, dueDay = today + 11).isDue(today))
    }
}
