package io.github.szymonkoko.spanishplus.ui.home

import androidx.activity.compose.ReportDrawnWhen
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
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
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.AppText
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.CardTone
import io.github.szymonkoko.spanishplus.ui.components.InfoRow
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.OrangeProgress
import io.github.szymonkoko.spanishplus.ui.components.PrimaryButton
import io.github.szymonkoko.spanishplus.ui.components.QuietButton
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.SecondaryButton
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.components.hasRoomForArt
import io.github.szymonkoko.spanishplus.ui.components.milestoneText
import io.github.szymonkoko.spanishplus.ui.review.SHORT_REVIEW_MINUTES
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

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
    // Android logs the time from the start of the app until the plan for today is on the screen.
    ReportDrawnWhen { state != null }
    HomeScreen(state, actions)
}

@Composable
fun HomeScreen(state: HomeUiState?, actions: HomeActions) {
    ScreenScaffold(titleRes = R.string.home_title) {
        if (state == null) {
            LoadingText()
            return@ScreenScaffold
        }
        if (state.backAfterBreak) AppCard(tone = CardTone.HIGHLIGHT) { Body(stringResource(R.string.home_back_after_break)) }
        GoalCard(state.goal, actions.onChangeGoal)
        TodayPlan(state, actions)
        state.motivation?.let { Motivation(it) }
        SectionTitle(R.string.week_title, Modifier.padding(top = Spacing.sm))
        AppCard {
            InfoRow(R.drawable.ic_calendar, stringResource(R.string.week_days, state.weekDays))
            InfoRow(R.drawable.ic_clock, stringResource(R.string.week_minutes, state.weekMinutes))
            QuietButton(stringResource(R.string.home_open_progress), actions.onOpenProgress)
        }
    }
}

@Composable
private fun GoalCard(goal: GoalProgress, onChangeGoal: () -> Unit) = AppCard(tone = CardTone.HIGHLIGHT) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                SectionTitle(R.string.home_goal_title)
                AppText(
                    text = stringResource(R.string.home_goal_progress, goal.minutes, goal.goalMinutes),
                    style = MaterialTheme.typography.displaySmall,
                )
            }
            if (hasRoomForArt()) Image(painterResource(R.drawable.art_lemon), contentDescription = null)
        }
        OrangeProgress(goal.fraction)
        if (goal.reached) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                Body(stringResource(R.string.home_goal_reached))
            }
        } else {
            Body(stringResource(R.string.home_goal_left, goal.minutesLeft))
        }
    }
    QuietButton(stringResource(R.string.home_change_goal), onChangeGoal)
}

@Composable
private fun TodayPlan(state: HomeUiState, actions: HomeActions) {
    val lesson = state.lesson
    SectionTitle(R.string.home_plan_title, Modifier.padding(top = Spacing.sm))
    AppCard {
        InfoRow(
            R.drawable.ic_review,
            if (state.dueCount > 0) {
                stringResource(R.string.home_plan_reviews, state.dueCount, state.reviewMinutes)
            } else {
                stringResource(R.string.home_plan_no_reviews)
            },
        )
        InfoRow(
            R.drawable.ic_learn,
            when {
                lesson == null -> stringResource(R.string.path_nothing_next)
                !lesson.fitsToday -> stringResource(R.string.home_plan_lesson_waits, lesson.lesson.titlePl)
                lesson.started -> stringResource(R.string.home_plan_lesson_started, lesson.lesson.titlePl)
                else -> stringResource(R.string.home_plan_lesson_new, lesson.lesson.titlePl)
            },
        )
        if (lesson != null && lesson.fitsToday) {
            InfoRow(
                R.drawable.ic_clock,
                stringResource(
                    if (state.dueCount > 0) R.string.home_plan_time_with_reviews else R.string.lesson_plan_time,
                    lesson.sessionMinutes,
                ),
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        when {
            lesson != null && lesson.fitsToday -> {
                val label = if (lesson.started) R.string.home_continue else R.string.home_start
                // After the goal is reached, going on is an offer and not a task.
                MainAction(label, prominent = !state.goal.reached) { actions.onOpenLesson(lesson.lesson.id) }
                when {
                    state.reviewMinutes > SHORT_REVIEW_MINUTES -> ShortReview(actions.onReview)
                    state.dueCount > 0 -> WideSecondary(
                        label = stringResource(R.string.home_only_reviews, state.reviewMinutes),
                        onClick = { actions.onReview(null) },
                    )
                }
            }
            state.dueCount > 0 -> {
                val minutes = state.reviewSessionMinutes
                PrimaryButton(stringResource(R.string.home_only_reviews, minutes), { actions.onReview(minutes) })
                if (minutes > SHORT_REVIEW_MINUTES) ShortReview(actions.onReview)
            }
            else -> MainAction(R.string.home_choose_lesson, prominent = !state.goal.reached, actions.onOpenPath)
        }
    }
}

@Composable
private fun ShortReview(onReview: (Int?) -> Unit) =
    WideSecondary(stringResource(R.string.review_start_short, SHORT_REVIEW_MINUTES)) { onReview(SHORT_REVIEW_MINUTES) }

@Composable
private fun MainAction(@StringRes labelRes: Int, prominent: Boolean, onClick: () -> Unit) {
    if (prominent) PrimaryButton(stringResource(labelRes), onClick) else WideSecondary(stringResource(labelRes), onClick)
}

@Composable
private fun WideSecondary(label: String, onClick: () -> Unit) = SecondaryButton(label, onClick, Modifier.fillMaxWidth())

@Composable
private fun Motivation(motivation: HomeMotivation) {
    SectionTitle(R.string.home_motivation_title, Modifier.padding(top = Spacing.sm))
    AppCard {
        InfoRow(
            R.drawable.ic_calendar,
            if (motivation.streak > 0) {
                stringResource(R.string.streak_current, motivation.streak)
            } else {
                stringResource(R.string.streak_none)
            },
        )
        InfoRow(R.drawable.ic_star, stringResource(R.string.home_xp, motivation.xpToday, motivation.xpTotal))
        motivation.nextMilestone?.let {
            InfoRow(
                R.drawable.ic_medal,
                stringResource(R.string.home_next_milestone, milestoneText(it), it.done, it.target),
            )
        }
    }
}
