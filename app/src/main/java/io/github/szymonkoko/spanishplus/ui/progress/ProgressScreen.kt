package io.github.szymonkoko.spanishplus.ui.progress

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.SkillResult
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.SkillResults

@Composable
fun ProgressRoute(contentRepository: ContentRepository, placementRepository: PlacementRepository) {
    val viewModel: ProgressViewModel =
        viewModel(factory = ProgressViewModel.factory(contentRepository, placementRepository))
    val skills by viewModel.skills.collectAsStateWithLifecycle()
    ProgressScreen(skills)
}

@Composable
fun ProgressScreen(skills: List<SkillResult>?) {
    ScreenScaffold(titleRes = R.string.progress_title) {
        if (skills == null) {
            LoadingText()
            return@ScreenScaffold
        }
        Text(
            text = stringResource(R.string.progress_skills_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        SkillResults(skills)
        Text(stringResource(R.string.placement_disclaimer), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.progress_placeholder), style = MaterialTheme.typography.bodyLarge)
    }
}
