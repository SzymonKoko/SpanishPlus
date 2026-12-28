package io.github.szymonkoko.spanishplus.domain.lesson

import kotlinx.serialization.Serializable

/** A session in progress. Immutable: every step returns the next state. */
@Serializable
data class Session(
    val queue: List<Activity>,
    /** Not in the queue until the learner asks for them. */
    val extras: List<Activity>,
    /** Keeps the shuffled order of choices the same after a rotation, but new in every session. */
    val seed: Int,
    /** Due items that are neither in the queue nor in [extras], because a session has a limited size. */
    val waiting: Int = 0,
    val position: Int = 0,
    /** The checked answer to the current activity. The feedback is recalculated from it. */
    val answer: Answer? = null,
    /** The first answers in this session, by content ID. */
    val outcomes: Map<String, Outcome> = emptyMap(),
) {
    /** Null when the session is finished. */
    val current: Activity? get() = queue.getOrNull(position)

    /** A wrong answer brings the activity back once, at the end of the session. */
    fun answered(answer: Answer, outcome: Outcome): Session {
        val activity = current ?: return this
        if (this.answer != null) return this
        val again = outcome == Outcome.WRONG && !activity.retry
        return copy(
            answer = answer,
            outcomes = if (activity.retry) outcomes else outcomes + (activity.contentId to outcome),
            queue = if (again) queue + activity.copy(retry = true) else queue,
        )
    }

    fun next(): Session = if (current == null) this else copy(position = position + 1, answer = null)

    fun withExtras(): Session = copy(queue = queue + extras, extras = emptyList())
}
