package io.github.szymonkoko.spanishplus.data.content

import io.github.szymonkoko.spanishplus.data.lesson.LessonProgressSerializer
import io.github.szymonkoko.spanishplus.data.placement.PlacementStateSerializer
import io.github.szymonkoko.spanishplus.domain.content.ContentItem
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.bundledCatalog
import io.github.szymonkoko.spanishplus.domain.lesson.completedLessons
import io.github.szymonkoko.spanishplus.domain.placement.PathStatus
import io.github.szymonkoko.spanishplus.domain.placement.StartReason
import io.github.szymonkoko.spanishplus.domain.placement.evaluatePlacement
import io.github.szymonkoko.spanishplus.domain.placement.learningPath
import io.github.szymonkoko.spanishplus.domain.review.canBeReviewed
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What learners have on their phones refers to content by ID, so released IDs may never disappear. */
class ReleasedContentTest {
    private val catalog = bundledCatalog

    /** Files as the app wrote them before units, higher levels, and the adaptive test (commit 589d91b). */
    private fun stored(name: String) = File("src/test/resources/stored-by-589d91b/$name").inputStream()

    @Test
    fun `every released ID still exists`() {
        val current = (catalog.items.map(ContentItem::id) + catalog.units.map { it.id }).toSet()
        val released = File("src/test/resources/released-ids.txt").readLines().filter { it.isNotBlank() }
        assertTrue(released.size >= 375)
        assertEquals(emptyList<String>(), released - current)
    }

    @Test
    fun `placement from the earlier version keeps the start, the skipped lesson, and the suggestion`() = runTest {
        val placement = PlacementStateSerializer.readFrom(stored("placement.json"))
        assertFalse(placement.adaptive)
        assertEquals(17, placement.answers.size)

        val result = evaluatePlacement(catalog, placement)
        assertEquals("lesson.verbs-regular" to StartReason.GAP, result.suggestedStart.id to result.reason)
        val path = learningPath(catalog, placement)
        assertEquals("lesson.food-cafe", path.next?.id)
        assertEquals("lesson.verbs-regular", path.otherSuggestion?.id)
        assertEquals(listOf("lesson.objects-at-home"), path.steps.filter { it.status == PathStatus.SKIPPED }.map { it.lesson.id })
        assertEquals(8, path.steps.count { it.status == PathStatus.BEFORE_START })
    }

    @Test
    fun `lesson progress from the earlier version keeps every lesson and every word`() = runTest {
        val progress = LessonProgressSerializer.readFrom(stored("lesson_progress.json"))
        val statuses = learningPath(catalog, PlacementStateSerializer.readFrom(stored("placement.json")), progress)
            .steps.associate { it.lesson.id to it.lessonStatus }
        assertEquals(LessonStatus.COMPLETED, statuses["lesson.introductions-greetings"])
        assertEquals(LessonStatus.STARTED, statuses["lesson.introductions-about-me"])
        assertEquals(setOf("lesson.introductions-greetings"), completedLessons(catalog, progress))
        assertEquals(emptyList<String>(), (progress.introduced + progress.results.keys).filter { catalog.item(it) == null })
        assertTrue(progress.introduced.any(catalog::canBeReviewed))
    }
}
