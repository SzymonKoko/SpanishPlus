package io.github.szymonkoko.spanishplus.data.content

import android.content.res.AssetManager
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Loads the catalog bundled in the app assets once and keeps it in memory. */
class AssetContentRepository(private val assets: AssetManager) : ContentRepository {
    private val mutex = Mutex()
    private var loaded: ContentCatalog? = null

    /** @throws InvalidContentException if the bundled content is broken; the unit tests prevent that. */
    override suspend fun catalog(): ContentCatalog = mutex.withLock {
        loaded ?: withContext(Dispatchers.IO) { ContentLoader(assets::open).load() }.also { loaded = it }
    }
}
