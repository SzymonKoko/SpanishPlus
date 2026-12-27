package io.github.szymonkoko.spanishplus.domain.review

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How well the learner recalled a word or phrase. The database stores the names, so they must not change. */
@Serializable
enum class RecallRating {
    @SerialName("again") AGAIN,
    @SerialName("hard") HARD,
    @SerialName("good") GOOD,
    @SerialName("easy") EASY,
}

/**
 * The schedule of one word or phrase, by its stable content ID. Days are numbers as in [learningDay].
 * The rules are in docs/REVIEWS.md.
 */
data class ReviewItem(
    val itemId: String,
    val introducedDay: Long,
    /** When [dueDay] was set. The distance between them is the current interval. */
    val scheduledDay: Long,
    val dueDay: Long,
    /** The growth of the interval after a good answer, in percent. */
    val easePercent: Int = SchedulerConfig.DEFAULT.startEasePercent,
    /** Successful recalls since the last failure that moved the due day. 0 means new or forgotten. */
    val streak: Int = 0,
    /** How many times the item was forgotten after it had been recalled. */
    val lapses: Int = 0,
    /** Null until the first recall. */
    val lastRating: RecallRating? = null,
) {
    val intervalDays: Int get() = (dueDay - scheduledDay).coerceIn(1, Int.MAX_VALUE.toLong()).toInt()

    /**
     * Travelling can move the local day back by one at most. A schedule made later than that comes from a
     * wrong clock. The item is then due, because otherwise it could disappear for years.
     */
    fun isDue(day: Long): Boolean = day >= dueDay || scheduledDay > day + 1

    fun daysOverdue(day: Long): Long = max(0, day - dueDay)
}

/** The numbers of the scheduler. They are a starting point, not a measured or universal optimum. */
data class SchedulerConfig(
    val startEasePercent: Int = 250,
    val minEasePercent: Int = 130,
    val maxEasePercent: Int = 300,
    val lapseEaseChange: Int = -20,
    val hardEaseChange: Int = -15,
    val easyEaseChange: Int = 15,
    val hardGrowthPercent: Int = 120,
    /** Multiplies the ease for an easy answer. */
    val easyBonusPercent: Int = 130,
    /** The first answer about an item, when it was easy: the learner probably knew it before. */
    val firstEasyDays: Int = 4,
    val maxIntervalDays: Int = 365,
) {
    companion object {
        val DEFAULT = SchedulerConfig()
    }
}

/** An item that was just shown. It is due on the next day. */
fun introducedItem(itemId: String, day: Long) =
    ReviewItem(itemId, introducedDay = day, scheduledDay = day, dueDay = day + 1)

/** The schedule after a recall on [day]. Deterministic: it depends only on the arguments. */
fun ReviewItem.rated(
    rating: RecallRating,
    day: Long,
    config: SchedulerConfig = SchedulerConfig.DEFAULT,
): ReviewItem = when {
    rating == RecallRating.AGAIN -> forgotten(day, config)
    isDue(day) -> recalledWhenDue(rating, day, config)
    else -> recalledEarly(rating, day, config)
}.copy(lastRating = rating)

private fun ReviewItem.forgotten(day: Long, config: SchedulerConfig): ReviewItem {
    val lapsed = streak > 0
    return copy(
        scheduledDay = day,
        dueDay = day + 1,
        easePercent = if (lapsed) config.ease(easePercent + config.lapseEaseChange) else easePercent,
        streak = 0,
        lapses = if (lapsed) lapses + 1 else lapses,
    )
}

private fun ReviewItem.recalledWhenDue(rating: RecallRating, day: Long, config: SchedulerConfig): ReviewItem {
    // A late success proves more than the planned interval. Only a part counts, because one lucky
    // answer after a long break should not send the item away for months.
    val remembered = intervalDays + min(daysOverdue(day), 2L * intervalDays) / 2.0
    val good = max(intervalDays + 1, grown(remembered, RecallRating.GOOD, config))
    val days = when (rating) {
        RecallRating.HARD -> max(intervalDays, grown(remembered, RecallRating.HARD, config))
        RecallRating.EASY -> max(good + 1, grown(remembered, RecallRating.EASY, config))
        else -> good
    }
    val easeChange = when (rating) {
        RecallRating.HARD -> config.hardEaseChange
        RecallRating.EASY -> config.easyEaseChange
        else -> 0
    }
    return copy(
        scheduledDay = day,
        dueDay = day + min(days, config.maxIntervalDays),
        easePercent = config.ease(easePercent + easeChange),
        streak = streak + 1,
    )
}

/** Only the days that really passed count, so repeating an item many times on one day gains nothing. */
private fun ReviewItem.recalledEarly(rating: RecallRating, day: Long, config: SchedulerConfig): ReviewItem {
    val remembered = max(0, day - scheduledDay).toDouble()
    val knownBefore = lastRating == null && rating == RecallRating.EASY
    val days = max(grown(remembered, rating, config), if (knownBefore) config.firstEasyDays else 0)
    val newDueDay = day + min(days, config.maxIntervalDays)
    if (newDueDay <= dueDay) return this
    return copy(scheduledDay = day, dueDay = newDueDay, streak = streak + 1)
}

private fun ReviewItem.grown(days: Double, rating: RecallRating, config: SchedulerConfig): Int {
    val percent = when (rating) {
        RecallRating.HARD -> config.hardGrowthPercent
        RecallRating.EASY -> easePercent * config.easyBonusPercent / 100
        else -> easePercent
    }
    return (days * percent / 100).roundToInt()
}

private fun SchedulerConfig.ease(percent: Int) = percent.coerceIn(minEasePercent, maxEasePercent)

/**
 * The items due on [day], the most urgent first: those that waited longest compared with their interval,
 * because they are the most likely to be forgotten. With little time the learner does the beginning.
 */
fun dueItems(items: Collection<ReviewItem>, day: Long): List<ReviewItem> = items
    .filter { it.isDue(day) }
    .sortedWith(
        compareByDescending<ReviewItem> { (day - it.scheduledDay).toDouble() / it.intervalDays }
            .thenByDescending { it.lapses }
            // A stable order for equal items, also after a restart.
            .thenBy { it.itemId },
    )
