package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.Exercise
import io.github.szymonkoko.spanishplus.domain.content.ExercisePayload
import io.github.szymonkoko.spanishplus.domain.content.Phrase
import io.github.szymonkoko.spanishplus.domain.content.VocabularyItem
import io.github.szymonkoko.spanishplus.domain.lesson.Activity
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgress
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.completedLessons
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.motivation.LearningRecord
import io.github.szymonkoko.spanishplus.domain.motivation.learningRecord
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.lesson.Session
import io.github.szymonkoko.spanishplus.domain.lesson.evaluate
import io.github.szymonkoko.spanishplus.domain.lesson.isComplete
import io.github.szymonkoko.spanishplus.domain.lesson.payloadOf
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.ReviewEvent
import io.github.szymonkoko.spanishplus.domain.review.ReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.domain.review.canBeReviewed
import io.github.szymonkoko.spanishplus.domain.review.reviewEvent
import io.github.szymonkoko.spanishplus.ui.components.LearnerDataSaver
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

/**
 * Moves through the steps of a session and saves every answer at once. A lesson and a review session
 * differ only in how they start and what they show at the end.
 */
abstract class SessionViewModel(
    private val progressRepository: LessonProgressRepository,
    private val reviewRepository: ReviewRepository,
    private val learningLog: LearningLogRepository,
    private val time: TimeSource,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    /** Survives rotation and process death. After the learner closes the app, stored progress is enough. */
    @Serializable
    protected data class State(
        /** Null means the daily goal. */
        val minutes: Int? = null,
        val session: Session? = null,
        val extraSeconds: Int = 0,
        /** Answers that could not be stored yet. They are sent again with the next save. */
        val unsaved: LessonProgress = LessonProgress(),
        /** The same for the review schedule. */
        val unsavedReviews: List<ReviewEvent> = emptyList(),
        /** The same for the daily goal, points, and statistics. */
        val unsavedRecords: List<LearningRecord> = emptyList(),
    ) {
        val hasUnsaved: Boolean
            get() = !unsaved.isEmpty || unsavedReviews.isNotEmpty() || unsavedRecords.isNotEmpty()
    }

    private val saver = LearnerDataSaver()
    val saveFailure: StateFlow<SaveFailure?> = saver.failure
    private var saving: Job? = null

    protected var state: State
        get() = restore(savedState[STATE])
        set(value) {
            savedState[STATE] = Json.encodeToString(value)
        }

    protected val states: Flow<State> = savedState.getStateFlow<String?>(STATE, null).map(::restore)

    /** Set as soon as there is something to show. */
    protected var catalog: ContentCatalog? = null

    init {
        // Answers that were not stored before Android closed the app.
        saveProgress()
    }

    /** Checks the answer. For a recall card the learner has already seen the solution, so the session moves on. */
    fun onAnswer(position: Int, answer: Answer) {
        val session = sessionAt(position) ?: return
        val activity = session.current ?: return
        val catalog = catalog ?: return
        val payload = payloadOf(catalog, activity) ?: return
        if (session.answer != null || !isComplete(payload, answer)) return

        val outcome = evaluate(catalog, payload, answer).outcome
        val answered = session.answered(answer, outcome)
        state = state.copy(session = if (payload is ExercisePayload.RecallCard) answered.next() else answered)
        val now = time.now()
        val record = learningRecord(catalog, activity, outcome, now)
        if (activity.retry) {
            // Only the correction counts, and only for the daily goal. The solution was just shown.
            if (record.correct) save(record = record)
            return
        }
        val recall = (payload as? ExercisePayload.RecallCard)?.let {
            val rating = (answer as? Answer.SelfAssessed)?.rating ?: RecallRating.AGAIN
            reviewEvent(it.itemId, now, rating)
        }
        save(record, LessonProgress(results = mapOf(activity.contentId to outcome)), recall)
    }

    /** Leaves a new item or the feedback on an answer. */
    fun onNext(position: Int) {
        val session = sessionAt(position) ?: return
        val activity = session.current ?: return
        val introduction = activity.kind == Activity.Kind.INTRODUCE
        if (!introduction && session.answer == null) return
        state = state.copy(session = session.next())
        if (!introduction) return
        val catalog = catalog ?: return
        val now = time.now()
        save(
            learningRecord(catalog, activity, outcome = null, now),
            LessonProgress(introduced = setOf(activity.contentId)),
            if (catalog.canBeReviewed(activity.contentId)) reviewEvent(activity.contentId, now) else null,
        )
    }

    fun onExtras() {
        val session = state.session ?: return
        if (session.current == null) state = state.copy(session = session.withExtras())
    }

    /** Also runs before every later save, so the learner can simply go on after a failure. */
    fun saveProgress() {
        // The running save picks up whatever was added meanwhile.
        if (saving?.isActive == true) return
        saving = viewModelScope.launch {
            // An answer given just before leaving the session must still be written.
            withContext(NonCancellable) {
                while (state.hasUnsaved) {
                    val progress = state.unsaved
                    val reviews = state.unsavedReviews
                    val records = state.unsavedRecords
                    val stored = progressRepository.progress.first()
                    // All of them can be repeated safely. The lesson progress goes last: an item that is only
                    // there would look like one learned before the scheduler and the learning log.
                    val saved = saver.save {
                        if (reviews.isNotEmpty()) reviewRepository.record(reviews)
                        val new = records.filterNot { it.kind.isNew && it.contentId in stored.introduced }
                        if (new.isNotEmpty()) learningLog.record(new)
                        if (!progress.isEmpty) progressRepository.add(withCompletedLessons(stored, progress))
                    }
                    if (!saved) break
                    state = state.copy(
                        unsaved = state.unsaved - progress,
                        unsavedReviews = state.unsavedReviews - reviews.toSet(),
                        unsavedRecords = state.unsavedRecords - records.toSet(),
                    )
                }
            }
        }
    }

    private fun withCompletedLessons(stored: LessonProgress, new: LessonProgress): LessonProgress {
        val catalog = catalog ?: return new
        return new.copy(completed = completedLessons(catalog, stored + new) - stored.completed)
    }

    private fun save(record: LearningRecord, new: LessonProgress = LessonProgress(), review: ReviewEvent? = null) {
        state = state.copy(
            unsaved = state.unsaved + new,
            unsavedReviews = state.unsavedReviews + listOfNotNull(review),
            unsavedRecords = state.unsavedRecords + record,
        )
        saveProgress()
    }

    private fun sessionAt(position: Int) = state.session?.takeIf { it.position == position }

    /** Null when the session is finished. */
    protected fun stepOf(catalog: ContentCatalog, session: Session, unsaved: Boolean): LessonUiState.Step? {
        val activity = session.current ?: return null
        return LessonUiState.Step(
            position = session.position,
            total = session.queue.size,
            activity = activity,
            content = stepContent(catalog, activity, session.seed),
            answer = session.answer,
            evaluation = session.answer?.let { evaluate(catalog, payloadOf(catalog, activity)!!, it) },
            explanationPl = explanationOf(catalog, activity),
            spanishLocale = catalog.spanishLocale,
            unsaved = unsaved,
        )
    }

    protected val Session.correctCount: Int get() = outcomes.count { it.value != Outcome.WRONG }

    /** A session restored after an app update may refer to content that was removed or changed. */
    protected fun fits(catalog: ContentCatalog, session: Session): Boolean {
        val exists = (session.queue + session.extras).all { catalog.item(it.contentId) != null }
        val answer = session.answer ?: return exists
        val payload = session.current?.let { payloadOf(catalog, it) }
        return exists && payload != null && isComplete(payload, answer)
    }

    /**
     * Android can restore a state saved by an older app version. If it is not readable, the session starts
     * again from the stored progress, and answers that were not stored yet are still recovered if possible.
     */
    private fun restore(saved: String?): State {
        if (saved == null) return State()
        return try {
            Json.decodeFromString<State>(saved)
        } catch (_: SerializationException) {
            State(
                unsaved = part(saved, "unsaved") ?: LessonProgress(),
                unsavedReviews = part(saved, "unsavedReviews") ?: emptyList(),
                unsavedRecords = part(saved, "unsavedRecords") ?: emptyList(),
            )
        }
    }

    private inline fun <reified T> part(saved: String, name: String): T? = try {
        Json.parseToJsonElement(saved).jsonObject[name]?.let { Json.decodeFromJsonElement<T>(it) }
    } catch (_: IllegalArgumentException) { // Also covers SerializationException.
        null
    }

    private companion object {
        const val STATE = "state"
    }
}

/** The exercise's own explanation, or the note of the recalled word or phrase. */
private fun explanationOf(catalog: ContentCatalog, activity: Activity): String? {
    val item = catalog.item(activity.contentId)
    (item as? Exercise)?.explanationPl?.let { return it }
    val recalled = (payloadOf(catalog, activity) as? ExercisePayload.RecallCard)?.itemId?.let(catalog::item)
    return when (recalled) {
        is VocabularyItem -> recalled.notePl
        is Phrase -> recalled.notePl
        else -> null
    }
}
