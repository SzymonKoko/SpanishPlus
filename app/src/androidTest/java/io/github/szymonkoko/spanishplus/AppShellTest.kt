package io.github.szymonkoko.spanishplus

import android.Manifest
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.ui.navigation.TopLevelDestination
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppShellTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val titles = mapOf(
        TopLevelDestination.HOME to R.string.home_title,
        TopLevelDestination.LEARN to R.string.learn_title,
        TopLevelDestination.REVIEW to R.string.review_title,
        TopLevelDestination.PROGRESS to R.string.progress_title,
        TopLevelDestination.SETTINGS to R.string.settings_title,
    )

    private fun text(@StringRes id: Int) = compose.activity.getString(id)

    private fun tab(destination: TopLevelDestination) = compose.onNode(
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and hasText(text(destination.labelRes)),
    )

    private fun assertShowing(destination: TopLevelDestination) {
        compose.onNode(isHeading() and hasText(text(titles.getValue(destination)))).assertIsDisplayed()
        tab(destination).assertIsSelected()
    }

    @Test
    fun everyTopLevelDestinationIsReachable() {
        assertShowing(TopLevelDestination.HOME)
        (TopLevelDestination.entries.drop(1) + TopLevelDestination.HOME).forEach { destination ->
            tab(destination).performClick()
            assertShowing(destination)
        }
    }

    @Test
    fun backReturnsToHomeFromAnyTab() {
        tab(TopLevelDestination.LEARN).performClick()
        tab(TopLevelDestination.PROGRESS).performClick()
        pressBack()
        assertShowing(TopLevelDestination.HOME)
    }

    @Test
    fun selectedTabSurvivesActivityRecreation() {
        tab(TopLevelDestination.REVIEW).performClick()
        compose.activityRule.scenario.recreate()
        assertShowing(TopLevelDestination.REVIEW)
    }

    @Test
    fun appDoesNotRequestInternetAccess() {
        val info = compose.activity.packageManager
            .getPackageInfo(compose.activity.packageName, PackageManager.GET_PERMISSIONS)
        assertFalse(Manifest.permission.INTERNET in info.requestedPermissions.orEmpty())
    }
}
