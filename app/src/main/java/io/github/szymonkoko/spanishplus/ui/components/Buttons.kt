package io.github.szymonkoko.spanishplus.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import io.github.szymonkoko.spanishplus.ui.theme.Sizes
import io.github.szymonkoko.spanishplus.ui.theme.Spacing

/** The one thing to do next. At most one on a screen, as wide as the content. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) = Button(
    onClick = onClick,
    modifier = modifier.fillMaxWidth().heightIn(min = Sizes.button),
    enabled = enabled,
    shape = MaterialTheme.shapes.extraLarge,
    // Readable also before there is an answer to check.
    colors = ButtonDefaults.buttonColors(
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ),
    contentPadding = buttonPadding(),
) { Label(text) }

/** Another way on, as good as the primary one. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
) = OutlinedButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = Sizes.button),
    shape = MaterialTheme.shapes.extraLarge,
    border = BorderStroke(Sizes.border, MaterialTheme.colorScheme.outline),
    contentPadding = buttonPadding(),
) { Label(text, iconRes) }

/** An action on the content next to it, such as playing a clip. */
@Composable
fun TonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes iconRes: Int? = null) =
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = Sizes.touchTarget),
        shape = MaterialTheme.shapes.extraLarge,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        contentPadding = buttonPadding(),
    ) { Label(text, iconRes) }

/** A way out or a small change. Its text lines up with the text around it. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = TextButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = Sizes.touchTarget),
    shape = MaterialTheme.shapes.extraLarge,
    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.sm),
) { Label(text) }

/** Two buttons side by side on a small screen need the room, or a large font breaks a word in the middle. */
@Composable
private fun buttonPadding() = PaddingValues(
    horizontal = if (isLargeFont()) Spacing.md else Spacing.xl,
    vertical = Spacing.sm,
)

@Composable
private fun RowScope.Label(text: String, @DrawableRes iconRes: Int? = null) {
    if (iconRes != null) {
        Icon(painterResource(iconRes), contentDescription = null, Modifier.size(Sizes.buttonIcon))
        Spacer(Modifier.width(Spacing.sm))
    }
    AppText(text, Modifier.weight(1f, fill = false), textAlign = TextAlign.Center)
}
