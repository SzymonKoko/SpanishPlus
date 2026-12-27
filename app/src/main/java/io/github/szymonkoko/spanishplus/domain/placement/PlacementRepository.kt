package io.github.szymonkoko.spanishplus.domain.placement

import kotlinx.coroutines.flow.Flow

interface PlacementRepository {
    val state: Flow<PlacementState>

    /** Replaces the answers of an earlier attempt. The chosen start and skipped lessons stay as they are. */
    suspend fun saveAnswers(answers: Map<String, Boolean>)

    /** Sets the starting point, which also finishes onboarding. The lesson stops being skipped. */
    suspend fun startFrom(lessonId: String)

    suspend fun setLessonSkipped(lessonId: String, skipped: Boolean)
}
