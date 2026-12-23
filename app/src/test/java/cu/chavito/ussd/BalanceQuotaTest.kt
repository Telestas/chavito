package cu.chavito.ussd

import cu.chavito.data.BalanceRefreshControl
import org.junit.Assert.*
import org.junit.Test

class BalanceQuotaTest {
    @Test fun countsRequestsAndBlocksLocallyAtTwelve() {
        var control = BalanceRefreshControl()
        repeat(12) { assertTrue(BalanceQuota.canRequest(control, "2026-12-23")); control = BalanceQuota.reserve(control, "2026-12-23") }
        assertFalse(BalanceQuota.canRequest(control, "2026-12-23"))
        assertTrue(BalanceQuota.canRequest(control, "2026-12-24"))
    }
    @Test fun recognizesOnlyKnownBankQuotaMessages() {
        val rejected = "No se pudo procesar la solicitud de consulta de saldo, Ha superado la cantidad de consultas permitidas en el día"
        assertTrue(BalanceQuota.exhausted("PAGOxMOVIL", rejected))
        assertFalse(BalanceQuota.exhausted("otro", rejected))
        assertTrue(BalanceQuota.lastQuery("PAGOxMOVIL", ". Esta es su última consulta en el día. Solo se permiten 12 consultas diarias."))
        assertFalse(BalanceQuota.canRequest(BalanceRefreshControl(blockedDay = "2026-12-23"), "2026-12-23"))
    }
    @Test fun automaticAttemptOnlyOncePerDayManualCanStillBeRequested() {
        val control = BalanceRefreshControl(automaticDay = "2026-12-23")
        assertFalse(BalanceQuota.isDue(control, "2026-12-23", false))
        assertTrue(BalanceQuota.isDue(control, "2026-12-23", true))
        assertTrue(BalanceQuota.isDue(control, "2026-12-24", false))
    }
}
