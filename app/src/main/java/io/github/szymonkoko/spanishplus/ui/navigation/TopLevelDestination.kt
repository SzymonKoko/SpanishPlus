package io.github.szymonkoko.spanishplus.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.szymonkoko.spanishplus.R

/** The bottom-bar destinations, in display order. */
enum class TopLevelDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
) {
    HOME("home", R.string.destination_home, R.drawable.ic_home),
    LEARN("learn", R.string.destination_learn, R.drawable.ic_learn),
    REVIEW("review", R.string.destination_review, R.drawable.ic_review),
    PROGRESS("progress", R.string.destination_progress, R.drawable.ic_progress),
    SETTINGS("settings", R.string.destination_settings, R.drawable.ic_settings),
    ;

    companion object {
        val START = HOME
    }
}
