package io.github.szymonkoko.spanishplus.data.content

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** The content that tools/content builds from its sample source must be content that the app accepts. */
class AuthoringSampleTest {
    @Test
    fun `the unit built from the compact source is valid except for the clips that nobody generated`() {
        val sample = File("src/test/resources/authoring/sample.json").readText()
        val manifest = """{ "schemaVersion": 1, "spanishLocale": "es-ES",
            "topics": [{ "id": "sample", "titlePl": "Próba" }], "files": ["sample.json"] }"""
        val files = mapOf("content/$MANIFEST_NAME" to manifest, "content/sample.json" to sample)
        val problems = assertThrows(InvalidContentException::class.java) {
            ContentLoader { files.getValue(it).byteInputStream() }.load()
        }.problems
        assertEquals(emptyList<ContentProblem>(), problems.filterNot { "bundled audio" in it.message })
    }
}
