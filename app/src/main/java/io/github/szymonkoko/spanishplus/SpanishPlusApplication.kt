package io.github.szymonkoko.spanishplus

import android.app.Application
import io.github.szymonkoko.spanishplus.data.content.AssetContentRepository
import io.github.szymonkoko.spanishplus.data.lesson.DataStoreLessonProgressRepository
import io.github.szymonkoko.spanishplus.data.lesson.lessonProgressDataStore
import io.github.szymonkoko.spanishplus.data.placement.DataStorePlacementRepository
import io.github.szymonkoko.spanishplus.data.placement.placementDataStore
import io.github.szymonkoko.spanishplus.data.preferences.DataStoreUserPreferencesRepository
import io.github.szymonkoko.spanishplus.data.preferences.userPreferencesDataStore
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import io.github.szymonkoko.spanishplus.domain.lesson.DueReviewSource
import io.github.szymonkoko.spanishplus.domain.lesson.LessonProgressRepository
import io.github.szymonkoko.spanishplus.domain.lesson.NoDueReviews
import io.github.szymonkoko.spanishplus.domain.placement.PlacementRepository
import io.github.szymonkoko.spanishplus.domain.preferences.UserPreferencesRepository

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

    /** Issue #5 replaces it with the review scheduler. */
    val dueReviews: DueReviewSource = NoDueReviews

    val contentRepository: ContentRepository by lazy { AssetContentRepository(assets) }
}
