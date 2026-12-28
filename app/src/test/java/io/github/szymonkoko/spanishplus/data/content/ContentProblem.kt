package io.github.szymonkoko.spanishplus.data.content

/** One content error. [location] is a file name or the ID of the item to fix. */
data class ContentProblem(val kind: Kind, val location: String, val message: String) {

    enum class Kind {
        /** Missing file, malformed JSON, or JSON that does not fit the content model. */
        UNREADABLE_FILE,
        UNSUPPORTED_SCHEMA_VERSION,
        DUPLICATE_ID,
        BROKEN_REFERENCE,
        MISSING_TRANSLATION,
        INVALID_EXERCISE,
        INVALID_VALUE,
    }

    override fun toString() = "$kind in $location: $message"
}

class InvalidContentException(val problems: List<ContentProblem>) :
    Exception("Invalid learning content:\n" + problems.joinToString("\n"))
