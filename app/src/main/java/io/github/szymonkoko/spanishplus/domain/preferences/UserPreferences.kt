package io.github.szymonkoko.spanishplus.domain.preferences

/** Lightweight learner settings. Learning progress does not belong here. */
data class UserPreferences(
    val dailyGoalMinutes: Int = DEFAULT_DAILY_GOAL_MINUTES,
    /** Whether points, the streak, and milestones are shown. They are counted either way. */
    val showsMotivation: Boolean = true,
) {
    init {
        require(dailyGoalMinutes in DAILY_GOAL_OPTIONS) {
            "Unsupported daily goal: $dailyGoalMinutes"
        }
    }

    companion object {
        const val DEFAULT_DAILY_GOAL_MINUTES = 30
        val DAILY_GOAL_OPTIONS = listOf(5, 10, 20, 30, 45, 60)
    }
}
