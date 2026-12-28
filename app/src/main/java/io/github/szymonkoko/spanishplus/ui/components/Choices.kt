package io.github.szymonkoko.spanishplus.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.ui.theme.Sizes
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

/** One of several answers. The radio button shows the choice, so it does not depend on the color. */
@Composable
fun RadioRow(
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    label: @Composable () -> Unit,
) = Tile(
    selected = selected,
    modifier = Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .selectable(selected = selected, enabled = enabled, onClick = onClick, role = Role.RadioButton),
) {
    Row(
        modifier = Modifier.heightIn(min = Sizes.button).padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            // The learner still compares the choice with the solution after the answer is checked.
            colors = RadioButtonDefaults.colors(
                disabledSelectedColor = MaterialTheme.colorScheme.primary,
                disabledUnselectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        label()
    }
}

/** The background and border shared by everything that can be picked. */
@Composable
fun Tile(selected: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLowest,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(Sizes.border, if (selected) colors.primary else colors.outline),
        content = content,
    )
}

/** Session lengths side by side. The chosen one has a check mark. */
@Composable
fun MinutesPicker(
    options: List<Int>,
    selected: Int?,
    @StringRes labelRes: Int,
    onSelect: (Int) -> Unit,
) = Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    val columns = if (isLargeFont()) 2 else 3
    options.chunked(columns).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            row.forEach { minutes ->
                val chosen = minutes == selected
                Tile(
                    selected = chosen,
                    modifier = Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.medium)
                        .selectable(selected = chosen, onClick = { onSelect(minutes) }, role = Role.RadioButton),
                ) {
                    Row(
                        modifier = Modifier.heightIn(min = Sizes.button).padding(Spacing.sm),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (chosen) {
                            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(Sizes.buttonIcon))
                            Spacer(Modifier.width(Spacing.xs))
                        }
                        AppText(
                            text = stringResource(labelRes, minutes),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            repeat(columns - row.size) { Box(Modifier.weight(1f)) }
        }
    }
}
