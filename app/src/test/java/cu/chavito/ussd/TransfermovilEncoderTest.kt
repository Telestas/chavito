package cu.chavito.ussd

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random

class TransfermovilEncoderTest {
    // Transformed values independently obtained from the APK classes on Android.
    @Test fun numericAuthenticationVectors() {
        assertEquals("000254*0449", TransfermovilEncoder.encodeWithNonce("0000", 0))
        assertEquals("420230*04705", TransfermovilEncoder.encodeWithNonce("1234", 42))
        assertEquals("990254*045", TransfermovilEncoder.encodeWithNonce("0099", 99))
        assertEquals("980258*0439", TransfermovilEncoder.encodeWithNonce("9876", 98))
    }

    @Test fun generatedNonceIsUsed() {
        val fixed = object : Random() { override fun nextInt(bound: Int): Int { assertEquals(100, bound); return 42 } }
        assertEquals("420230*04705", TransfermovilEncoder.encodeMetropolitano("1234", fixed))
    }

    @Test fun buildsCompleteRequest() {
        val fixed = object : Random() { override fun nextInt(bound: Int) = 42 }
        assertEquals("*444*40*420230*04705*1260416#", TransfermovilEncoder.buildMetropolitanoRequest("1234", "444", "1260416", fixed))
    }

    @Test fun matchesCurrencyValuesFromApk() {
        assertEquals("00014", TransfermovilEncoder.encodeCurrencyWithNonce(1, 0))
        assertEquals("42013", TransfermovilEncoder.encodeCurrencyWithNonce(1, 42))
        assertEquals("990113", TransfermovilEncoder.encodeCurrencyWithNonce(3, 99))
        val fixed = object : Random() { override fun nextInt(bound: Int) = 42 }
        assertEquals("*444*46*42013*1260416#", TransfermovilEncoder.buildCurrencyBalanceRequest(1, "444", "1260416", fixed))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonNumericPin() { TransfermovilEncoder.encodeWithNonce("12a4", 0) }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOutOfRangeNonce() { TransfermovilEncoder.encodeWithNonce("1234", 100) }
}
