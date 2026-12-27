package cu.chavito.ussd

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random

class TransfermovilEncoderTest {
    @Test fun matchesNautaVectorsFromInstalledTransfermovil() {
        assertEquals("12005900*013*0089371537*011*077687107*1671787211142949*013", TransfermovilEncoder.encodeNautaFields(listOf("ab", "1", "10.0", "0", "0000000", "1234567890123456", "1"), 12))
        assertEquals("56008119815931971289*012*0041011537*017*08113776216*167221089369643203*015", TransfermovilEncoder.encodeNautaFields(listOf("usuario1", "2", "25.0", "0", "51234567", "1234567890123456", "1"), 56))
    }

    @Test fun encodesNautaTextAmountAndExplicitAccount() {
        val fields = listOf("ab", "1", "10.0", "0", "0000000", "1234567890123456", "1")
        assertEquals("00005900*014*0089371537*016*0756326*167362429605045636*014", TransfermovilEncoder.encodeNautaFields(fields, 0))
    }

    @Test fun buildsRechargeUsingKnownProtocolVectors() {
        assertEquals("000853603260*03742*014", TransfermovilEncoder.encodeRechargeFields("55500000", "120", 0))
        val fixed = object : Random() { override fun nextInt(bound: Int) = 1 }
        assertEquals("*444*54*010837283217*03410*012*1260416#", TransfermovilEncoder.buildMobileRecharge("55500000", 120, "1260416", fixed))
    }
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
