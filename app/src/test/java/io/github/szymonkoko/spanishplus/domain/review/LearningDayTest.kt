package io.github.szymonkoko.spanishplus.domain.review

import java.time.ZoneId
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningDayTest {
    private fun today(moment: String) = FakeTime(moment).today()

    @Test
    fun `the day changes at 4 in the morning and not at midnight`() {
        val evening = today("2026-03-10T23:55+01:00[Europe/Warsaw]")
        assertEquals(day("2026-03-10"), evening)
        assertEquals(evening, today("2026-03-11T00:10+01:00[Europe/Warsaw]"))
        assertEquals(evening, today("2026-03-11T03:59+01:00[Europe/Warsaw]"))
        assertEquals(evening + 1, today("2026-03-11T04:00+01:00[Europe/Warsaw]"))
    }

    @Test
    fun `an item learned before midnight is not due right after it`() {
        val item = introducedItem("word.agua", today("2026-03-10T23:55+01:00[Europe/Warsaw]"))
        assertFalse(item.isDue(today("2026-03-11T00:10+01:00[Europe/Warsaw]")))
        assertTrue(item.isDue(today("2026-03-11T07:00+01:00[Europe/Warsaw]")))
    }

    @Test
    fun `clock changes, months, and leap years do not add or lose a day`() {
        assertEquals(1, today("2026-03-29T12:00+02:00[Europe/Warsaw]") - today("2026-03-28T12:00+01:00[Europe/Warsaw]"))
        assertEquals(day("2026-03-28"), today("2026-03-29T03:30+02:00[Europe/Warsaw]"))
        assertEquals(1, today("2026-10-25T12:00+01:00[Europe/Warsaw]") - today("2026-10-24T12:00+02:00[Europe/Warsaw]"))
        assertEquals(1, today("2027-01-01T12:00+01:00[Europe/Warsaw]") - today("2026-12-31T12:00+01:00[Europe/Warsaw]"))
        assertEquals(2, today("2028-03-01T12:00+01:00[Europe/Warsaw]") - today("2028-02-28T12:00+01:00[Europe/Warsaw]"))
    }

    @Test
    fun `a due day is the local day wherever the learner is`() {
        // Learned in Warsaw in the evening, so it is due on 11 March.
        val item = introducedItem("word.agua", today("2026-03-10T20:00+01:00[Europe/Warsaw]"))
        // Eight hours later it is already morning in Tokyo, but still the same evening in New York.
        assertTrue(item.isDue(today("2026-03-11T12:00+09:00[Asia/Tokyo]")))
        assertFalse(item.isDue(today("2026-03-10T23:00-04:00[America/New_York]")))
        assertTrue(item.isDue(today("2026-03-11T08:00-04:00[America/New_York]")))
    }

    @Test
    fun `crossing the date line back does not make everything due or break an answer`() {
        // Learned on 11 March in Auckland. In Honolulu it is still 10 March at the same moment.
        val item = introducedItem("word.agua", today("2026-03-11T10:00+13:00[Pacific/Auckland]"))
        val honolulu = today("2026-03-10T11:00-10:00[Pacific/Honolulu]")
        assertEquals(day("2026-03-10"), honolulu)
        assertFalse(item.isDue(honolulu))
        assertEquals(item.dueDay, item.rated(RecallRating.GOOD, honolulu).dueDay)
        assertEquals(honolulu + 1, item.rated(RecallRating.AGAIN, honolulu).dueDay)
    }

    @Test
    fun `an event keeps the day on which it happened`() {
        val time = FakeTime("2026-03-11T01:00+01:00[Europe/Warsaw]")
        val event = reviewEvent("word.agua", time.now(), RecallRating.GOOD)
        assertEquals(day("2026-03-10"), event.day)
        assertEquals(time.now().toInstant().toEpochMilli(), event.atMillis)
    }

    @Test
    fun `the device clock follows a change of the time zone`() {
        val before = TimeZone.getDefault()
        try {
            listOf("Asia/Tokyo", "America/New_York").forEach { zone ->
                TimeZone.setDefault(TimeZone.getTimeZone(zone))
                assertEquals(ZoneId.of(zone), DeviceTime.now().zone)
            }
        } finally {
            TimeZone.setDefault(before)
        }
    }
}
