package cu.chavito.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class MobileLineBalanceParserTest {
    @Test fun parsesObservedResponseWithoutAssigningLineExpiryToBonuses() {
        val text = "Saldo: 63.62 CUP. Datos: 750.08 MB. Voz: 00:04:58. SMS: 8. Linea activa hasta 25-10-27 vence 22-04-28."
        assertEquals(MobileLineBalance("63.62 CUP", "0.75 GB", "00:04:58", "8"), MobileLineBalanceParser.parse(text))
    }

    @Test fun handlesMissingFieldsAndUnrecognizedResponses() {
        assertEquals(MobileLineBalance("5,50 CUP", "2,5 GB", null, null), MobileLineBalanceParser.parse("Saldo: 5,50 CUP. Datos: 2,5 GB."))
        assertEquals(MobileLineBalance(null, null, null, null), MobileLineBalanceParser.parse("Servicio temporalmente no disponible"))
    }

    @Test fun identifiesSingleNamedBonusAndDoesNotGuessAmbiguousResponses() {
        assertEquals(MobileLineBonus(1, "10-12-26"), MobileLineBalanceParser.bonus("Datos.cu 300 MB vence 10-12-26."))
        assertEquals(MobileLineBonus(1, "20/12/2026"), MobileLineBalanceParser.bonus("WhatsApp ilimitado. Vence: 20/12/2026"))
        assertEquals(null, MobileLineBalanceParser.bonus("Su solicitud está siendo procesada"))
        assertEquals(null, MobileLineBalanceParser.bonus("Internet 2 GB; LTE 3 GB"))
    }
}
