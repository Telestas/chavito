package cu.chavito.ussd

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class NautaRechargeSmsTest {
    private val sms = "Banco Metropolitano: La cuenta :prueba@nauta.com.cu ha sido recargada con 20.00 CUP. Id Transaccion: TEST123.\n Importe pagado: 18.00 \n Saldo Restante: DB 100.00 CUP. Se aplico un descuento del 10% al pago realizado."

    @Test fun recognizesBankReceiptAndMatchesAccountAndAmount() {
        val receipt = NautaRechargeSms.parseBank("PAGOxMOVIL", sms)!!
        assertEquals(BigDecimal("20.00"), receipt.credited)
        assertEquals(BigDecimal("18.00"), receipt.paid)
        assertEquals("TEST123", receipt.transaction)
        val fingerprint = NautaRechargeSms.fingerprint("prueba@nauta.com.cu", "attempt")
        assertTrue(NautaRechargeSms.matches(receipt, "20", "attempt", fingerprint))
        assertFalse(NautaRechargeSms.matches(receipt, "21", "attempt", fingerprint))
        assertFalse(NautaRechargeSms.matches(receipt, "20", "attempt", NautaRechargeSms.fingerprint("otra@nauta.com.cu", "attempt")))
        assertFalse(NautaRechargeSms.matches(receipt, "20", "other", fingerprint))
    }

    @Test fun ignoresOtherSendersAndAmbiguousOrUnrelatedMessages() {
        assertNull(NautaRechargeSms.parseBank("OTRO", sms))
        assertNull(NautaRechargeSms.parseBank("PAGOxMOVIL", sms.replace("ha sido recargada", "no ha sido recargada")))
        assertNull(NautaRechargeSms.parseBank("PAGOxMOVIL", sms + " Id Transaccion: OTHER456."))
        assertNull(NautaRechargeSms.parseBank("PAGOxMOVIL", "Se ha recargado la cuenta prueba@nauta.com.cu con 20.00 CUP. Nro. Transaccion TEST123"))
    }
}
