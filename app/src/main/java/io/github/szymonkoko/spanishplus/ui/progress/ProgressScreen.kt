package io.github.szymonkoko.spanishplus.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.components.SkillResults
import io.github.szymonkoko.spanishplus.ui.components.milestoneText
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

        SectionTitle(R.string.total_title)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Body(stringResource(R.string.total_learning_days, state.learningDays))
            Body(stringResource(R.string.total_items, state.knownItems))
            Body(stringResource(R.string.total_lessons, state.completedLessons, state.lessonCount))
            state.motivation?.let {
                Body(stringResource(R.string.total_xp, it.xp))
                Body(stringResource(R.string.streak_current, it.streak.current))
                Body(stringResource(R.string.streak_longest, it.streak.longest))
                Text(stringResource(R.string.streak_rule), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (state.hasUndated) {
            Text(stringResource(R.string.total_undated), style = MaterialTheme.typography.bodyMedium)
        }

        state.motivation?.let { motivation ->
            SectionTitle(R.string.milestones_title)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                motivation.milestones.forEach { MilestoneRow(it) }
            }
        }

        SectionTitle(R.string.skills_title)
        SkillResults(state.skills)
        Text(stringResource(R.string.placement_disclaimer), style = MaterialTheme.typography.bodyMedium)
    }
}

/** New material, reviews, and other practice are counted separately. */
@Composable
private fun Week(week: List<DaySummary>) {
    SectionTitle(R.string.week_title)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Body(stringResource(R.string.week_days, week.count { it.isLearningDay }))
        Body(stringResource(R.string.week_minutes, week.sumOf { it.goalSeconds } / 60))
        Body(stringResource(R.string.week_new_items, week.sumOf { it.newItems }))
        Body(stringResource(R.string.week_reviews, week.sumOf { it.reviews }, week.sumOf { it.reviewsCorrect }))
        Body(stringResource(R.string.week_practice, week.sumOf { it.practice }, week.sumOf { it.practiceCorrect }))
        Body(stringResource(R.string.week_listening, week.sumOf { it.listeningCorrect }))
        Body(stringResource(R.string.week_production, week.sumOf { it.productionCorrect }))
    }
    val longest = week.maxOf { it.goalSeconds }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        week.forEach { DayRow(it, longest) }
    }
}

@Composable
private fun DayRow(summary: DaySummary, longestSeconds: Int) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    val minutes = summary.goalSeconds / 60
    Text(
        text = stringResource(if (summary.isLearningDay) R.string.week_day_done else R.string.week_day, dayName(summary.day), minutes),
        style = MaterialTheme.typography.bodyMedium,
    )
    LinearProgressIndicator(
        progress = { if (longestSeconds == 0) 0f else summary.goalSeconds.toFloat() / longestSeconds },
        // The text above already says it.
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        // The end of a bar is only the longest day, so it gets no mark.
        drawStopIndicator = {},
    )
}

/** In Polish like the rest of the app, whatever the language of the phone. */
private fun dayName(day: Long): String =
    LocalDate.ofEpochDay(day).dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, Locale.forLanguageTag("pl"))

@Composable
private fun MilestoneRow(milestone: Milestone) = Row(
    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Body(milestoneText(milestone))
        Text(
            text = if (milestone.earned) {
                stringResource(R.string.milestone_earned)
            } else {
                stringResource(R.string.milestone_progress, milestone.done, milestone.target)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (milestone.earned) Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(24.dp))
}
