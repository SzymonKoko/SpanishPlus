package io.github.szymonkoko.spanishplus.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import io.github.szymonkoko.spanishplus.ui.theme.Sizes
import io.github.szymonkoko.spanishplus.ui.theme.Spacing
import io.github.szymonkoko.spanishplus.ui.theme.extendedColors

/** What a card says. The text in it always says the same, so the color is never the only sign. */
enum class CardTone { PLAIN, HIGHLIGHT, SUCCESS, RETRY, ERROR }

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    tone: CardTone = CardTone.PLAIN,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = when (tone) {
            CardTone.PLAIN -> colors.surfaceContainerLowest
            CardTone.HIGHLIGHT -> colors.primaryContainer
            CardTone.SUCCESS -> MaterialTheme.extendedColors.successContainer
            CardTone.RETRY -> MaterialTheme.extendedColors.retryContainer
            CardTone.ERROR -> colors.errorContainer
        },
        contentColor = colors.onSurface,
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md), content = content)
    }
}

/** An icon in a circle. Decoration: the text next to it says the same. */
@Composable
fun IconBadge(
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) = Badge(modifier, container) {
    Icon(painterResource(iconRes), contentDescription = null, Modifier.size(Sizes.badgeIcon), tint = content)
}

@Composable
fun Badge(modifier: Modifier = Modifier, container: Color, content: @Composable () -> Unit) = Box(
    modifier = modifier.size(Sizes.badge).background(container, CircleShape),
    contentAlignment = Alignment.Center,
) { content() }

/** One fact with its icon. */
@Composable
fun InfoRow(@DrawableRes iconRes: Int, text: String, modifier: Modifier = Modifier) =
    InfoRow(iconRes, modifier) { Body(text) }

@Composable
fun InfoRow(@DrawableRes iconRes: Int, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    verticalAlignment = Alignment.CenterVertically,
) {
    IconBadge(iconRes)
    Column(Modifier.weight(1f), content = content)
}
