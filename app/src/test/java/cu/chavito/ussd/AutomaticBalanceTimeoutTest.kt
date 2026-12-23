package cu.chavito.ussd

import org.junit.Assert.assertEquals
import org.junit.Test

class AutomaticBalanceTimeoutTest {
    @Test fun distinguishesAuthenticationFromBalanceTimeout() {
        assertEquals(AutomaticFailure.AUTH_TIMEOUT, timeoutFailure(AutomaticPhase.AUTHENTICATING, false))
        assertEquals(AutomaticFailure.BALANCE_TIMEOUT, timeoutFailure(AutomaticPhase.QUERYING, false))
        assertEquals(AutomaticFailure.BALANCE_FORMAT, timeoutFailure(AutomaticPhase.QUERYING, true))
    }
}
