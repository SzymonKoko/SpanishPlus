package io.github.szymonkoko.spanishplus.data.lesson

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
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

class DataStoreLessonProgressRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "lesson_progress.json") }
    private val some = LessonProgress(
        introduced = setOf("word.agua"),
        results = mapOf("exercise.a" to Outcome.CORRECT, "exercise.b" to Outcome.ACCENT_SLIP, "word.agua" to Outcome.WRONG),
    )

    /** Opens the store like one app process would, and closes it afterwards. */
    private suspend fun <T> withRepository(block: suspend (DataStoreLessonProgressRepository) -> T): T {
        val job = Job()
        val store = DataStoreFactory.create(
            serializer = LessonProgressSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { LessonProgress() },
            scope = CoroutineScope(Dispatchers.IO + job),
        ) { file }
        return try {
            block(DataStoreLessonProgressRepository(store))
        } finally {
            job.cancelAndJoin()
        }
    }

    private suspend fun reopened() = withRepository { it.progress.first() }

    @Test
    fun `progress is empty at first and survives reopening the store`() = runTest {
        assertEquals(LessonProgress(), reopened())
        withRepository { it.add(some) }
        assertEquals(some, reopened())
    }

    /** In memory, because DataStore cannot replace an existing file in JVM tests on Windows. */
    @Test
    fun `new progress is added to the stored one`() = runTest {
        val repository = DataStoreLessonProgressRepository(
            object : DataStore<LessonProgress> {
                override val data = MutableStateFlow(some)
                override suspend fun updateData(transform: suspend (t: LessonProgress) -> LessonProgress) =
                    transform(data.value).also { data.value = it }
            },
        )
        val newer = LessonProgress(setOf("word.pan"), mapOf("exercise.a" to Outcome.WRONG))
        repository.add(newer)
        assertEquals(some + newer, repository.progress.first())
    }

    @Test
    fun `the stored names are stable and a field from a newer app version is ignored`() = runTest {
        file.writeText(
            """{"introduced":["word.agua"],"results":{"exercise.a":"correct","exercise.b":"accent-slip",""" +
                """"word.agua":"wrong"},"addedLater":[1]}""",
        )
        assertEquals(some, reopened())
    }

    @Test
    fun `a damaged or unreadable store falls back to no progress`() = runTest {
        file.writeText("""{"introduced":""")
        assertEquals(LessonProgress(), reopened())
        val broken = object : DataStore<LessonProgress> {
            override val data: Flow<LessonProgress> = flow { throw IOException("unreadable") }
            override suspend fun updateData(transform: suspend (t: LessonProgress) -> LessonProgress) = error("not used")
        }
        assertEquals(LessonProgress(), DataStoreLessonProgressRepository(broken).progress.first())
    }
}
