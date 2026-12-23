package cu.chavito.ui

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class MobileRechargeInputTest {
    @Test fun acceptsEightOrTenDigitsOnly() {
        assertTrue(MobileRechargeInput.validPhone("51234567"))
        assertTrue(MobileRechargeInput.validPhone("5351234567"))
        listOf("", "5123456", "512345678", "51234A67", "٥١٢٣٤٥٦٧").forEach { assertFalse(MobileRechargeInput.validPhone(it)) }
    }
    @Test fun parsesPositiveAmountsPrecisely() {
        assertEquals(BigDecimal("10.25"), MobileRechargeInput.parseAmount("10,25"))
        assertEquals(BigDecimal("1.00"), MobileRechargeInput.parseAmount("1.00"))
        listOf("", "0", "0.00", "-1", "1.234", "1,2.3", "9999999999", "NaN").forEach { assertNull(MobileRechargeInput.parseAmount(it)) }
    }
}
