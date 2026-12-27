package io.github.szymonkoko.spanishplus.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.szymonkoko.spanishplus.domain.motivation.GoalProgress
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.review.ReviewSchedule
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.components.milestoneText
import io.github.szymonkoko.spanishplus.ui.review.SHORT_REVIEW_MINUTES

/** Where the dashboard leads. */
class HomeActions(
    val onOpenLesson: (String) -> Unit,
    /** With null minutes everything that is due is reviewed. */
    val onReview: (minutes: Int?) -> Unit,
    val onOpenPath: () -> Unit,
    val onOpenProgress: () -> Unit,
    val onChangeGoal: () -> Unit,
)

@Composable
fun HomeRoute(
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    lessonProgressRepository: LessonProgressRepository,
    schedule: ReviewSchedule,
    learningLogRepository: LearningLogRepository,
    userPreferencesRepository: UserPreferencesRepository,
    time: TimeSource,
    actions: HomeActions,
) {
    val viewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.factory(
            contentRepository,
            placementRepository,
            lessonProgressRepository,
            schedule,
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
    HomeScreen(state, actions)
}

@Composable
fun HomeScreen(state: HomeUiState?, actions: HomeActions) {
    ScreenScaffold(titleRes = R.string.home_title) {
        if (state == null) {
            LoadingText()
            return@ScreenScaffold
        }
        if (state.backAfterBreak) Body(stringResource(R.string.home_back_after_break))
        GoalCard(state.goal, actions.onChangeGoal)
        TodayPlan(state, actions)
        state.motivation?.let { Motivation(it) }
        SectionTitle(R.string.week_title)
        Column {
            Body(stringResource(R.string.week_days, state.weekDays))
            Body(stringResource(R.string.week_minutes, state.weekMinutes))
            TextButton(actions.onOpenProgress) { Text(stringResource(R.string.home_open_progress)) }
        }
    }
}

@Composable
private fun GoalCard(goal: GoalProgress, onChangeGoal: () -> Unit) = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(R.string.home_goal_title)
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.home_goal_progress, goal.minutes, goal.goalMinutes),
                style = MaterialTheme.typography.headlineSmall,
            )
            LinearProgressIndicator(
                progress = { goal.fraction },
                // The texts around it already say it.
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            )
            if (goal.reached) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                    Body(stringResource(R.string.home_goal_reached))
                }
            } else {
                Body(stringResource(R.string.home_goal_left, goal.minutesLeft))
            }
        }
        TextButton(onChangeGoal) { Text(stringResource(R.string.home_change_goal)) }
    }
}

@Composable
private fun TodayPlan(state: HomeUiState, actions: HomeActions) {
    val lesson = state.lesson
    SectionTitle(R.string.home_plan_title)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Body(
            if (state.dueCount > 0) {
                stringResource(R.string.home_plan_reviews, state.dueCount, state.reviewMinutes)
            } else {
                stringResource(R.string.home_plan_no_reviews)
            },
        )
        if (lesson == null) {
            Body(stringResource(R.string.path_nothing_next))
        } else if (!lesson.fitsToday) {
            Body(stringResource(R.string.home_plan_lesson_waits, lesson.lesson.titlePl))
        } else {
            Body(
                stringResource(
                    if (lesson.started) R.string.home_plan_lesson_started else R.string.home_plan_lesson_new,
                    lesson.lesson.titlePl,
                ),
            )
            Body(
                stringResource(
                    if (state.dueCount > 0) R.string.home_plan_time_with_reviews else R.string.lesson_plan_time,
                    lesson.sessionMinutes,
                ),
            )
        }
    }
    Column {
        when {
            lesson != null && lesson.fitsToday -> {
                val label = if (lesson.started) R.string.home_continue else R.string.home_start
                // After the goal is reached, going on is an offer and not a task.
                MainAction(label, prominent = !state.goal.reached) { actions.onOpenLesson(lesson.lesson.id) }
                when {
                    state.reviewMinutes > SHORT_REVIEW_MINUTES -> ShortReview(actions.onReview)
                    state.dueCount > 0 -> OutlinedAction(
                        label = stringResource(R.string.home_only_reviews, state.reviewMinutes),
                        onClick = { actions.onReview(null) },
                    )
                }
            }
            state.dueCount > 0 -> {
                val minutes = state.reviewSessionMinutes
                Button({ actions.onReview(minutes) }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.home_only_reviews, minutes))
                }
                if (minutes > SHORT_REVIEW_MINUTES) ShortReview(actions.onReview)
            }
            else -> MainAction(R.string.home_choose_lesson, prominent = !state.goal.reached, actions.onOpenPath)
        }
    }
}

@Composable
private fun ShortReview(onReview: (Int?) -> Unit) =
    OutlinedAction(stringResource(R.string.review_start_short, SHORT_REVIEW_MINUTES)) { onReview(SHORT_REVIEW_MINUTES) }

@Composable
private fun ColumnScope.MainAction(@StringRes labelRes: Int, prominent: Boolean, onClick: () -> Unit) {
    if (prominent) {
        Button(onClick, Modifier.fillMaxWidth()) { Text(stringResource(labelRes)) }
    } else {
        OutlinedAction(stringResource(labelRes), onClick)
    }
}

@Composable
private fun OutlinedAction(label: String, onClick: () -> Unit) =
    OutlinedButton(onClick, Modifier.fillMaxWidth()) { Text(label) }

@Composable
private fun Motivation(motivation: HomeMotivation) {
    SectionTitle(R.string.home_motivation_title)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Body(
            if (motivation.streak > 0) {
                stringResource(R.string.streak_current, motivation.streak)
            } else {
                stringResource(R.string.streak_none)
            },
        )
        Body(stringResource(R.string.home_xp, motivation.xpToday, motivation.xpTotal))
        motivation.nextMilestone?.let {
            Body(stringResource(R.string.home_next_milestone, milestoneText(it), it.done, it.target))
        }
    }
}
