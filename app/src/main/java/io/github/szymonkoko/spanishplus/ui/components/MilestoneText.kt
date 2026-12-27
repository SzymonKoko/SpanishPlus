package io.github.szymonkoko.spanishplus.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.motivation.Milestone
import io.github.szymonkoko.spanishplus.domain.motivation.MilestoneGoal

@Composable
fun milestoneText(milestone: Milestone): String = stringResource(
    when (milestone.goal) {
        MilestoneGoal.LEARNING_DAYS -> R.string.milestone_learning_days
        MilestoneGoal.LESSONS -> R.string.milestone_lessons
        MilestoneGoal.REVIEWS -> R.string.milestone_reviews
        MilestoneGoal.LISTENING -> R.string.milestone_listening
        MilestoneGoal.PRODUCTION -> R.string.milestone_production
    },
    milestone.target,
)
