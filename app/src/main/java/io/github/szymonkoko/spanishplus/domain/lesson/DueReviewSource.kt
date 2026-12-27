package io.github.szymonkoko.spanishplus.domain.lesson

/** Decides what is due for review. A session only asks for the list and never schedules anything itself. */
fun interface DueReviewSource {
    /** IDs of due words and phrases, the most urgent first. */
    suspend fun dueItemIds(): List<String>
}

/** Used until issue #5 adds a scheduler: nothing is ever due, so sessions have no review step. */
val NoDueReviews = DueReviewSource { emptyList() }
