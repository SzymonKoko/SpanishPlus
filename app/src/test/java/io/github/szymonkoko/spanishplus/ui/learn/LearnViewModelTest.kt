package io.github.szymonkoko.spanishplus.ui.learn

import io.github.szymonkoko.spanishplus.domain.content.Skill.VOCABULARY
import io.github.szymonkoko.spanishplus.domain.placement.FakeContentRepository
import io.github.szymonkoko.spanishplus.domain.placement.FakePlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import io.github.szymonkoko.spanishplus.domain.placement.testCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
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
        val viewModel = LearnViewModel(FakeContentRepository(catalog), repository)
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
}
