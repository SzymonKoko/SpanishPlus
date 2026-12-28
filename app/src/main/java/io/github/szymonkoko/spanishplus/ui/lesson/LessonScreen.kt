package io.github.szymonkoko.spanishplus.ui.lesson

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.Answer
import io.github.szymonkoko.spanishplus.domain.lesson.AnswerNote
import io.github.szymonkoko.spanishplus.domain.lesson.DueReviewSource
import io.github.szymonkoko.spanishplus.domain.lesson.Evaluation
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonStatus
import io.github.szymonkoko.spanishplus.domain.lesson.Outcome
import io.github.szymonkoko.spanishplus.domain.lesson.SessionPhase
import io.github.szymonkoko.spanishplus.domain.lesson.Solution
import io.github.szymonkoko.spanishplus.domain.lesson.esWithArticle
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.review.RecallRating
import io.github.szymonkoko.spanishplus.domain.review.ReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import io.github.szymonkoko.spanishplus.ui.components.AppCard
import io.github.szymonkoko.spanishplus.ui.components.AppText
import io.github.szymonkoko.spanishplus.ui.components.Body
import io.github.szymonkoko.spanishplus.ui.components.CardTone
import io.github.szymonkoko.spanishplus.ui.components.Heading
import io.github.szymonkoko.spanishplus.ui.components.Illustration
import io.github.szymonkoko.spanishplus.ui.components.InfoRow
import io.github.szymonkoko.spanishplus.ui.components.LoadingText
import io.github.szymonkoko.spanishplus.ui.components.MinutesPicker
import io.github.szymonkoko.spanishplus.ui.components.Note
import io.github.szymonkoko.spanishplus.ui.components.PrimaryButton
import io.github.szymonkoko.spanishplus.ui.components.ProgressBar
import io.github.szymonkoko.spanishplus.ui.components.QuietButton
import io.github.szymonkoko.spanishplus.ui.components.SaveFailure
import io.github.szymonkoko.spanishplus.ui.components.SaveFailureMessage
import io.github.szymonkoko.spanishplus.ui.components.ScreenWithActions
import io.github.szymonkoko.spanishplus.ui.components.SecondaryButton
import io.github.szymonkoko.spanishplus.ui.components.SectionTitle
import io.github.szymonkoko.spanishplus.ui.components.inLanguage
import io.github.szymonkoko.spanishplus.ui.components.labelRes
import io.github.szymonkoko.spanishplus.ui.components.polish
import io.github.szymonkoko.spanishplus.ui.components.spanish
import io.github.szymonkoko.spanishplus.ui.theme.Spacing
import io.github.szymonkoko.spanishplus.ui.theme.extendedColors
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Where to go when the learner leaves the lesson, while the app asks whether they are sure. */
private const val TO_PATH = ""

@Composable
fun LessonRoute(
    lessonId: String,
    contentRepository: ContentRepository,
    placementRepository: PlacementRepository,
    lessonProgressRepository: LessonProgressRepository,
    userPreferencesRepository: UserPreferencesRepository,
    dueReviews: DueReviewSource,
    reviewRepository: ReviewRepository,
    learningLogRepository: LearningLogRepository,
    time: TimeSource,
    onOpenLesson: (String) -> Unit,
    onSpeak: () -> Unit,
    onClose: () -> Unit,
) {
    val viewModel: LessonViewModel = viewModel(
        factory = LessonViewModel.factory(
            lessonId,
            contentRepository,
            placementRepository,
            lessonProgressRepository,
            userPreferencesRepository,
            dueReviews,
            reviewRepository,
            learningLogRepository,
            time,
        ),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val saveFailure by viewModel.saveFailure.collectAsStateWithLifecycle()
    val inSession = state is LessonUiState.Step
    val unsaved = (state as? LessonUiState.Step)?.unsaved ?: (state as? LessonUiState.Finished)?.unsaved ?: false

    var leavingTo by rememberSaveable { mutableStateOf<String?>(null) }
    fun leave(target: String) {
        if (target == TO_PATH) onClose() else onOpenLesson(target)
    }
    fun askToLeave(target: String) {
        if (inSession || unsaved) leavingTo = target else leave(target)
    }

    BackHandler(enabled = inSession || unsaved) { askToLeave(TO_PATH) }
    leavingTo?.let { target ->
        LeaveDialog(
            unsaved = unsaved,
            savedTextRes = R.string.lesson_leave_saved,
            onConfirm = { leavingTo = null; leave(target) },
            onDismiss = { leavingTo = null },
        )
    }
    when (val current = state) {
        LessonUiState.Loading -> LoadingText(Modifier.padding(Spacing.screen))
        is LessonUiState.Start -> LessonStart(
            state = current,
            onMinutesSelected = viewModel::onMinutesSelected,
            onStart = viewModel::onStart,
            onSpeak = onSpeak,
            onClose = onClose,
        )
        is LessonUiState.Step -> LessonStep(
            state = current,
            saveFailure = saveFailure,
            onAnswer = { viewModel.onAnswer(current.position, it) },
            onNext = { viewModel.onNext(current.position) },
            onStop = { askToLeave(TO_PATH) },
        )
        is LessonUiState.Finished -> LessonFinished(
            state = current,
            saveFailure = saveFailure,
            onSaveAgain = viewModel::saveProgress,
            onExtras = viewModel::onExtras,
            onOpenLesson = ::askToLeave,
            onSpeak = onSpeak,
            onClose = { askToLeave(TO_PATH) },
        )
    }
}

@Composable
internal fun LeaveDialog(
    unsaved: Boolean,
    @StringRes savedTextRes: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { AppText(stringResource(R.string.lesson_leave_title)) },
    text = {
        AppText(stringResource(if (unsaved) R.string.lesson_leave_unsaved else savedTextRes))
    },
    confirmButton = { QuietButton(stringResource(R.string.lesson_leave_confirm), onConfirm) },
    dismissButton = { QuietButton(stringResource(R.string.lesson_leave_cancel), onDismiss) },
)

@Composable
private fun LessonStart(
    state: LessonUiState.Start,
    onMinutesSelected: (Int) -> Unit,
    onStart: () -> Unit,
    onSpeak: () -> Unit,
    onClose: () -> Unit,
) {
    val plan = state.plan
    ScreenWithActions(
        actions = {
            PrimaryButton(
                stringResource(
                    when (state.status) {
                        LessonStatus.NOT_STARTED -> R.string.lesson_start
                        LessonStatus.STARTED -> R.string.lesson_continue
                        LessonStatus.COMPLETED -> R.string.lesson_repeat
                    },
                ),
                onStart,
            )
            QuietButton(stringResource(R.string.lesson_close), onClose, Modifier.fillMaxWidth())
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Heading(state.lesson.titlePl)
            Note(stringResource(R.string.lesson_level, stringResource(state.lesson.cefr.labelRes)))
        }
        SectionTitle(R.string.lesson_time_title)
        MinutesPicker(LessonViewModel.MINUTES_OPTIONS, state.minutes, R.string.lesson_minutes, onMinutesSelected)
        SectionTitle(R.string.lesson_plan_title, Modifier.padding(top = Spacing.sm))
        AppCard {
            val counts = plan.activities.groupingBy { it.phase }.eachCount()
            if (SessionPhase.REVIEW !in counts) {
                InfoRow(SessionPhase.REVIEW.iconRes, stringResource(R.string.lesson_plan_no_reviews))
            }
            counts.forEach { (phase, count) ->
                InfoRow(phase.iconRes, stringResource(R.string.lesson_plan_step, stringResource(phase.labelRes), count))
            }
            HorizontalDivider()
            Body(stringResource(R.string.lesson_plan_time, minutesFrom(plan.estimatedSeconds)))
            if (!plan.coversLesson && state.status != LessonStatus.COMPLETED) {
                Body(stringResource(R.string.lesson_plan_partial))
            }
            if (plan.extras.isNotEmpty()) {
                Body(stringResource(R.string.lesson_plan_extras, minutesFrom(plan.extraSeconds)))
            }
        }
        if (state.status != LessonStatus.NOT_STARTED) SpeakingOffer(onSpeak)
    }
}

@Composable
internal fun LessonStep(
    state: LessonUiState.Step,
    saveFailure: SaveFailure?,
    onAnswer: (Answer) -> Unit,
    onNext: () -> Unit,
    onStop: () -> Unit,
) = key(state.position) { // Every step starts scrolled to the top and without an answer.
    var draft by rememberSaveable(stateSaver = AnswerSaver) { mutableStateOf<Answer?>(null) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        val text = (state.answer as? Answer.Typed)?.text.orEmpty()
        mutableStateOf(TextFieldValue(text, TextRange(text.length)))
    }
    val focusManager = LocalFocusManager.current
    val content = state.content
    val complete = draft?.let { isComplete(state.content, it) } == true

    fun type(value: TextFieldValue) {
        field = value
        draft = Answer.Typed(value.text)
    }

    fun submit(answer: Answer) {
        focusManager.clearFocus()
        onAnswer(answer)
    }

    ScreenWithActions(
        actions = {
            SaveFailureMessage(saveFailure, textRes = R.string.lesson_save_failed)
            when {
                content is StepContent.NewItem || state.answer != null ->
                    PrimaryButton(stringResource(R.string.lesson_next), onNext)
                content is StepContent.Recall && !revealed ->
                    PrimaryButton(stringResource(R.string.exercise_recall_show), { revealed = true })
                content is StepContent.Recall -> {
                    Body(stringResource(R.string.exercise_recall_question))
                    RecallRatings { onAnswer(Answer.SelfAssessed(it)) }
                }
                else -> {
                    if (content.needsSpanishLetters) SpanishLetters(field, ::type)
                    CheckActions(
                        enabled = complete,
                        onCheck = { draft?.let(::submit) },
                        onDontKnow = { submit(Answer.DontKnow) },
                    )
                }
            }
        },
    ) {
        StepHeader(state, onStop)
        when (content) {
            is StepContent.NewItem -> NewItemContent(content, state.spanishLocale)
            is StepContent.Recall -> RecallContent(content, revealed, state.explanationPl, state.spanishLocale)
            else -> ExerciseContent(
                content = content,
                answer = state.answer ?: draft,
                onAnswerChange = { draft = it },
                field = field,
                onFieldChange = ::type,
                onSubmit = { if (complete) draft?.let(::submit) },
                checked = state.answer != null,
                spanishLocale = state.spanishLocale,
            )
        }
        state.evaluation?.let { Feedback(it, state.explanationPl, state.spanishLocale) }
    }
}

/** Side by side while the keyboard is open, because it leaves little room for the exercise itself. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckActions(enabled: Boolean, onCheck: () -> Unit, onDontKnow: () -> Unit) {
    val check = stringResource(R.string.lesson_check)
    val dontKnow = stringResource(R.string.lesson_dont_know)
    if (WindowInsets.isImeVisible) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            QuietButton(dontKnow, onDontKnow, Modifier.weight(1f))
            PrimaryButton(check, onCheck, Modifier.weight(1f), enabled)
        }
    } else {
        PrimaryButton(check, onCheck, enabled = enabled)
        QuietButton(dontKnow, onDontKnow, Modifier.fillMaxWidth())
    }
}

/** Two rows, so that the longer labels also fit with a large font. */
@Composable
private fun RecallRatings(onRated: (RecallRating) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    RecallRating.entries.chunked(2).forEach { ratings ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ratings.forEach { rating ->
                SecondaryButton(stringResource(rating.labelRes), { onRated(rating) }, Modifier.weight(1f))
            }
        }
    }
}

@get:StringRes
private val RecallRating.labelRes: Int
    get() = when (this) {
        RecallRating.AGAIN -> R.string.exercise_recall_again
        RecallRating.HARD -> R.string.exercise_recall_hard
        RecallRating.GOOD -> R.string.exercise_recall_good
        RecallRating.EASY -> R.string.exercise_recall_easy
    }

@Composable
private fun StepHeader(state: LessonUiState.Step, onStop: () -> Unit) = Column {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val phase = if (state.activity.retry) R.string.phase_retry else state.activity.phase.labelRes
        AppText(
            text = stringResource(R.string.lesson_step, stringResource(phase), state.position + 1, state.total),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        QuietButton(stringResource(R.string.lesson_stop), onStop)
    }
    ProgressBar((state.position + 1).toFloat() / state.total)
}

/** Says the result in words, shows the correct answer after every attempt, and explains it when there is a note. */
@Composable
private fun Feedback(evaluation: Evaluation, explanationPl: String?, spanishLocale: String) {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) {
        // The card has no position before the first frame.
        withFrameNanos {}
        requester.bringIntoView()
    }
    val right = evaluation.outcome != Outcome.WRONG
    AppCard(
        modifier = Modifier.bringIntoViewRequester(requester).semantics { liveRegion = LiveRegionMode.Polite },
        tone = if (right) CardTone.SUCCESS else CardTone.RETRY,
    ) {
        val color = if (right) MaterialTheme.extendedColors.success else MaterialTheme.extendedColors.retry
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(if (right) R.drawable.ic_check else R.drawable.ic_retry), null, tint = color)
            AppText(
                text = stringResource(
                    when (evaluation.outcome) {
                        Outcome.CORRECT -> R.string.feedback_correct
                        Outcome.ACCENT_SLIP -> R.string.feedback_accent_slip
                        Outcome.WITH_TRANSCRIPT -> R.string.feedback_with_transcript
                        Outcome.WRONG -> R.string.feedback_wrong
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                color = color,
                modifier = Modifier.semantics { heading() },
            )
        }
        when (val solution = evaluation.solution) {
            is Solution.Text -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Note(stringResource(R.string.feedback_solution))
                Text(
                    text = inLanguage(solution.text, solution.language, spanishLocale),
                    style = MaterialTheme.typography.titleLarge,
                )
                solution.translationPl?.let { Body(it) }
            }
            is Solution.Pairs -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Note(stringResource(R.string.feedback_pairs))
                val mistake = stringResource(R.string.feedback_pair_wrong)
                solution.items.forEach { item ->
                    Text(
                        text = buildAnnotatedString {
                            append(spanish(item.esWithArticle, spanishLocale))
                            append(polish(" – ${item.pl}"))
                            if (item.id in solution.wrongIds) append(polish(" $mistake"))
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
        when (evaluation.note) {
            AnswerNote.MISSING_ACCENT -> Body(stringResource(R.string.feedback_accent_slip_note))
            AnswerNote.MARKS_CHANGE_THE_WORD -> Body(stringResource(R.string.feedback_marks_note))
            null -> Unit
        }
        explanationPl?.let { Body(it) }
    }
}

@Composable
private fun LessonFinished(
    state: LessonUiState.Finished,
    saveFailure: SaveFailure?,
    onSaveAgain: () -> Unit,
    onExtras: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onSpeak: () -> Unit,
    onClose: () -> Unit,
) {
    ScreenWithActions(
        actions = {
            if (saveFailure != null) {
                SaveFailureMessage(saveFailure)
                PrimaryButton(stringResource(R.string.lesson_save_again), onSaveAgain)
            }
            state.next?.let { next ->
                val text = if (next.id == state.lesson.id) {
                    stringResource(R.string.finish_continue_lesson)
                } else {
                    stringResource(R.string.finish_next_lesson, next.titlePl)
                }
                // Only one button is the main one, and after a failed save it is the new try.
                if (saveFailure != null) {
                    SecondaryButton(text, { onOpenLesson(next.id) }, Modifier.fillMaxWidth())
                } else {
                    PrimaryButton(text, { onOpenLesson(next.id) })
                }
            }
            QuietButton(stringResource(R.string.lesson_close), onClose, Modifier.fillMaxWidth())
        },
    ) {
        Illustration(R.drawable.illustration_session_done)
        Heading(stringResource(R.string.finish_title))
        Body(
            stringResource(
                if (state.status == LessonStatus.COMPLETED) {
                    R.string.finish_lesson_completed
                } else {
                    R.string.finish_lesson_partial
                },
                state.lesson.titlePl,
            ),
        )
        if (state.answered > 0) Body(stringResource(R.string.finish_score, state.correct, state.answered))
        if (state.extraCount > 0) {
            AppCard {
                Body(stringResource(R.string.finish_extras, minutesFrom(state.extraSeconds)))
                SecondaryButton(stringResource(R.string.finish_start_extras), onExtras)
            }
        }
        SpeakingOffer(onSpeak)
    }
}

/** Opens on top of the lesson, which stays as it is. */
@Composable
private fun SpeakingOffer(onSpeak: () -> Unit) = AppCard {
    Body(stringResource(R.string.speaking_offer))
    SecondaryButton(stringResource(R.string.speaking_start), onSpeak, iconRes = R.drawable.ic_mic)
}

@get:StringRes
private val SessionPhase.labelRes: Int
    get() = when (this) {
        SessionPhase.REVIEW -> R.string.phase_review
        SessionPhase.NEW_MATERIAL -> R.string.phase_new_material
        SessionPhase.INPUT -> R.string.phase_input
        SessionPhase.OUTPUT -> R.string.phase_output
        SessionPhase.CHECK -> R.string.phase_check
        SessionPhase.EXTRA -> R.string.phase_extra
    }

@get:DrawableRes
private val SessionPhase.iconRes: Int
    get() = when (this) {
        SessionPhase.REVIEW -> R.drawable.ic_review
        SessionPhase.NEW_MATERIAL -> R.drawable.ic_star
        SessionPhase.INPUT -> R.drawable.ic_ear
        SessionPhase.OUTPUT -> R.drawable.ic_pencil
        SessionPhase.CHECK -> R.drawable.ic_check
        SessionPhase.EXTRA -> R.drawable.ic_flag
    }

/** Rounded up, because the estimate is rough and "0 min" would look like a mistake. */
private fun minutesFrom(seconds: Int): Int = (seconds + 59) / 60

/** Keeps a half-finished answer through a rotation or when Android closes the app. */
private val AnswerSaver = Saver<Answer?, String>(
    save = { answer -> answer?.let { Json.encodeToString<Answer>(it) } },
    // Null starts with an empty answer. The text may come from an older app version.
    restore = {
        try {
            Json.decodeFromString<Answer>(it)
        } catch (_: SerializationException) {
            null
        }
    },
)
