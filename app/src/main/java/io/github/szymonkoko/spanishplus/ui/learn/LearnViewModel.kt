package io.github.szymonkoko.spanishplus.ui.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.placement.LearningPath
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.learningPath
import io.github.szymonkoko.spanishplus.ui.components.LearnerDataSaver
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LearnUiState(val path: LearningPath, val testTaken: Boolean)

class LearnViewModel(
    contentRepository: ContentRepository,
    private val placementRepository: PlacementRepository,
    lessonProgressRepository: LessonProgressRepository,
) : ViewModel() {

    private val saver = LearnerDataSaver()
    val saveFailure: StateFlow<SaveFailure?> = saver.failure

    /** Null until the content and the stored learner data are read. */
    val uiState: StateFlow<LearnUiState?> = combine(
        flow { emit(contentRepository.catalog()) },
        placementRepository.state,
        lessonProgressRepository.progress,
    ) { catalog, placement, progress ->
        LearnUiState(learningPath(catalog, placement, progress), testTaken = placement.answers.isNotEmpty())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onStartFrom(lessonId: String) {
        viewModelScope.launch { saver.save { placementRepository.startFrom(lessonId) } }
    }

    fun onLessonSkippedChange(lessonId: String, skipped: Boolean) {
        viewModelScope.launch { saver.save { placementRepository.setLessonSkipped(lessonId, skipped) } }
    }

    companion object {
        fun factory(
            content: ContentRepository,
            placement: PlacementRepository,
            progress: LessonProgressRepository,
        ): ViewModelProvider.Factory =
            viewModelFactory { initializer { LearnViewModel(content, placement, progress) } }
    }
}
