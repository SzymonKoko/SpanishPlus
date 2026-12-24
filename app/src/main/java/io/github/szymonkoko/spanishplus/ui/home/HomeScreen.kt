package io.github.szymonkoko.spanishplus.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.ui.components.ScreenScaffold

@Composable
fun HomeScreen() {
    ScreenScaffold(titleRes = R.string.home_title) {
        Text(stringResource(R.string.home_placeholder), style = MaterialTheme.typography.bodyLarge)
    }
}
