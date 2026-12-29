package io.github.szymonkoko.spanishplus.data.content

import android.content.res.AssetManager
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import io.github.szymonkoko.spanishplus.domain.content.ContentRepository
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Loads the catalog bundled in the app assets once and keeps it in memory. */
class AssetContentRepository(private val assets: AssetManager) : ContentRepository {
    private val mutex = Mutex()
    private var loaded: ContentCatalog? = null

    override suspend fun catalog(): ContentCatalog = mutex.withLock {
        loaded ?: readCatalog(assets::open).also { loaded = it }
    }
}

/**
 * Reads the files at the same time and trusts them: the unit tests validate everything that is bundled, and
 * checking a full course again on the phone would take longer than reading it.
 */
internal suspend fun readCatalog(openAsset: (String) -> InputStream): ContentCatalog = withContext(Dispatchers.IO) {
    fun text(name: String) = openAsset("$CONTENT_DIRECTORY/$name").use { it.readBytes().decodeToString() }

    val manifest = Json.decodeFromString<Manifest>(text(MANIFEST_NAME))
    val files = manifest.files.map { async { Json.decodeFromString<ContentFile>(text(it)) } }.awaitAll()
    catalogOf(manifest, files)
}
