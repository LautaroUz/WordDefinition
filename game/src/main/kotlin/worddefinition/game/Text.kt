package worddefinition.game

import java.text.Normalizer

private val whitespace = Regex("[\\s\\p{Z}]+")

private fun tidy(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFC)
        .replace(whitespace, " ")
        .filterNot { it.isISOControl() }
        .trim()

/**
 * Applied to fakes and real definitions alike, so they look the same. Never corrects spelling.
 * A final period is dropped, but an ellipsis is kept.
 */
fun normalizeDefinition(text: String): String {
    var result = tidy(text)
    if (result.endsWith('.') && !result.endsWith("..")) result = result.dropLast(1).trimEnd()
    val first = result.indexOfFirst { it.isLetterOrDigit() }
    if (first >= 0) {
        result = result.substring(0, first) + result[first].uppercaseChar() + result.substring(first + 1)
    }
    return result
}

/** Two definitions with the same key count as the same: case, spaces and punctuation are ignored. */
internal fun comparisonKey(text: String): String =
    tidy(text).filter { it.isLetterOrDigit() }.lowercase()

internal fun normalizeName(name: String): String = tidy(name)
