package io.github.szymonkoko.spanishplus.domain.motivation

import io.github.szymonkoko.spanishplus.domain.review.FakeReviewRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Behaves like the database, which RoomLearningLogRepositoryTest checks on a device. */
internal class FakeLearningLogRepository(
    private val reviews: FakeReviewRepository = FakeReviewRepository(),
    initial: List<DaySummary> = emptyList(),
) : LearningLogRepository {
    override val days = MutableStateFlow(initial)
    val stored = mutableListOf<Pair<LearningRecord, Award>>()

    /** Thrown by every write while it is set, like a full disk. */
    var writeError: Exception? = null

    val xp: Int get() = stored.sumOf { it.second.xp }
    val goalSeconds: Int get() = stored.sumOf { it.second.goalSeconds }

    override suspend fun record(records: List<LearningRecord>) {
        writeError?.let { throw it }
        records.forEach { record ->
            if (stored.any { (it, _) -> it.contentId == record.contentId && it.atMillis == record.atMillis }) return@forEach
            val earlier = stored.filter { (it, _) -> it.contentId == record.contentId }
                .map { (it, award) -> EarlierRecord(it.kind, it.day, award.goalSeconds) }
            stored += record to award(record, earlier)
        }
        days.value = stored.groupBy { (record, _) -> record.day }.toSortedMap().map { (day, rows) -> summary(day, rows) }
    }

    private fun summary(day: Long, rows: List<Pair<LearningRecord, Award>>): DaySummary {
        val first = rows.filter { (_, award) -> award.first }.map { (record, _) -> record }
        val (new, answers) = first.partition { it.kind.isNew }
        val (due, practice) = answers.partition { answer ->
            reviews.recorded.any { it.itemId == answer.contentId && it.atMillis == answer.atMillis && it.wasDue }
        }
        return DaySummary(
            day = day,
            goalSeconds = rows.sumOf { (_, award) -> award.goalSeconds },
            xp = rows.sumOf { (_, award) -> award.xp },
            newItems = new.count { it.kind == LearningKind.NEW_ITEM },
            reviews = due.size,
            reviewsCorrect = due.count { it.correct },
            practice = practice.size,
            practiceCorrect = practice.count { it.correct },
            listeningCorrect = first.count { it.kind == LearningKind.LISTENING && it.correct },
            productionCorrect = first.count { it.kind == LearningKind.PRODUCTION && it.correct },
        )
    }
}
