package cu.chavito.ui

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardNumberVisualTransformationTest {
    @Test fun formatsWithoutTrailingSeparators() {
        val cases = mapOf("" to "", "1234" to "1234", "12345" to "1234-5", "0012345678901234567" to "0012-3456-7890-1234-567")
        cases.forEach { (input, expected) ->
            assertEquals(expected, CardNumberVisualTransformation.filter(AnnotatedString(input)).text.text)
        }
    }

    @Test fun pastedNumbersAcceptCommonSeparatorsWithoutChangingDigits() {
        assertEquals("0012345678901234", normalizeCardNumberInput("0012-3456 7890\u00a01234"))
        assertEquals("0012345678901234", normalizeCardNumberInput("0012–3456—7890−1234"))
        assertEquals("", normalizeCardNumberInput(""))
        assertNull(normalizeCardNumberInput("0012abcd3456"))
        assertNull(normalizeCardNumberInput("12345678901234567890"))
    }

    @Test fun cursorMappingWorksAcrossSeparators() {
        val result = CardNumberVisualTransformation.filter(AnnotatedString("123456789"))
        assertEquals(5, result.offsetMapping.originalToTransformed(4))
        assertEquals(4, result.offsetMapping.transformedToOriginal(4))
        assertEquals(4, result.offsetMapping.transformedToOriginal(5))
        assertEquals(10, result.offsetMapping.originalToTransformed(8))
        for (offset in 0..9) {
            assertEquals(offset, result.offsetMapping.transformedToOriginal(result.offsetMapping.originalToTransformed(offset)))
        }
        val exactGroup = CardNumberVisualTransformation.filter(AnnotatedString("1234"))
        assertEquals(4, exactGroup.offsetMapping.originalToTransformed(4))
    }
}
