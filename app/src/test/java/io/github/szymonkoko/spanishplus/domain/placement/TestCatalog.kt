package io.github.szymonkoko.spanishplus.domain.placement

import io.github.szymonkoko.spanishplus.domain.content.CefrLevel
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.content.CourseUnit
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Language
import io.github.szymonkoko.spanishplus.domain.content.Lesson
import io.github.szymonkoko.spanishplus.domain.content.Skill
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * A path of "lesson.1", "lesson.2", and so on. Each argument lists the skills of the questions in one
 * lesson, with IDs like "exercise.1-vocabulary". The first two lessons are Pre-A1. The first choice is correct.
 * Every lesson is a unit of its own.
 */
internal fun testCatalog(vararg lessons: List<Skill>): ContentCatalog {
    fun level(index: Int) = if (index < 2) CefrLevel.PRE_A1 else CefrLevel.A1
    val exercises = lessons.mapIndexed { index, skills ->
        skills.map { skill ->
            Exercise(
                id = "exercise.${index + 1}-${skill.name.lowercase()}",
                cefr = level(index),
                topics = emptyList(),
                skill = skill,
                practises = emptyList(),
                payload = ExercisePayload.MultipleChoice(
                    promptPl = "Pytanie",
                    choicesLanguage = Language.POLISH,
                    choices = listOf("dobrze", "źle", "też źle"),
                    correctIndex = 0,
                ),
            )
        }
    }
    return ContentCatalog(
        spanishLocale = "es-ES",
        topics = emptyList(),
        units = List(lessons.size) { CourseUnit("unit.${it + 1}", "Dział ${it + 1}", level(it), listOf("lesson.${it + 1}")) },
        vocabulary = emptyList(),
        phrases = emptyList(),
        sentences = emptyList(),
        grammarNotes = emptyList(),
        dialogues = emptyList(),
        exercises = exercises.flatten(),
        lessons = exercises.mapIndexed { index, own ->
            Lesson("lesson.${index + 1}", "Lekcja ${index + 1}", level(index), emptyList(), emptyList(), own.map { it.id })
        },
        audioClips = emptyList(),
        placement = exercises.flatten().map { it.id },
    )
}

/** [count] lessons with enough questions for the adaptive test: "exercise.1-vocabulary" to "exercise.1-listening". */
internal fun testCourse(count: Int): ContentCatalog = testCatalog(*Array(count) { Skill.entries })

internal class FakeContentRepository(private val catalog: ContentCatalog) : ContentRepository {
    override suspend fun catalog() = catalog
}

internal class FakePlacementRepository(initial: PlacementState = PlacementState()) : PlacementRepository {
    override val state = MutableStateFlow(initial)

    /** Unlocked by default. Lock it to hold writes back, like a slow disk. */
    val writes = Mutex()

    /** Thrown by every write while it is set, like a full disk. */
    var writeError: Exception? = null

    var answersSaved = 0
        private set

    override suspend fun saveAnswers(answers: Map<String, Boolean>) = writes.withLock {
        writeError?.let { throw it }
        answersSaved++
        state.value = state.value.copy(answers = answers, adaptive = true)
    }

    override suspend fun startFrom(lessonId: String) = writes.withLock {
        writeError?.let { throw it }
        state.value = state.value.copy(
            startLessonId = lessonId,
            skippedLessonIds = state.value.skippedLessonIds - lessonId,
        )
    }

    override suspend fun setLessonSkipped(lessonId: String, skipped: Boolean) {
        writeError?.let { throw it }
        val current = state.value.skippedLessonIds
        state.value = state.value.copy(skippedLessonIds = if (skipped) current + lessonId else current - lessonId)
    }
}
