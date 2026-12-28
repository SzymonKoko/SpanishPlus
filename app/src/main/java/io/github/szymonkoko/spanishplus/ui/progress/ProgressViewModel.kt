package io.github.szymonkoko.spanishplus.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.completedLessons
import io.github.szymonkoko.spanishplus.domain.motivation.DaySummary
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.motivation.Milestone
import io.github.szymonkoko.spanishplus.domain.motivation.Streak
import io.github.szymonkoko.spanishplus.domain.motivation.isLearningDay
import io.github.szymonkoko.spanishplus.domain.motivation.lastWeek
import io.github.szymonkoko.spanishplus.domain.motivation.milestones
import io.github.szymonkoko.spanishplus.domain.motivation.shownMilestones
import io.github.szymonkoko.spanishplus.domain.motivation.streak
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.SkillResult
import io.github.szymonkoko.spanishplus.domain.placement.evaluatePlacement
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.domain.review.canBeReviewed
import io.github.szymonkoko.spanishplus.domain.review.today
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

data class ProgressUiState(
    /** The last seven days with today at the end. */
    val week: List<DaySummary>,
    val learningDays: Int,
    /** All words and phrases the learner was shown, also without a known date. */
    val knownItems: Int,
    val completedLessons: Int,
    val lessonCount: Int,
    /** Some material was learned before the app stored dates, so it is missing from the days above. */
    val hasUndated: Boolean,
    /** Null when the learner turned these elements off. */
    val motivation: ProgressMotivation?,
    val skills: List<SkillResult>,
)

data class ProgressMotivation(val streak: Streak, val xp: Int, val milestones: List<Milestone>)

class ProgressViewModel(
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    progressRepository: LessonProgressRepository,
    learningLog: LearningLogRepository,
    preferencesRepository: UserPreferencesRepository,
    private val time: TimeSource,
) : ViewModel() {

    private class Learner(
        val placement: PlacementState,
        val progress: LessonProgress,
        val days: List<DaySummary>,
        val preferences: UserPreferences,
    )

    private val day = MutableStateFlow(time.today())

    /** Null until the content and the stored learner data are read. */
    val uiState: StateFlow<ProgressUiState?> = combine(
        flow { emit(contentRepository.catalog()) },
        combine(
            placementRepository.state,
            progressRepository.progress,
            learningLog.days,
            preferencesRepository.preferences,
            ::Learner,
        ),
        day,
    ) { catalog, learner, today ->
        progressUiState(catalog, learner.placement, learner.progress, learner.days, learner.preferences, today)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Called whenever the screen is shown, because the day can change while the app is in the background. */
    fun onShown() {
        day.value = time.today()
    }

    companion object {
        fun factory(
            content: ContentRepository,
            placement: PlacementRepository,
            progress: LessonProgressRepository,
            learningLog: LearningLogRepository,
            preferences: UserPreferencesRepository,
            time: TimeSource,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ProgressViewModel(content, placement, progress, learningLog, preferences, time) }
        }
    }
}

internal fun progressUiState(
    catalog: ContentCatalog,
    placement: PlacementState,
    progress: LessonProgress,
    days: List<DaySummary>,
    preferences: UserPreferences,
    today: Long,
): ProgressUiState {
    val completed = completedLessons(catalog, progress)
    val knownItems = progress.introduced.count(catalog::canBeReviewed)
    return ProgressUiState(
        week = lastWeek(days, today),
        learningDays = days.count { it.isLearningDay },
        knownItems = knownItems,
        completedLessons = catalog.lessons.count { it.id in completed },
        lessonCount = catalog.lessons.size,
        hasUndated = knownItems > days.sumOf { it.newItems },
        motivation = if (!preferences.showsMotivation) null else ProgressMotivation(
            streak = streak(days, today),
            xp = days.sumOf { it.xp },
            milestones = shownMilestones(milestones(days, completed.size)),
        ),
        skills = evaluatePlacement(catalog, placement).skills,
    )
}
