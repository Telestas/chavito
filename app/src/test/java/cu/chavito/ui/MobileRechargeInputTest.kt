package cu.chavito.ui

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class MobileRechargeInputTest {
    @Test fun contactSelectionAcceptsOnlyCubanMobileNumbers() {
        assertEquals("51234567", MobileRechargeInput.contactPhone("+53 5123-4567"))
        assertEquals("61234567", MobileRechargeInput.contactPhone("(53) 61234567"))
        assertNull(MobileRechargeInput.contactPhone("+1 51234567"))
        assertNull(MobileRechargeInput.contactPhone("71234567"))
        assertNull(MobileRechargeInput.contactPhone("51234567 ext 9"))
    }
    @Test fun acceptsEightOrTenDigitsOnly() {
        assertTrue(MobileRechargeInput.validPhone("51234567"))
        assertTrue(MobileRechargeInput.validPhone("5351234567"))
        listOf("", "5123456", "512345678", "51234A67", "٥١٢٣٤٥٦٧").forEach { assertFalse(MobileRechargeInput.validPhone(it)) }
    }
    @Test fun parsesPositiveAmountsPrecisely() {
        assertEquals(BigDecimal("10.00"), MobileRechargeInput.parseAmount("10,00"))
        assertEquals(BigDecimal("1.00"), MobileRechargeInput.parseAmount("1.00"))
        listOf("", "0", "0.00", "-1", "1.234", "1,2.3", "361", "10.25", "9999999999", "NaN").forEach { assertNull(MobileRechargeInput.parseAmount(it)) }
    }
}
