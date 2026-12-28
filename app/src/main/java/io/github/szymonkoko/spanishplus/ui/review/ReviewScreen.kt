package io.github.szymonkoko.spanishplus.ui.review

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.domain.review.ReviewSchedule
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.CardTone
import io.github.szymonkoko.spanishplus.ui.components.Illustration
import io.github.szymonkoko.spanishplus.ui.components.InfoRow
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.PrimaryButton
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.SecondaryButton
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

/** The list is a preview. The counts above it always cover everything. */
private const val LISTED_ITEMS = 10

@Composable
fun ReviewRoute(
    contentRepository: ContentRepository,
    schedule: ReviewSchedule,
    time: TimeSource,
    /** With null minutes everything that is due is reviewed. */
    onStart: (minutes: Int?) -> Unit,
) {
    val viewModel: ReviewViewModel =
        viewModel(factory = ReviewViewModel.factory(contentRepository, schedule, time))
    LifecycleResumeEffect(viewModel) {
        viewModel.onShown()
        onPauseOrDispose {}
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ReviewScreen(state, onStart)
}

@Composable
fun ReviewScreen(state: ReviewUiState?, onStart: (minutes: Int?) -> Unit) {
    ScreenScaffold(titleRes = R.string.review_title) {
        when {
            state == null -> LoadingText()
            state.due.isNotEmpty() -> {
                DueReviews(state, onStart)
                state.next?.let { Body(nextReviewText(it)) }
            }
            state.next != null -> {
                Illustration(R.drawable.illustration_reviews_done)
                AppCard {
                    InfoRow(R.drawable.ic_check, stringResource(R.string.review_all_done))
                    InfoRow(R.drawable.ic_calendar, nextReviewText(state.next))
                }
                Note(stringResource(R.string.review_how_it_works))
            }
            else -> {
                Illustration(R.drawable.illustration_reviews_done)
                Body(stringResource(R.string.review_empty))
            }
        }
    }
}

@Composable
private fun DueReviews(state: ReviewUiState, onStart: (minutes: Int?) -> Unit) {
    val phrases = state.due.count { it.item is Phrase }
    AppCard(tone = CardTone.HIGHLIGHT) {
        Body(stringResource(R.string.review_due_count, state.due.size, state.due.size - phrases, phrases))
        Body(stringResource(R.string.lesson_plan_time, state.minutes))
        PrimaryButton(stringResource(R.string.review_start), { onStart(null) })
        if (state.takesLong) {
            SecondaryButton(
                text = stringResource(R.string.review_start_short, SHORT_REVIEW_MINUTES),
                onClick = { onStart(SHORT_REVIEW_MINUTES) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    SectionTitle(R.string.review_list_title, Modifier.padding(top = Spacing.sm))
    AppCard {
        state.due.take(LISTED_ITEMS).forEachIndexed { index, due ->
            if (index > 0) HorizontalDivider()
            DueRow(due)
        }
        val hidden = state.due.size - LISTED_ITEMS
        if (hidden > 0) {
            HorizontalDivider()
            Note(stringResource(R.string.review_list_more, hidden))
        }
    }
}

/** Only in Polish: the Spanish side is what the learner is going to recall. */
@Composable
private fun DueRow(due: DueItem) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
    Body(due.item.pl)
    Note(stringResource(due.state.labelRes))
}

@get:StringRes
private val DueState.labelRes: Int
    get() = when (this) {
        DueState.FIRST_REVIEW -> R.string.review_state_first
        DueState.TODAY -> R.string.review_state_today
        DueState.OVERDUE -> R.string.review_state_overdue
    }

@Composable
private fun nextReviewText(next: NextReview): String = if (next.inDays == 1) {
    stringResource(R.string.review_next_tomorrow, next.count)
} else {
    // From 2 on, the Polish form is the same for every number of days.
    stringResource(R.string.review_next_later, next.inDays, next.count)
}
