package io.github.szymonkoko.spanishplus

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.content.CefrLevel
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.CourseUnit
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.learningPath
import io.github.szymonkoko.spanishplus.ui.learn.LearnScreen
import io.github.szymonkoko.spanishplus.ui.learn.LearnUiState
import io.github.szymonkoko.spanishplus.ui.theme.SpanishPlusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The learning path of a course as long as the planned one: 70 units with 4 lessons each. */
@RunWith(AndroidJUnit4::class)
class LearnScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val catalog = course()
    private var start by mutableStateOf("lesson.201")

    private fun course(): ContentCatalog {
        val levels = CefrLevel.entries
        val units = List(70) { unit ->
            CourseUnit("unit.$unit", "Dział $unit", levels[unit * levels.size / 70], List(4) { "lesson.${unit * 4 + it + 1}" })
        }
        return ContentCatalog(
            spanishLocale = "es-ES",
            topics = emptyList(),
            units = units,
            vocabulary = emptyList(),
            phrases = emptyList(),
            sentences = emptyList(),
            grammarNotes = emptyList(),
            dialogues = emptyList(),
            exercises = emptyList(),
            // The missing word keeps every lesson open.
            lessons = units.flatMap { unit ->
                unit.lessons.map { Lesson(it, "Temat ${it.removePrefix("lesson.")}", unit.cefr, emptyList(), listOf("word.missing"), emptyList()) }
            },
            audioClips = emptyList(),
            placement = emptyList(),
        )
    }

    private fun text(@StringRes id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun lesson(number: Int) = hasText("Temat $number", substring = true)

    private fun show() = compose.setContent {
        SpanishPlusTheme {
            LearnScreen(
                state = LearnUiState(learningPath(catalog, PlacementState(startLessonId = start)), testTaken = false),
                saveFailure = null,
                onOpenLesson = {},
                onStartFrom = { start = it },
                onLessonSkippedChange = { _, _ -> },
                onTakeTest = {},
            )
        }
    }

    @Test
    fun thePathOpensAtTheNextLessonAndFollowsIt() {
        show()
        compose.onNode(hasText(text(R.string.path_status_next)) and lesson(201)).assertIsDisplayed()
        compose.onNode(hasText(text(R.string.path_start_lesson))).assertIsDisplayed()
        // Only what is on the screen exists, whatever the length of the course is.
        val drawn = compose.onAllNodes(hasText("Temat", substring = true)).fetchSemanticsNodes().size
        assertTrue("$drawn lessons are drawn", drawn in 1..10)

        compose.runOnUiThread { start = "lesson.62" }
        compose.onNode(hasText(text(R.string.path_status_next)) and lesson(62)).assertIsDisplayed()
    }

    @Test
    fun theNextLessonIsShownAlsoWhenItsUnitWasClosedBefore() {
        show()
        // Lesson 201 is in unit 50, and lesson 205 in unit 51.
        fun header(unit: Int, @StringRes state: Int) = hasText("Dział $unit") and hasStateDescription(text(state))
        val list = compose.onNode(hasScrollAction())
        repeat(2) {
            list.performScrollToNode(header(51, if (it == 0) R.string.unit_collapsed else R.string.unit_expanded))
            compose.onNode(hasText("Dział 51") and isHeading()).performClick()
        }
        list.performScrollToNode(header(50, R.string.unit_expanded))
        compose.onNode(header(50, R.string.unit_expanded)).performClick()
        compose.onNode(lesson(201)).assertDoesNotExist()

        for (next in listOf(205, 202)) {
            compose.runOnUiThread { start = "lesson.$next" }
            compose.onNode(hasText(text(R.string.path_status_next)) and lesson(next)).assertIsDisplayed()
        }
    }

    @Test
    fun everyLevelAndUnitCanBeReachedAndAnotherUnitOpened() {
        show()
        val list = compose.onNode(hasScrollAction())
        list.performScrollToIndex(0)
        CefrLevel.entries.forEach { level ->
            list.performScrollToNode(hasText(text(R.string.path_level, level.name.replace("PRE_A1", "Pre-A1"))))
        }
        // What a screen reader needs: a heading that can be tapped and says whether it is open.
        val unit = hasText("Dział 3") and hasStateDescription(text(R.string.unit_collapsed)) and
            isHeading() and hasClickAction()
        list.performScrollToIndex(0)
        list.performScrollToNode(unit)
        compose.onNode(unit).performClick()
        list.performScrollToNode(lesson(14))
        compose.onNode(hasText("Dział 3") and hasStateDescription(text(R.string.unit_expanded))).assertExists()

        list.performScrollToNode(hasContentDescription("${text(R.string.path_start_here)}: Temat 14"))
        compose.onNode(hasContentDescription("${text(R.string.path_start_here)}: Temat 14")).performClick()
        assertEquals("lesson.14", start)
        compose.onNode(hasText(text(R.string.path_status_next)) and lesson(14)).assertIsDisplayed()
    }
}
