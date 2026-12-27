package io.github.szymonkoko.spanishplus.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase
import io.github.szymonkoko.spanishplus.domain.lesson.assembleSession
import io.github.szymonkoko.spanishplus.domain.lesson.completedLessons
import io.github.szymonkoko.spanishplus.domain.lesson.lessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.recallMinutes
import io.github.szymonkoko.spanishplus.domain.motivation.DaySummary
import io.github.szymonkoko.spanishplus.domain.motivation.GoalProgress
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.motivation.Milestone
import io.github.szymonkoko.spanishplus.domain.motivation.goalProgress
import io.github.szymonkoko.spanishplus.domain.motivation.isBackAfterBreak
import io.github.szymonkoko.spanishplus.domain.motivation.isLearningDay
import io.github.szymonkoko.spanishplus.domain.motivation.lastWeek
import io.github.szymonkoko.spanishplus.domain.motivation.milestones
import io.github.szymonkoko.spanishplus.domain.motivation.nextMilestone
import io.github.szymonkoko.spanishplus.domain.motivation.streak
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.learningPath
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.review.ReviewItem
import io.github.szymonkoko.spanishplus.domain.review.ReviewSchedule
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.domain.review.dueItems
import io.github.szymonkoko.spanishplus.domain.review.today
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val goal: GoalProgress,
    val dueCount: Int,
    /** Null when every lesson from the starting point is completed or skipped. */
    val lesson: PlannedLesson?,
    /** The first day after a longer break. */
    val backAfterBreak: Boolean,
    /** Learning days among the last seven, and their time. */
    val weekDays: Int,
    val weekMinutes: Int,
    /** Null when the learner turned these elements off. */
    val motivation: HomeMotivation?,
) {
    val reviewMinutes: Int get() = recallMinutes(dueCount)

    /** The length of the session when reviews are all there is to do today: never longer than the goal. */
    val reviewSessionMinutes: Int get() = minOf(reviewMinutes, goal.goalMinutes)
}

data class PlannedLesson(
    val lesson: Lesson,
    val started: Boolean,
    /** The estimate for a session as long as the daily goal, with the due reviews at its beginning. */
    val sessionMinutes: Int,
    /** False when the due reviews fill the whole session, so the lesson has to wait for the next one. */
    val fitsToday: Boolean,
)

data class HomeMotivation(
    val streak: Int,
    val xpToday: Int,
    val xpTotal: Int,
    val nextMilestone: Milestone?,
)

class HomeViewModel(
    private val contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    private val progressRepository: LessonProgressRepository,
    private val schedule: ReviewSchedule,
    learningLog: LearningLogRepository,
    preferencesRepository: UserPreferencesRepository,
    private val time: TimeSource,
) : ViewModel() {

    private class Learner(
        val placement: PlacementState,
        val progress: LessonProgress,
        val reviews: List<ReviewItem>,
        val days: List<DaySummary>,
        val preferences: UserPreferences,
    )

    private val day = MutableStateFlow(time.today())

    /** Null until the content and the stored learner data are read. */
    val uiState: StateFlow<HomeUiState?> = combine(
        flow { emit(contentRepository.catalog()) },
        combine(
            placementRepository.state,
            progressRepository.progress,
            schedule.items,
            learningLog.days,
            preferencesRepository.preferences,
            ::Learner,
        ),
        day,
    ) { catalog, learner, today ->
        homeUiState(
            catalog, learner.placement, learner.progress, learner.reviews, learner.days, learner.preferences, today,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Called whenever the screen is shown, because the day can change while the app is in the background. */
    fun onShown() {
        day.value = time.today()
        viewModelScope.launch {
            schedule.addLearnedBefore()
            keepCompletedLessons()
        }
    }

    /** Lessons completed before the app remembered it. A later update could open them again. */
    private suspend fun keepCompletedLessons() {
        val progress = progressRepository.progress.first()
        val missing = completedLessons(contentRepository.catalog(), progress) - progress.completed
        if (missing.isEmpty()) return
        try {
            progressRepository.add(LessonProgress(completed = missing))
        } catch (_: IOException) {
            // Nothing is lost: they are calculated again the next time.
        }
    }

    companion object {
        fun factory(
            content: ContentRepository,
            placement: PlacementRepository,
            progress: LessonProgressRepository,
            schedule: ReviewSchedule,
            learningLog: LearningLogRepository,
            preferences: UserPreferencesRepository,
            time: TimeSource,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(content, placement, progress, schedule, learningLog, preferences, time) }
        }
    }
}

internal fun homeUiState(
    catalog: ContentCatalog,
    placement: PlacementState,
    progress: LessonProgress,
    reviews: List<ReviewItem>,
    days: List<DaySummary>,
    preferences: UserPreferences,
    today: Long,
): HomeUiState {
    val due = dueItems(reviews, today).map { it.itemId }
    val week = lastWeek(days, today)
    return HomeUiState(
        goal = goalProgress(days, today, preferences.dailyGoalMinutes),
        dueCount = due.size,
        lesson = learningPath(catalog, placement, progress).next?.let { lesson ->
            val plan = assembleSession(catalog, lesson, progress, due, preferences.dailyGoalMinutes)
            PlannedLesson(
                lesson = lesson,
                started = lessonStatus(catalog, lesson, progress) == LessonStatus.STARTED,
                sessionMinutes = (plan.estimatedSeconds + 59) / 60,
                fitsToday = due.isEmpty() || plan.activities.any { it.phase != SessionPhase.REVIEW },
            )
        },
        backAfterBreak = isBackAfterBreak(days, today),
        weekDays = week.count { it.isLearningDay },
        weekMinutes = week.sumOf { it.goalSeconds } / 60,
        motivation = if (!preferences.showsMotivation) null else HomeMotivation(
            streak = streak(days, today).current,
            xpToday = days.find { it.day == today }?.xp ?: 0,
            xpTotal = days.sumOf { it.xp },
            nextMilestone = nextMilestone(milestones(days, completedLessons(catalog, progress).size)),
        ),
    )
}
