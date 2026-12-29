package io.github.szymonkoko.spanishplus.data.placement

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementState
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

val Context.placementDataStore: DataStore<PlacementState> by dataStore(
    fileName = "placement.json",
    serializer = PlacementStateSerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { PlacementState() },
)

class DataStorePlacementRepository(
    private val dataStore: DataStore<PlacementState>,
) : PlacementRepository {

    override val state: Flow<PlacementState> = dataStore.data
        .catch { error -> if (error is IOException) emit(PlacementState()) else throw error }

    override suspend fun saveAnswers(answers: Map<String, Boolean>) {
        dataStore.updateData { it.copy(answers = answers, adaptive = true) }
    }

    override suspend fun startFrom(lessonId: String) {
        dataStore.updateData {
            it.copy(startLessonId = lessonId, skippedLessonIds = it.skippedLessonIds - lessonId)
        }
    }

    override suspend fun setLessonSkipped(lessonId: String, skipped: Boolean) {
        dataStore.updateData {
            it.copy(
                skippedLessonIds =
                    if (skipped) it.skippedLessonIds + lessonId else it.skippedLessonIds - lessonId,
            )
        }
    }
}

internal object PlacementStateSerializer : Serializer<PlacementState> {
    // A field added by a newer app version must not wipe the learner's data after a downgrade.
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = PlacementState()

    override suspend fun readFrom(input: InputStream): PlacementState = try {
        json.decodeFromString(input.readBytes().decodeToString())
    } catch (error: SerializationException) {
        throw CorruptionException("Placement data is not readable", error)
    }

    override suspend fun writeTo(t: PlacementState, output: OutputStream) {
        output.write(json.encodeToString(t).encodeToByteArray())
    }
}
