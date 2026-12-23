package cu.chavito.ussd

import org.junit.Assert.*
import org.junit.Test

class MetropolitanoBalanceParserTest {
    @Test fun parsesSingleBalanceWithoutAssigningACard() {
        val message = "Banco Metropolitano:  La consulta de saldo fue completada.\n Saldo Contable: CR 50.25 CUP\n Saldo Disponible: CR 40.00 CUP"
        assertEquals(MetropolitanoBalance.Single("CR 50.25 CUP", "CR 40.00 CUP"), MetropolitanoBalanceParser.parse("PAGOxMOVIL", message))
        assertNull(MetropolitanoBalanceParser.parse("otro", message))
    }

    @Test fun parsesMultipleAccountsAndKeepsOnlyLastFourDigits() {
        val message = "Banco Metropolitano La consulta de saldo fue completada.\n Nombre Cuenta;Nro Cuenta; Saldo Disponible; Moneda\nCta. MLC; 923595XXXXXX1234 ; 0.01; USD\n Ahorro; 9238950000005678 ; 5.06; CUP\n ; 9234950000000000 ; 17.45; CUP"
        val result = MetropolitanoBalanceParser.parse("PAGOxMOVIL", message) as MetropolitanoBalance.Accounts
        assertEquals(3, result.accounts.size)
        assertEquals(MetropolitanoBalance.Account("Cta. MLC", "1234", "0.01", "USD"), result.accounts[0])
        assertEquals(MetropolitanoBalance.Account("Ahorro", "5678", "5.06", "CUP"), result.accounts[1])
        assertEquals(MetropolitanoBalance.Account(null, "0000", "17.45", "CUP"), result.accounts[2])
    }

    @Test fun rejectsUnrelatedIncompleteAndMalformedMessages() {
        assertNull(MetropolitanoBalanceParser.parse("PAGOxMOVIL", "Banco Metropolitano: La consulta de saldo fue completada.\nSaldo Disponible: CR 1.00 CUP"))
        assertNull(MetropolitanoBalanceParser.parse("PAGOxMOVIL", "Banco Metropolitano La consulta de saldo fue completada.\nNombre Cuenta;Nro Cuenta; Saldo Disponible; Moneda\nAhorro; abc; 1.00; CUP"))
        assertNull(MetropolitanoBalanceParser.parse("PAGOxMOVIL", "Banco Metropolitano: otro aviso"))
    }
    @Test fun parsesAccountListWithDailyLimitNotice() {
        val header = "Banco Metropolitano La consulta de saldo fue completada.\nNombre Cuenta;Nro Cuenta; Saldo Disponible; Moneda\n"
        val row = "Ahorro; 923595XXXXXX1234; 5.06; CUP"
        val notice = "\n. Esta es su ultima consulta en el dia. Solo se permiten 12 consultas diarias."
        val parsed = MetropolitanoBalanceParser.parse("PAGOxMOVIL", header + row + notice) as MetropolitanoBalance.Accounts
        assertEquals(listOf(MetropolitanoBalance.Account("Ahorro", "1234", "5.06", "CUP")), parsed.accounts)
        assertNull(MetropolitanoBalanceParser.parse("PAGOxMOVIL", header + row + "\nOtro texto inesperado"))
    }
}
