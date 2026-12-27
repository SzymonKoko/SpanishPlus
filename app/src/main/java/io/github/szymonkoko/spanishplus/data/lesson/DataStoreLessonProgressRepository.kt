package io.github.szymonkoko.spanishplus.data.lesson

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

val Context.lessonProgressDataStore: DataStore<LessonProgress> by dataStore(
    fileName = "lesson_progress.json",
    serializer = LessonProgressSerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { LessonProgress() },
)

class DataStoreLessonProgressRepository(
    private val dataStore: DataStore<LessonProgress>,
) : LessonProgressRepository {

    override val progress: Flow<LessonProgress> = dataStore.data
        .catch { error -> if (error is IOException) emit(LessonProgress()) else throw error }

    override suspend fun add(new: LessonProgress) {
        dataStore.updateData { it + new }
    }
}

internal object LessonProgressSerializer : Serializer<LessonProgress> {
    // A field added by a newer app version must not wipe the learner's data after a downgrade.
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = LessonProgress()

    override suspend fun readFrom(input: InputStream): LessonProgress = try {
        json.decodeFromString(input.readBytes().decodeToString())
    } catch (error: SerializationException) {
        throw CorruptionException("Lesson progress is not readable", error)
    }

    override suspend fun writeTo(t: LessonProgress, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}
