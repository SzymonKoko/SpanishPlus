package io.github.szymonkoko.spanishplus.domain.lesson

import kotlinx.coroutines.flow.Flow

interface LessonProgressRepository {
    val progress: Flow<LessonProgress>

    /** Adds [new] to the stored progress in one write. Saving the same thing twice changes nothing. */
    suspend fun add(new: LessonProgress)
}
