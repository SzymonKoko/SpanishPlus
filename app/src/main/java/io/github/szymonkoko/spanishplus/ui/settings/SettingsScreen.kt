package io.github.szymonkoko.spanishplus.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.AudioClip
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferences
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.MinutesPicker
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

@Composable
fun SettingsRoute(repository: UserPreferencesRepository, contentRepository: ContentRepository) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(repository))
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val saveFailure by viewModel.saveFailure.collectAsStateWithLifecycle()
    val clips by produceState(emptyList<AudioClip>()) { value = contentRepository.catalog().audioClips }
    SettingsScreen(
        preferences = preferences,
        saveFailure = saveFailure,
        onDailyGoalSelected = viewModel::onDailyGoalSelected,
        onShowsMotivationChange = viewModel::onShowsMotivationChange,
        clips = clips,
    )
}

@Composable
fun SettingsScreen(
    /** Null until they are read. */
    preferences: UserPreferences?,
    saveFailure: SaveFailure?,
    onDailyGoalSelected: (Int) -> Unit,
    onShowsMotivationChange: (Boolean) -> Unit,
    clips: List<AudioClip>,
) {
    ScreenScaffold(titleRes = R.string.settings_title, saveFailure = saveFailure) {
        SectionTitle(R.string.settings_daily_goal)
        Note(stringResource(R.string.settings_daily_goal_rule))
        MinutesPicker(
            options = UserPreferences.DAILY_GOAL_OPTIONS,
            selected = preferences?.dailyGoalMinutes,
            labelRes = R.string.settings_daily_goal_minutes,
            onSelect = onDailyGoalSelected,
        )
        SectionTitle(R.string.settings_motivation, Modifier.padding(top = Spacing.sm))
        if (preferences != null) MotivationSwitch(preferences.showsMotivation, onShowsMotivationChange)
        AudioSettings(clips)
    }
}

/** The whole card is the switch, so the text is also its label for screen readers. */
@Composable
private fun MotivationSwitch(shown: Boolean, onChange: (Boolean) -> Unit) = AppCard(
    Modifier
        .clip(MaterialTheme.shapes.large)
        .toggleable(value = shown, onValueChange = onChange, role = Role.Switch),
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Body(stringResource(R.string.settings_motivation_show))
            Note(stringResource(R.string.settings_motivation_note))
        }
        Switch(checked = shown, onCheckedChange = null)
    }
}
