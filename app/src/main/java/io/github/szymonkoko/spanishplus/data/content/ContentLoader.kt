package io.github.szymonkoko.spanishplus.data.content

import io.github.szymonkoko.spanishplus.data.content.ContentProblem.Kind
import io.github.szymonkoko.spanishplus.domain.content.ContentCatalog
import java.io.IOException
import java.io.InputStream
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.MissingFieldException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement

/**
 * Reads and validates the whole catalog. [openAsset] takes a path relative to the assets directory
 * and throws [IOException] when there is no such file, like `AssetManager.open`.
 */
internal class ContentLoader(private val openAsset: (String) -> InputStream) {
    private val problems = mutableListOf<ContentProblem>()

    /** @throws InvalidContentException listing every problem that could be found. */
    fun load(): ContentCatalog {
        problems.clear()
        val manifest = read<Manifest>(MANIFEST_NAME)
        val files = manifest?.files.orEmpty().mapNotNull { read<ContentFile>(it) }
        // References into a file that could not be read would only add misleading errors.
        if (manifest == null || problems.isNotEmpty()) throw InvalidContentException(problems.toList())

        val catalog = ContentCatalog(
            spanishLocale = manifest.spanishLocale,
            topics = manifest.topics,
            vocabulary = files.flatMap { it.vocabulary },
            phrases = files.flatMap { it.phrases },
            sentences = files.flatMap { it.sentences },
            grammarNotes = files.flatMap { it.grammarNotes },
            dialogues = files.flatMap { it.dialogues },
            exercises = files.flatMap { it.exercises },
            lessons = files.flatMap { it.lessons },
            audioClips = files.flatMap { it.audioClips },
            placement = manifest.placement,
        )
        val invalid = ContentValidator(catalog, ::assetExists).validate()
        if (invalid.isNotEmpty()) throw InvalidContentException(invalid)
        return catalog
    }

    private inline fun <reified T> read(name: String): T? {
        val problem = try {
            val text = openAsset("$CONTENT_DIRECTORY/$name").use {
                // Fails on invalid UTF-8, which a reader would silently replace.
                it.readBytes().decodeToString(throwOnInvalidSequence = true)
            }
            // Decoding to a class tolerates a missing comma between fields; parsing to a tree does not.
            val tree = Json.parseToJsonElement(text)
            val version = headerJson.decodeFromJsonElement<SchemaHeader>(tree).schemaVersion
            if (version == SUPPORTED_SCHEMA_VERSION) return Json.decodeFromString<T>(text)
            ContentProblem(
                Kind.UNSUPPORTED_SCHEMA_VERSION,
                name,
                "schemaVersion is $version, this app reads $SUPPORTED_SCHEMA_VERSION",
            )
        } catch (error: IOException) {
            ContentProblem(Kind.UNREADABLE_FILE, name, "cannot be opened: ${error.message}")
        } catch (error: SerializationException) {
            ContentProblem(kindOf(error), name, error.message.orEmpty())
        }
        problems += problem
        return null
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun kindOf(error: SerializationException): Kind {
        val missing = (error as? MissingFieldException)?.missingFields.orEmpty()
        val translationMissing = missing.any { it == "pl" || it.endsWith("Pl") }
        return if (translationMissing) Kind.MISSING_TRANSLATION else Kind.UNREADABLE_FILE
    }

    private fun assetExists(path: String): Boolean = try {
        openAsset(path).close()
        true
    } catch (_: IOException) {
        false
    }

    private companion object {
        val headerJson = Json { ignoreUnknownKeys = true }
    }
}
