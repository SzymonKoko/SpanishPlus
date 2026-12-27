package io.github.szymonkoko.spanishplus.domain.review

import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.lesson.DueReviewSource
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** Only words and phrases are reviewed. Anything else, also an ID that no longer exists, is not. */
fun ContentCatalog.canBeReviewed(id: String): Boolean = item(id).let { it is VocabularyItem || it is Phrase }

/** How many items from before the scheduler become due on one day. */
const val LEARNED_BEFORE_PER_DAY = 20

/**
 * Schedules for items that the learner was shown but that have none, mainly from lessons done before the
 * app had a scheduler. Their real dates are unknown. They are spread over the next days, because everything
 * at once could take longer than a whole session. Those last recalled wrong come first, then the path order.
 */
fun learnedWithoutSchedule(
    catalog: ContentCatalog,
    progress: LessonProgress,
    scheduled: Set<String>,
    day: Long,
): List<ReviewItem> {
    val pathOrder = catalog.lessons.flatMap { it.newItems }.withIndex().associate { (index, id) -> id to index }
    return progress.introduced
        .filter { it !in scheduled && catalog.canBeReviewed(it) }
        .sortedWith(
            compareBy({ progress.results[it] != Outcome.WRONG }, { pathOrder[it] ?: Int.MAX_VALUE }, { it }),
        )
        .mapIndexed { index, id ->
            ReviewItem(id, introducedDay = day, scheduledDay = day, dueDay = day + index / LEARNED_BEFORE_PER_DAY)
        }
}

/** Every schedule together with what the learner already did in lessons. It answers what is due today. */
class ReviewSchedule(
    private val contentRepository: ContentRepository,
    private val progressRepository: LessonProgressRepository,
    private val reviewRepository: ReviewRepository,
    private val time: TimeSource,
) : DueReviewSource {

    /** Only items that can be reviewed. Learned items without a stored schedule are included. */
    val items: Flow<List<ReviewItem>> =
        combine(reviewRepository.items, progressRepository.progress) { stored, progress ->
            val catalog = contentRepository.catalog()
            stored.filter { catalog.canBeReviewed(it.itemId) } + missing(catalog, stored, progress)
        }

    override suspend fun dueItemIds(): List<String> {
        addLearnedBefore()
        return dueItems(items.first(), time.today()).map { it.itemId }
    }

    /** Fixes the due days of items learned before the scheduler. If that fails, the next call tries again. */
    suspend fun addLearnedBefore() {
        val missing =
            missing(contentRepository.catalog(), reviewRepository.items.first(), progressRepository.progress.first())
        if (missing.isEmpty()) return
        try {
            reviewRepository.addMissing(missing)
        } catch (_: IOException) {
            // Nothing is lost: they are calculated again from the stored lesson progress.
        }
    }

    private fun missing(catalog: ContentCatalog, stored: List<ReviewItem>, progress: LessonProgress) =
        learnedWithoutSchedule(catalog, progress, stored.mapTo(mutableSetOf()) { it.itemId }, time.today())
}
