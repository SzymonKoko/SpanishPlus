package io.github.szymonkoko.spanishplus.data.review

import android.database.SQLException
import io.github.szymonkoko.spanishplus.domain.motivation.DaySummary
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.motivation.LearningRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

/** Shares the database with the reviews, because the statistics need both. */
class RoomLearningLogRepository internal constructor(private val database: ReviewDatabase) : LearningLogRepository {

    override val days: Flow<List<DaySummary>> = database.learningLog().days()
        .catch { error -> if (error is SQLException) emit(emptyList()) else throw error }

    override suspend fun record(records: List<LearningRecord>) =
        storageErrors("The learning log cannot be stored") { database.learningLog().record(records) }
}
