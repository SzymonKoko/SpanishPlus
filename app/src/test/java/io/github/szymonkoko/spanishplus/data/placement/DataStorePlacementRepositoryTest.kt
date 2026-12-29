package io.github.szymonkoko.spanishplus.data.placement

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStorePlacementRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "placement.json") }

    /** Opens the store like one app process would, and closes it afterwards. */
    private suspend fun <T> withRepository(block: suspend (DataStorePlacementRepository) -> T): T {
        val job = Job()
        val store = DataStoreFactory.create(
            serializer = PlacementStateSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { PlacementState() },
            scope = CoroutineScope(Dispatchers.IO + job),
        ) { file }
        return try {
            block(DataStorePlacementRepository(store))
        } finally {
            job.cancelAndJoin()
        }
    }

    private suspend fun reopened() = withRepository { it.state.first() }

    /**
     * Keeps the state in memory. DataStore cannot replace an existing file in JVM tests on Windows, so
     * only tests with a single write use a real file here. The emulator tests cover repeated writes.
     */
    private class InMemoryStore : DataStore<PlacementState> {
        override val data = MutableStateFlow(PlacementState())
        override suspend fun updateData(transform: suspend (t: PlacementState) -> PlacementState) =
            transform(data.value).also { data.value = it }
    }

    private val inMemory = DataStorePlacementRepository(InMemoryStore())

    @Test
    fun `first launch has no answers and no start`() = runTest {
        assertEquals(PlacementState(), reopened())
    }

    @Test
    fun `answers survive reopening the store`() = runTest {
        val answers = mapOf("exercise.a" to true, "exercise.b" to false)
        withRepository { it.saveAnswers(answers) }
        assertEquals(PlacementState(answers, adaptive = true), reopened())
    }

    @Test
    fun `the start survives reopening the store`() = runTest {
        withRepository { it.startFrom("lesson.b") }
        assertEquals(PlacementState(startLessonId = "lesson.b"), reopened())
    }

    @Test
    fun `skipped lessons survive reopening the store`() = runTest {
        withRepository { it.setLessonSkipped("lesson.c", skipped = true) }
        assertEquals(PlacementState(skippedLessonIds = setOf("lesson.c")), reopened())
    }

    @Test
    fun `a new attempt replaces the answers and keeps the chosen path`() = runTest {
        inMemory.saveAnswers(mapOf("exercise.a" to true))
        inMemory.startFrom("lesson.b")
        inMemory.setLessonSkipped("lesson.c", skipped = true)
        inMemory.saveAnswers(mapOf("exercise.b" to false))
        assertEquals(
            PlacementState(mapOf("exercise.b" to false), "lesson.b", setOf("lesson.c"), adaptive = true),
            inMemory.state.first(),
        )
    }

    @Test
    fun `a skipped lesson can be restored, also by starting from it`() = runTest {
        inMemory.setLessonSkipped("lesson.a", skipped = true)
        inMemory.setLessonSkipped("lesson.b", skipped = true)
        inMemory.setLessonSkipped("lesson.a", skipped = false)
        inMemory.startFrom("lesson.b")
        assertEquals(PlacementState(startLessonId = "lesson.b"), inMemory.state.first())
    }

    @Test
    fun `a field from a newer app version is ignored`() = runTest {
        file.writeText("""{"startLessonId":"lesson.b","addedLater":[1]}""")
        assertEquals(PlacementState(startLessonId = "lesson.b"), reopened())
    }

    @Test
    fun `a damaged file falls back to the first launch`() = runTest {
        file.writeText("""{"startLessonId":""")
        assertEquals(PlacementState(), reopened())
    }

    @Test
    fun `an unreadable store falls back to the first launch`() = runTest {
        val broken = object : DataStore<PlacementState> {
            override val data: Flow<PlacementState> = flow { throw IOException("unreadable") }
            override suspend fun updateData(transform: suspend (t: PlacementState) -> PlacementState) =
                error("not used")
        }
        assertEquals(PlacementState(), DataStorePlacementRepository(broken).state.first())
    }
}
