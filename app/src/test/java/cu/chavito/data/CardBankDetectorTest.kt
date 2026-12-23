package cu.chavito.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardBankDetectorTest {
    @Test fun detectsBanksInBothNumberFormats() {
        val cases = mapOf(
            "9200120000000000" to CardBankDetector.Type.BPA,
            "9200060000000000" to CardBankDetector.Type.BANDEC,
            "9200950000000000" to CardBankDetector.Type.METROPOLITANO,
            "1200000000000000" to CardBankDetector.Type.BPA,
            "0600000000000000" to CardBankDetector.Type.BANDEC,
            "0500000000000000" to CardBankDetector.Type.METROPOLITANO,
            "0300000000000000" to CardBankDetector.Type.BFI,
            "9760030000000000" to CardBankDetector.Type.MI_TRANSFER,
            "9760040000000000" to CardBankDetector.Type.CLASICA_EMP
        )
        cases.forEach { (number, expected) -> assertEquals(expected, CardBankDetector.detect(number)) }
    }

    @Test fun leavesUnknownIncompleteAndNonNumericNumbersUnclassified() {
        listOf("", "9", "9200", "9200050000000000", "9760", "9988000000000000", "03abc").forEach {
            assertNull(CardBankDetector.detect(it))
        }
    }
}
