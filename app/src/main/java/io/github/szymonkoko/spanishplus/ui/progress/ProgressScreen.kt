package io.github.szymonkoko.spanishplus.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.motivation.DaySummary
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.motivation.Milestone
import io.github.szymonkoko.spanishplus.domain.motivation.isLearningDay
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.AppText
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.IconBadge
import io.github.szymonkoko.spanishplus.ui.components.InfoRow
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.ProgressBar
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.components.SkillResults
import io.github.szymonkoko.spanishplus.ui.components.milestoneText
import io.github.szymonkoko.spanishplus.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ProgressRoute(
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    lessonProgressRepository: LessonProgressRepository,
    learningLogRepository: LearningLogRepository,
    userPreferencesRepository: UserPreferencesRepository,
    time: TimeSource,
) {
    val viewModel: ProgressViewModel = viewModel(
        factory = ProgressViewModel.factory(
            contentRepository,
            placementRepository,
            lessonProgressRepository,
            learningLogRepository,
            userPreferencesRepository,
            time,
        ),
    )
    LifecycleResumeEffect(viewModel) {
        viewModel.onShown()
        onPauseOrDispose {}
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ProgressScreen(state)
}

@Composable
fun ProgressScreen(state: ProgressUiState?) {
    ScreenScaffold(titleRes = R.string.progress_title) {
        if (state == null) {
            LoadingText()
            return@ScreenScaffold
        }
        Week(state.week)

        SectionTitle(R.string.total_title, Modifier.padding(top = Spacing.sm))
        AppCard {
            InfoRow(R.drawable.ic_calendar, stringResource(R.string.total_learning_days, state.learningDays))
            InfoRow(R.drawable.ic_learn, stringResource(R.string.total_items, state.knownItems))
            InfoRow(R.drawable.ic_check, stringResource(R.string.total_lessons, state.completedLessons, state.lessonCount))
            if (state.hasUndated) Note(stringResource(R.string.total_undated))
        }
        state.motivation?.let {
            AppCard {
                InfoRow(R.drawable.ic_star, stringResource(R.string.total_xp, it.xp))
                InfoRow(R.drawable.ic_calendar) {
                    Body(stringResource(R.string.streak_current, it.streak.current))
                    Body(stringResource(R.string.streak_longest, it.streak.longest))
                }
                Note(stringResource(R.string.streak_rule))
            }
            SectionTitle(R.string.milestones_title, Modifier.padding(top = Spacing.sm))
            AppCard { it.milestones.forEach { milestone -> MilestoneRow(milestone) } }
        }

        SectionTitle(R.string.skills_title, Modifier.padding(top = Spacing.sm))
        SkillResults(state.skills)
        Note(stringResource(R.string.placement_disclaimer))
    }
}

/** New material, reviews, and other practice are counted separately. */
@Composable
private fun Week(week: List<DaySummary>) {
    SectionTitle(R.string.week_title)
    val longest = week.maxOf { it.goalSeconds }
    AppCard {
        InfoRow(R.drawable.ic_calendar) {
            Body(stringResource(R.string.week_days, week.count { it.isLearningDay }))
            Body(stringResource(R.string.week_minutes, week.sumOf { it.goalSeconds } / 60))
        }
        week.forEach { DayRow(it, longest) }
    }
    AppCard {
        InfoRow(R.drawable.ic_learn, stringResource(R.string.week_new_items, week.sumOf { it.newItems }))
        InfoRow(
            R.drawable.ic_review,
            stringResource(R.string.week_reviews, week.sumOf { it.reviews }, week.sumOf { it.reviewsCorrect }),
        )
        InfoRow(
            R.drawable.ic_check,
            stringResource(R.string.week_practice, week.sumOf { it.practice }, week.sumOf { it.practiceCorrect }),
        )
        InfoRow(R.drawable.ic_ear, stringResource(R.string.week_listening, week.sumOf { it.listeningCorrect }))
        InfoRow(R.drawable.ic_pencil, stringResource(R.string.week_production, week.sumOf { it.productionCorrect }))
    }
}

@Composable
private fun DayRow(summary: DaySummary, longestSeconds: Int) = Column(
    modifier = Modifier.semantics(mergeDescendants = true) {},
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    AppText(
        text = stringResource(
            if (summary.isLearningDay) R.string.week_day_done else R.string.week_day,
            dayName(summary.day),
            summary.goalSeconds / 60,
        ),
        style = MaterialTheme.typography.bodyMedium,
    )
    ProgressBar(if (longestSeconds == 0) 0f else summary.goalSeconds.toFloat() / longestSeconds)
}

/** In Polish like the rest of the app, whatever the language of the phone. */
private fun dayName(day: Long): String =
    LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, Locale.forLanguageTag("pl"))

@Composable
private fun MilestoneRow(milestone: Milestone) = Row(
    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (milestone.earned) {
        IconBadge(R.drawable.ic_check, container = MaterialTheme.colorScheme.primary, content = MaterialTheme.colorScheme.onPrimary)
    } else {
        IconBadge(
            R.drawable.ic_medal,
            container = MaterialTheme.colorScheme.surfaceContainerHigh,
            content = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Column(Modifier.weight(1f)) {
        Body(milestoneText(milestone))
        Note(
            if (milestone.earned) {
                stringResource(R.string.milestone_earned)
            } else {
                stringResource(R.string.milestone_progress, milestone.done, milestone.target)
            },
        )
    }
}
