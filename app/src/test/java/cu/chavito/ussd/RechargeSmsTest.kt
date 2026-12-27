package cu.chavito.ussd

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class RechargeSmsTest {
    private val text = "Banco Metropolitano: La recarga se realizo con exito. Saldo a acreditar: 120 CUP. Saldo acreditado: 120 CUP. Monto Pagado: 108.0 CUP. Telefono: 55501234. Id transaccion: TEST123. Saldo Restante: CR 900.00. Gracias por utilizar nuestros servicios."

    @Test fun recognizesObservedReceiptAndMatchesFullDestinationAndAmount() {
        val receipt = RechargeSms.parse("PAGOxMOVIL", text)!!
        assertEquals(BigDecimal("120"), receipt.credited)
        assertEquals(BigDecimal("108.0"), receipt.paid)
        assertEquals("TEST123", receipt.transaction)
        val hash = RechargeSms.fingerprint("55501234", "attempt-1")
        assertTrue(RechargeSms.matches(receipt, "120.00", "attempt-1", hash))
        assertFalse(RechargeSms.matches(receipt, "121", "attempt-1", hash))
        assertFalse(RechargeSms.matches(receipt, "120", "attempt-2", hash))
        assertFalse(RechargeSms.matches(receipt, "120", "attempt-1", RechargeSms.fingerprint("55661234", "attempt-1")))
        assertFalse(RechargeSms.matches(receipt, "120", null, hash))
    }

    @Test fun ignoresDifferentSenderUnknownFailuresAndAmbiguousReceipts() {
        assertNull(RechargeSms.parse("otro", text))
        assertNull(RechargeSms.parse("PAGOxMOVIL", "Banco Metropolitano: No se pudo completar la recarga."))
        assertNull(RechargeSms.parse("PAGOxMOVIL", text.replace("La recarga se realizo con exito", "La recarga no se realizo con exito")))
        assertNull(RechargeSms.parse("PAGOxMOVIL", text + " Saldo acreditado: 50 CUP."))
        assertNull(RechargeSms.parse("PAGOxMOVIL", text.replace("Saldo a acreditar: 120", "Saldo a acreditar: 121")))
    }

    @Test fun identifiesLimitRejectionForTheFullPhone() {
        val sms = "Fallo la recarga del movil 5355501234 alcanzo el monto limite de recarga permitido en 30 dias (360 CUP), puede recargar posterior al dia 29-12-2026."
        val failure = RechargeSms.parseLimitFailure("PAGOxMOVIL", sms)!!
        assertEquals("55501234", failure.phone)
        assertEquals("29-12-2026", failure.afterDate)
        assertTrue(RechargeSms.matchesPhone(failure.phone, "attempt-1", RechargeSms.fingerprint("55501234", "attempt-1")))
        assertFalse(RechargeSms.matchesPhone(failure.phone, "attempt-1", RechargeSms.fingerprint("55661234", "attempt-1")))
        assertNull(RechargeSms.parseLimitFailure("otro", sms))
    }
}
