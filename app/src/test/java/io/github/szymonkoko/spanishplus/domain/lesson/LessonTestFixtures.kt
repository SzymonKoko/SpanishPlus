package io.github.szymonkoko.spanishplus.domain.lesson

import io.github.szymonkoko.spanishplus.data.content.ContentLoader
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow

/** The content that ships with the app. Read once, because every test only reads it. */
internal val bundledCatalog: ContentCatalog by lazy {
    ContentLoader { File("src/main/assets", it).inputStream() }.load()
}

internal fun lesson(id: String) = bundledCatalog.item("lesson.$id") as Lesson

internal fun correctAnswer(payload: ExercisePayload): Answer = when (payload) {
    is ExercisePayload.RecallCard -> Answer.SelfAssessed(RecallRating.GOOD)
    is ExercisePayload.Translation -> Answer.Typed(payload.acceptedAnswers.first())
    is ExercisePayload.Cloze -> Answer.Typed(payload.acceptedAnswers.first())
    is ExercisePayload.Matching -> Answer.Matched(payload.itemIds.associateWith { it })
    is ExercisePayload.SentenceOrdering -> Answer.Ordered(payload.tokens)
    is ExercisePayload.MultipleChoice -> Answer.Chosen(payload.correctIndex)
    is ExercisePayload.Listening -> Answer.Chosen(payload.correctIndex)
}

/** Everything in [lessons] shown and answered with [outcome]. */
internal fun completed(vararg lessons: Lesson, outcome: Outcome = Outcome.CORRECT) = LessonProgress(
    introduced = lessons.flatMap { it.newItems }.toSet(),
    results = lessons.flatMap { it.exercises }.associateWith { outcome },
)

internal class FakeLessonProgressRepository(initial: LessonProgress = LessonProgress()) : LessonProgressRepository {
    override val progress = MutableStateFlow(initial)

    /** Thrown by every write while it is set, like a full disk. */
    var writeError: Exception? = null

    override suspend fun add(new: LessonProgress) {
        writeError?.let { throw it }
        progress.value += new
    }
}
