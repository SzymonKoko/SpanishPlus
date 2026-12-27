package io.github.szymonkoko.spanishplus

import android.app.Application
import io.github.szymonkoko.spanishplus.data.audio.AndroidSpeechPlayer
import io.github.szymonkoko.spanishplus.data.audio.AndroidSpeechRecognition
import io.github.szymonkoko.spanishplus.data.content.AssetContentRepository
import io.github.szymonkoko.spanishplus.data.lesson.DataStoreLessonProgressRepository
import io.github.szymonkoko.spanishplus.data.lesson.lessonProgressDataStore
import io.github.szymonkoko.spanishplus.data.placement.DataStorePlacementRepository
import io.github.szymonkoko.spanishplus.data.placement.placementDataStore
import io.github.szymonkoko.spanishplus.data.preferences.DataStoreUserPreferencesRepository
import io.github.szymonkoko.spanishplus.data.preferences.userPreferencesDataStore
import io.github.szymonkoko.spanishplus.data.review.RoomLearningLogRepository
import io.github.szymonkoko.spanishplus.data.review.RoomReviewRepository
import io.github.szymonkoko.spanishplus.data.review.openReviewDatabase
import io.github.szymonkoko.spanishplus.domain.audio.SpeechPlayer
import io.github.szymonkoko.spanishplus.domain.audio.SpeechRecognition
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.motivation.LearningLogRepository
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository
import io.github.szymonkoko.spanishplus.domain.review.DeviceTime
import io.github.szymonkoko.spanishplus.domain.review.ReviewRepository
import io.github.szymonkoko.spanishplus.domain.review.ReviewSchedule
import io.github.szymonkoko.spanishplus.domain.review.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Owns the app-wide dependencies. Plain constructor wiring is enough at this size. */
class SpanishPlusApplication : Application() {
    val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(userPreferencesDataStore)
    }

    val placementRepository: PlacementRepository by lazy {
        DataStorePlacementRepository(placementDataStore)
    }

    val lessonProgressRepository: LessonProgressRepository by lazy {
        DataStoreLessonProgressRepository(lessonProgressDataStore)
    }

    val contentRepository: ContentRepository by lazy { AssetContentRepository(assets) }

    val time: TimeSource = DeviceTime

    private val reviewDatabase by lazy { openReviewDatabase(this) }

    val reviewRepository: ReviewRepository by lazy { RoomReviewRepository(reviewDatabase) }

    val learningLogRepository: LearningLogRepository by lazy { RoomLearningLogRepository(reviewDatabase) }

    val speechPlayer: SpeechPlayer by lazy {
        AndroidSpeechPlayer(this, contentRepository, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))
    }

    val speechRecognition: SpeechRecognition by lazy { AndroidSpeechRecognition(this, SPANISH_LOCALE) }

    val reviewSchedule: ReviewSchedule by lazy {
        ReviewSchedule(contentRepository, lessonProgressRepository, reviewRepository, time)
    }
}

/** The variety the course teaches. The catalog states the same one; a unit test compares them. */
internal const val SPANISH_LOCALE = "es-ES"
