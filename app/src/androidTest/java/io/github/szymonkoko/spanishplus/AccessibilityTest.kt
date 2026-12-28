package io.github.szymonkoko.spanishplus

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.TextItem
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase
import io.github.szymonkoko.spanishplus.domain.lesson.esWithArticle
import io.github.szymonkoko.spanishplus.ui.SpanishPlusNavigationBar
import io.github.szymonkoko.spanishplus.ui.audio.LocalSpeechPlayer
import io.github.szymonkoko.spanishplus.ui.components.OrangeProgress
import io.github.szymonkoko.spanishplus.ui.components.ProgressBar
import io.github.szymonkoko.spanishplus.ui.lesson.LessonStep
import io.github.szymonkoko.spanishplus.ui.lesson.LessonUiState
import io.github.szymonkoko.spanishplus.ui.lesson.stepContent
import io.github.szymonkoko.spanishplus.ui.navigation.TopLevelDestination
import io.github.szymonkoko.spanishplus.ui.theme.SpanishPlusTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** What a screen reader hears, and what fits at the largest font. */
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val catalog = runBlocking { targetApp.contentRepository.catalog() }

    private inline fun <reified T : ExercisePayload> exercise(): Pair<String, T> =
        catalog.exercises.first { it.payload is T }.let { it.id to it.payload as T }

    private fun text(@StringRes id: Int, vararg args: Any) = compose.activity.getString(id, *args)

    private fun show(fontScale: Float = 1f, size: DpSize? = null, content: @Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalSpeechPlayer provides targetApp.speechPlayer,
                LocalDensity provides Density(density, fontScale),
            ) {
                SpanishPlusTheme {
                    Box(if (size == null) Modifier else Modifier.requiredSize(size)) { content() }
                }
            }
        }
    }

    @Composable
    private fun Step(exercise: String) {
        val activity = Activity(exercise, SessionPhase.INPUT, Activity.Kind.PRACTISE)
        val state = LessonUiState.Step(
            position = 0,
            total = 1,
            activity = activity,
            content = stepContent(catalog, activity, seed = 1),
            answer = null,
            evaluation = null,
            explanationPl = null,
            spanishLocale = catalog.spanishLocale,
            unsaved = false,
        )
        LessonStep(state, saveFailure = null, onAnswer = {}, onNext = {}, onStop = {})
    }

    private fun click(label: String) {
        compose.onNode(hasText(label) and hasClickAction()).performScrollTo().performClick()
    }

    private fun layoutOf(label: String): TextLayoutResult {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(label), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single()
    }

    /** A line may end only after a space. */
    private fun assertNoBrokenWord(label: String) {
        val layout = layoutOf(label)
        (0 until layout.lineCount - 1).forEach { line ->
            val end = layout.getLineEnd(line)
            assertTrue("$label breaks at $end", label[end - 1].isWhitespace())
        }
    }

    @Test
    fun recallRatingsDoNotBreakWordsAtTheLargestFont() {
        show(fontScale = 2f, size = DpSize(360.dp, 600.dp)) { Step(exercise<ExercisePayload.RecallCard>().first) }
        compose.onNode(hasText(text(R.string.exercise_recall_show))).performClick()
        listOf(
            R.string.exercise_recall_again,
            R.string.exercise_recall_hard,
            R.string.exercise_recall_good,
            R.string.exercise_recall_easy,
        ).forEach { assertNoBrokenWord(text(it)) }
    }

    @Test
    fun navigationLabelsAreWholeAtTheLargestFont() {
        show(fontScale = 2f, size = DpSize(360.dp, 200.dp)) { SpanishPlusNavigationBar(rememberNavController()) }
        TopLevelDestination.entries.forEach { destination ->
            val label = text(destination.labelRes)
            val layout = layoutOf(label)
            assertEquals(label, 1, layout.lineCount)
            assertFalse(label, layout.hasVisualOverflow)
        }
    }

    /** A window can have no width for a moment while it opens. */
    @Test
    fun partsThatMeasureTheirWidthAcceptNone() {
        show(size = DpSize(0.dp, 400.dp)) {
            Column {
                OrangeProgress(0.5f)
                ProgressBar(0.5f)
                SpanishPlusNavigationBar(rememberNavController())
            }
        }
        compose.onNode(hasText(text(TopLevelDestination.HOME.labelRes)), useUnmergedTree = true).assertExists()
    }

    @Test
    fun spanishLettersNeedNoScrollingAtTheLargestFont() {
        // The space that a keyboard leaves on a phone of a common size.
        show(fontScale = 2f, size = DpSize(360.dp, 400.dp)) { Step(exercise<ExercisePayload.Cloze>().first) }
        listOf("á", "é", "í", "ó", "ú", "ñ").forEach { compose.onNode(hasText(it)).assertIsDisplayed() }
        compose.onNode(hasText(text(R.string.lesson_check))).assertIsDisplayed()
    }

    @Test
    fun aMatchedTileSaysWhatItIsMatchedWith() {
        val (id, matching) = exercise<ExercisePayload.Matching>()
        val item = catalog.item(matching.itemIds.first()) as TextItem
        show { Step(id) }
        click(item.esWithArticle)
        compose.onNode(hasText(item.esWithArticle) and hasClickAction())
            .assert(hasStateDescription(text(R.string.exercise_matching_selected)))
        click(item.pl)
        compose.onNode(hasText(item.esWithArticle) and hasClickAction())
            .assert(hasStateDescription(text(R.string.exercise_matching_paired, 1, item.pl)))
        compose.onNode(hasText(item.pl) and hasClickAction())
            .assert(hasStateDescription(text(R.string.exercise_matching_paired, 1, item.esWithArticle)))
    }

    @Test
    fun theWholeSentenceIsAnnouncedWhileItIsBuilt() {
        val (id, ordering) = exercise<ExercisePayload.SentenceOrdering>()
        show { Step(id) }
        val label = text(R.string.exercise_ordering_sentence)
        // Without a text from the start, TalkBack does not notice the first word.
        compose.onNode(hasText("$label ${text(R.string.exercise_ordering_empty)}")).assertExists()
        val words = ordering.tokens.distinct().take(2)
        words.forEach(::click)
        compose.onNode(hasText("$label ${words.joinToString(" ")}"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
    }

    @Test
    fun polishAndSpanishTextsAreMarkedWithTheirLanguage() {
        val (id, cloze) = exercise<ExercisePayload.Cloze>()
        show { Step(id) }
        fun languageOf(label: String) = compose.onNode(hasText(label)).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text).orEmpty().single()
            .spanStyles.single().item.localeList?.single()?.language
        assertEquals("es", languageOf(cloze.textEs))
        assertEquals("pl", languageOf(cloze.pl))
        assertEquals("pl", languageOf(text(R.string.exercise_cloze)))
    }
}
