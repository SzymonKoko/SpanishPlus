package io.github.szymonkoko.spanishplus.domain.content

interface ContentRepository {
    /** Returns the bundled catalog, loading it on first use. */
    suspend fun catalog(): ContentCatalog
}
