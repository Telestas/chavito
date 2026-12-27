package cu.chavito.ui

import org.junit.Assert.*
import org.junit.Test

class NautaRechargeInputTest {
    @Test fun acceptsUsernamesAndCompleteAddressesWithoutUsSDControlCharacters() {
        assertTrue(NautaRechargeInput.validUsername("usuario.ejemplo"))
        assertTrue(NautaRechargeInput.validUsername("usuario@nauta.com.cu"))
        assertFalse(NautaRechargeInput.validUsername("usuario@ejemplo.cu"))
        assertTrue(NautaRechargeInput.matchesType("usuario@nauta.com.cu", "international"))
        assertFalse(NautaRechargeInput.matchesType("usuario@nauta.com.cu", "national"))
        listOf("", "  ", "a b", "@ejemplo", "nombre@", "a@@b", "a*b", "a#b").forEach { assertFalse(NautaRechargeInput.validUsername(it)) }
    }
    @Test fun confirmationPhoneIsOptionalButMustBeValidWhenPresent() {
        assertTrue(NautaRechargeInput.validConfirmationPhone(""))
        assertTrue(NautaRechargeInput.validConfirmationPhone("51234567"))
        assertFalse(NautaRechargeInput.validConfirmationPhone("123"))
    }
}
