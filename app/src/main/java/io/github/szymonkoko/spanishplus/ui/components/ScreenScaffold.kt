package io.github.szymonkoko.spanishplus.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

/** Shared layout of a top-level screen: a heading above scrollable content. A [saveFailure] stays visible below. */
@Composable
fun ScreenScaffold(
    @StringRes titleRes: Int,
    modifier: Modifier = Modifier,
    saveFailure: SaveFailure? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen, vertical = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Heading(stringResource(titleRes))
            content()
        }
        SaveFailureMessage(saveFailure, Modifier.padding(horizontal = Spacing.screen, vertical = Spacing.sm))
    }
}
