package io.github.szymonkoko.spanishplus.ui.learn

import io.github.szymonkoko.spanishplus.domain.content.Skill.VOCABULARY
import io.github.szymonkoko.spanishplus.domain.lesson.FakeLessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.placement.FakeContentRepository
import io.github.szymonkoko.spanishplus.domain.placement.FakePlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.testCatalog
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LearnViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `skipping, restoring, and moving the start update the path`() = runTest {
        val repository = FakePlacementRepository(PlacementState(startLessonId = "lesson.1"))
        val catalog = testCatalog(listOf(VOCABULARY), listOf(VOCABULARY), listOf(VOCABULARY))
        val viewModel = LearnViewModel(FakeContentRepository(catalog), repository, FakeLessonProgressRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        fun next() = viewModel.uiState.value?.path?.next?.id
        assertEquals("lesson.1", next())

        viewModel.onLessonSkippedChange("lesson.1", true)
        assertEquals("lesson.2", next())
        viewModel.onLessonSkippedChange("lesson.1", false)
        assertEquals("lesson.1", next())
        viewModel.onStartFrom("lesson.3")
        assertEquals("lesson.3", next())
    }

    @Test
    fun `a failed save keeps the path and can be retried`() = runTest {
        val repository = FakePlacementRepository(PlacementState(startLessonId = "lesson.1"))
        val catalog = testCatalog(listOf(VOCABULARY), listOf(VOCABULARY), listOf(VOCABULARY))
        val viewModel = LearnViewModel(FakeContentRepository(catalog), repository, FakeLessonProgressRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        fun next() = viewModel.uiState.value?.path?.next?.id
        val changes = listOf<Pair<String, () -> Unit>>(
            "lesson.2" to { viewModel.onLessonSkippedChange("lesson.1", true) },
            "lesson.3" to { viewModel.onStartFrom("lesson.3") },
        )

        changes.forEach { (expectedNext, change) ->
            val before = next()
            repository.writeError = IOException("No space left on device")
            change()
            assertEquals(before, next())
            assertNotNull(viewModel.saveFailure.value)

            repository.writeError = null
            change()
            assertEquals(expectedNext, next())
            assertNull(viewModel.saveFailure.value)
        }
    }
}
