package io.github.szymonkoko.spanishplus.domain.placement

import kotlinx.serialization.Serializable

/**
 * The learner's own placement data. It refers to content by ID and never copies it, so results are
 * recalculated against the bundled catalog and IDs that no longer exist are ignored.
 */
@Serializable
data class PlacementState(
    /** Exercise ID to whether the answer was correct. Empty when the assessment was never completed. */
    val answers: Map<String, Boolean> = emptyMap(),
    /** The lesson the learner agreed to start from. Null until onboarding is finished. */
    val startLessonId: String? = null,
    /** Lessons the learner chose to pass over, in addition to those before the start. */
    val skippedLessonIds: Set<String> = emptySet(),
    /**
     * Whether [answers] come from the test that adapts to the learner. Before it there was one fixed test about
     * every lesson, and its answers are still read the old way.
     */
    val adaptive: Boolean = false,
)
