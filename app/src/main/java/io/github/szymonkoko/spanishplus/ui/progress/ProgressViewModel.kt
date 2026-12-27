package io.github.szymonkoko.spanishplus.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.SkillResult
import io.github.szymonkoko.spanishplus.domain.placement.evaluatePlacement
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class ProgressViewModel(
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
) : ViewModel() {

    /** Null until the content and the stored placement are read. */
    val skills: StateFlow<List<SkillResult>?> = combine(
        flow { emit(contentRepository.catalog()) },
        placementRepository.state,
    ) { catalog, placement -> evaluatePlacement(catalog, placement.answers).skills }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        fun factory(content: ContentRepository, placement: PlacementRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { ProgressViewModel(content, placement) } }
    }
}
