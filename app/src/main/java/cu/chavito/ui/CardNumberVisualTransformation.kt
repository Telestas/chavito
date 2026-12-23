package cu.chavito.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Adds separators for display without changing the stored card number. */
internal object CardNumberVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val formatted = text.text.chunked(4).joinToString("-")
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                (offset + offset / 4).coerceAtMost(formatted.length)

            override fun transformedToOriginal(offset: Int): Int =
                (offset - offset / 5).coerceAtMost(text.length)
        }
        return TransformedText(AnnotatedString(formatted), mapping)
    }
}

/** Accepts pasted digits with common separators; rejects unrelated text and overlong numbers. */
internal fun normalizeCardNumberInput(value: String): String? {
    if (value.any { it !in '0'..'9' && it != '-' && it !in '\u2010'..'\u2015' && it != '\u2212' && !it.isWhitespace() && !Character.isSpaceChar(it) }) return null
    val digits = value.filter { it in '0'..'9' }
    return digits.takeIf { it.length <= 19 }
}
