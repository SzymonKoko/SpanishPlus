package io.github.szymonkoko.spanishplus.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.lesson.RECALL_SECONDS
import io.github.szymonkoko.spanishplus.domain.review.ReviewItem
import io.github.szymonkoko.spanishplus.domain.review.ReviewSchedule
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.domain.review.dueItems
import io.github.szymonkoko.spanishplus.domain.review.today
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReviewUiState(
    /** The most urgent first. */
    val due: List<DueItem>,
    /** Null when nothing is planned after today. */
    val next: NextReview?,
) {
    val minutes: Int get() = (due.size * RECALL_SECONDS + 59) / 60

    /** Whether it makes sense to offer a shorter session with only the most urgent items. */
    val takesLong: Boolean get() = minutes > SHORT_REVIEW_MINUTES
}

data class DueItem(val item: TextItem, val state: DueState)

enum class DueState {
    /** Learned in a lesson and not reviewed since. */
    FIRST_REVIEW,
    TODAY,
    OVERDUE,
}

data class NextReview(val inDays: Int, val count: Int)

const val SHORT_REVIEW_MINUTES = 5

class ReviewViewModel(
    contentRepository: ContentRepository,
    private val schedule: ReviewSchedule,
    private val time: TimeSource,
) : ViewModel() {

    private val day = MutableStateFlow(time.today())

    /** Null until the content and the stored schedules are read. */
    val uiState: StateFlow<ReviewUiState?> =
        combine(flow { emit(contentRepository.catalog()) }, schedule.items, day, ::reviewUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Called whenever the screen is shown, because the day can change while the app is in the background. */
    fun onShown() {
        day.value = time.today()
        viewModelScope.launch { schedule.addLearnedBefore() }
    }

    companion object {
        fun factory(content: ContentRepository, schedule: ReviewSchedule, time: TimeSource): ViewModelProvider.Factory =
            viewModelFactory { initializer { ReviewViewModel(content, schedule, time) } }
    }
}

internal fun reviewUiState(catalog: ContentCatalog, items: List<ReviewItem>, day: Long): ReviewUiState {
    val due = dueItems(items, day)
    val later = items - due.toSet()
    val nextDay = later.minOfOrNull { it.dueDay }
    return ReviewUiState(
        due = due.mapNotNull { review ->
            (catalog.item(review.itemId) as? TextItem)?.let { DueItem(it, stateOf(review, day)) }
        },
        next = nextDay?.let { NextReview((it - day).toInt(), later.count { item -> item.dueDay == it }) },
    )
}

private fun stateOf(review: ReviewItem, day: Long) = when {
    review.lastRating == null -> DueState.FIRST_REVIEW
    review.daysOverdue(day) > 0 -> DueState.OVERDUE
    else -> DueState.TODAY
}
