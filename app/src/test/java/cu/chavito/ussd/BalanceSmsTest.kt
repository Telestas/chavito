package cu.chavito.ussd

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceSmsTest {
    @Test fun acceptsBankMessagesWithoutAssumingTheirContent() {
        assertTrue(BalanceSms.isPotentialResponse("PAGOxMOVIL", "Respuesta de ejemplo"))
        assertTrue(BalanceSms.isPotentialResponse("pagoxmovil", "Otra respuesta"))
        assertFalse(BalanceSms.isPotentialResponse("otro", "Respuesta de ejemplo"))
        assertFalse(BalanceSms.isPotentialResponse("PAGOxMOVIL", " "))
    }
    @Test fun excludesKnownAuthenticationMessages() {
        assertFalse(BalanceSms.isPotentialResponse("PAGOxMOVIL", "Usted ya se encuentra autenticado en el sistema"))
        assertFalse(BalanceSms.isPotentialResponse("PAGOxMOVIL", "Usted se ha autenticado en la plataforma de pagos moviles, en el Banco Metropolitano"))
    }
}
