package io.github.szymonkoko.spanishplus.domain.review

import java.time.ZonedDateTime

/** The current moment. Read again every time, because the learner can travel to another time zone. */
fun interface TimeSource {
    fun now(): ZonedDateTime
}

val DeviceTime = TimeSource { ZonedDateTime.now() }

/** A session that runs past midnight still belongs to the evening on which it started. */
const val DAY_START_HOUR = 4L

/**
 * The learner's local calendar day as a number ([java.time.LocalDate.toEpochDay]). Due dates are such days
 * and not moments, so a review planned for tomorrow is due tomorrow in whatever time zone the learner is then.
 */
fun TimeSource.today(): Long = learningDay(now())

fun learningDay(moment: ZonedDateTime): Long =
    moment.toLocalDateTime().minusHours(DAY_START_HOUR).toLocalDate().toEpochDay()
