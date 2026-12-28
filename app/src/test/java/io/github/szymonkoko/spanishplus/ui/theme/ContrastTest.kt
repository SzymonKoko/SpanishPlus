package io.github.szymonkoko.spanishplus.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Measures every pair of colors that the app puts together, with the WCAG 2.2 AA limits. */
class ContrastTest {
    private class Pair(val name: String, val front: Color, val back: Color)

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    private fun assertContrast(theme: String, atLeast: Float, pairs: List<Pair>) {
        val tooLow = pairs.filter { contrast(it.front, it.back) < atLeast }
            .map { "$theme, ${it.name}: ${contrast(it.front, it.back)}" }
        assertTrue("below $atLeast: $tooLow", tooLow.isEmpty())
    }

    private fun texts(colors: ColorScheme, extended: ExtendedColors) = with(colors) {
        listOf(
            Pair("text on the page", onBackground, background),
            Pair("text on a card", onSurface, surfaceContainerLowest),
            Pair("text on the navigation bar", onSurface, surfaceContainer),
            Pair("text on a letter key", onSurface, surfaceContainerHigh),
            Pair("text on a highlighted card", onPrimaryContainer, primaryContainer),
            Pair("text on a right answer", onSurface, extended.successContainer),
            Pair("text on an answer to try again", onSurface, extended.retryContainer),
            Pair("text on an error", onErrorContainer, errorContainer),
            Pair("note on the page", onSurfaceVariant, background),
            Pair("note on a card", onSurfaceVariant, surfaceContainerLowest),
            Pair("note on the navigation bar", onSurfaceVariant, surfaceContainer),
            Pair("note on a highlighted card", onSurfaceVariant, primaryContainer),
            Pair("note on a right answer", onSurfaceVariant, extended.successContainer),
            Pair("note on an answer to try again", onSurfaceVariant, extended.retryContainer),
            Pair("disabled button", onSurfaceVariant, surfaceContainerHigh),
            Pair("primary button", onPrimary, primary),
            Pair("text button on the page", primary, background),
            Pair("text button on a card", primary, surfaceContainerLowest),
            Pair("text button on a highlighted card", primary, primaryContainer),
            Pair("heading of a right answer", extended.success, extended.successContainer),
            Pair("heading of an answer to try again", extended.retry, extended.retryContainer),
            Pair("error on the page", error, background),
        )
    }

    /** Icons, borders of things to tap, and progress. */
    private fun graphics(colors: ColorScheme, extended: ExtendedColors) = with(colors) {
        listOf(
            Pair("border on the page", outline, background),
            Pair("border around a card color", outline, surfaceContainerLowest),
            Pair("border of a chosen tile", primary, primaryContainer),
            Pair("selected tab", primary, surfaceContainer),
            Pair("progress on the page", extended.fruit, background),
            Pair("progress on a card", extended.fruit, surfaceContainerLowest),
            Pair("oranges on a highlighted card", extended.fruit, primaryContainer),
            Pair("progress on its track", extended.fruit, surfaceContainerHigh),
        )
    }

    @Test
    fun `text is readable in both themes`() {
        assertContrast("light", 4.5f, texts(LightColors, LightExtendedColors))
        assertContrast("dark", 4.5f, texts(DarkColors, DarkExtendedColors))
    }

    @Test
    fun `icons, borders and progress are visible in both themes`() {
        assertContrast("light", 3f, graphics(LightColors, LightExtendedColors))
        assertContrast("dark", 3f, graphics(DarkColors, DarkExtendedColors))
    }
}
