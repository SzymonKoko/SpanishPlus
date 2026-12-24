package io.github.szymonkoko.spanishplus.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class TopLevelDestinationTest {
    @Test
    fun `shell exposes the five destinations in order, starting at home`() {
        assertEquals(
            listOf("home", "learn", "review", "progress", "settings"),
            TopLevelDestination.entries.map { it.route },
        )
        assertEquals(TopLevelDestination.HOME, TopLevelDestination.START)
    }
}
