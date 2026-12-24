package io.github.szymonkoko.spanishplus.ui.progress

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold

@Composable
fun ProgressScreen() {
    ScreenScaffold(titleRes = R.string.progress_title) {
        Text(stringResource(R.string.progress_placeholder), style = MaterialTheme.typography.bodyLarge)
    }
}
