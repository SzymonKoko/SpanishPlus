package io.github.szymonkoko.spanishplus.domain.motivation

/** Progress towards the daily goal, in the estimated time of what was done. */
data class GoalProgress(val seconds: Int, val goalMinutes: Int) {
    val reached: Boolean get() = seconds >= goalMinutes * 60

    /** Rounded down, so the goal never looks reached too early. */
    val minutes: Int get() = seconds / 60

    /** Rounded up. 0 only when the goal is reached. */
    val minutesLeft: Int get() = (goalMinutes * 60 - seconds + 59).coerceAtLeast(0) / 60

    val fraction: Float get() = (seconds / (goalMinutes * 60f)).coerceAtMost(1f)
}

fun goalProgress(days: List<DaySummary>, today: Long, goalMinutes: Int) =
    GoalProgress(days.find { it.day == today }?.goalSeconds ?: 0, goalMinutes)

/** A day counts for the streak and the milestones when at least one answer earned points. */
val DaySummary.isLearningDay: Boolean get() = xp > 0

/** So many days off in a row do not end a streak. A weekend without Spanish is not a failure. */
const val MAX_REST_DAYS = 2

/** Both numbers count learning days only, never the days off between them. */
data class Streak(val current: Int, val longest: Int)

fun streak(days: List<DaySummary>, today: Long): Streak {
    var length = 0
    var longest = 0
    var last: Long? = null
    learningDays(days, today).forEach { day ->
        length = if (last?.let { continues(it, day) } == true) length + 1 else 1
        longest = maxOf(longest, length)
        last = day
    }
    return Streak(current = if (last?.let { continues(it, today) } == true) length else 0, longest = longest)
}

/** Whether the learner is back after a break that was longer than [MAX_REST_DAYS]. */
fun isBackAfterBreak(days: List<DaySummary>, today: Long): Boolean =
    learningDays(days, today).lastOrNull()?.let { !continues(it, today) } ?: false

private fun continues(from: Long, to: Long) = to - from - 1 <= MAX_REST_DAYS

/**
 * Travelling can move the local day back by one at most. Later days come from a wrong clock, and one of them
 * would otherwise keep a streak alive for years.
 */
private fun learningDays(days: List<DaySummary>, today: Long): List<Long> =
    days.filter { it.isLearningDay && it.day <= today + 1 }.map { it.day }.sorted()

/** The last seven days with today at the end. Days without learning are included. */
fun lastWeek(days: List<DaySummary>, today: Long): List<DaySummary> {
    val byDay = days.associateBy { it.day }
    return (today - 6..today).map { byDay[it] ?: DaySummary(it) }
}

/** What milestones are awarded for. Each number can only grow, so an earned milestone is never taken back. */
enum class MilestoneGoal(val targets: List<Int>) {
    /** Any days, not days in a row. */
    LEARNING_DAYS(listOf(1, 7, 30, 100, 200, 365)),

    /** Different lessons. Completing a lesson again after an update does not count twice. */
    LESSONS(listOf(1, 5, 10, 25, 50, 100, 150, 200, 250)),

    /** Words and phrases recalled when they were due. */
    REVIEWS(listOf(10, 100, 500, 1_000, 5_000, 10_000)),
    LISTENING(listOf(10, 50, 200, 500)),
    PRODUCTION(listOf(10, 100, 500, 1_000)),
}

data class Milestone(val goal: MilestoneGoal, val target: Int, val done: Int) {
    val earned: Boolean get() = done >= target
}

fun milestones(days: List<DaySummary>, completedLessons: Int): List<Milestone> = MilestoneGoal.entries.flatMap { goal ->
    val done = when (goal) {
        MilestoneGoal.LEARNING_DAYS -> days.count { it.isLearningDay }
        MilestoneGoal.LESSONS -> completedLessons
        MilestoneGoal.REVIEWS -> days.sumOf { it.reviewsCorrect }
        MilestoneGoal.LISTENING -> days.sumOf { it.listeningCorrect }
        MilestoneGoal.PRODUCTION -> days.sumOf { it.productionCorrect }
    }
    goal.targets.map { Milestone(goal, it, done) }
}

/** For every goal the last earned milestone and the next one. The full list would be longer than a screen. */
fun shownMilestones(milestones: List<Milestone>): List<Milestone> = milestones.groupBy { it.goal }.values.flatMap { own ->
    listOfNotNull(own.lastOrNull { it.earned }, own.firstOrNull { !it.earned })
}

/** The one that is relatively the closest. Null when all are earned. */
fun nextMilestone(milestones: List<Milestone>): Milestone? =
    milestones.filterNot { it.earned }.maxByOrNull { it.done.toDouble() / it.target }
