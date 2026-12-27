package cu.chavito.ussd

import cu.chavito.data.Card
import org.junit.Assert.*
import org.junit.Test

class AccountBalanceMatcherTest {
    private val header = "Banco Metropolitano La consulta de saldo fue completada.\nNombre Cuenta;Nro Cuenta; Saldo Disponible; Moneda\n"
    private val card = Card(id = 1, alias = "Una", bank = "Metropolitano", last4 = "1234", cardNumber = "9235950000001234")
    @Test fun matchesOnlyCompleteUniqueAccountNumbers() {
        val message = header + "Ahorro;9235950000001234;12.34;CUP\nOtra;9235950000005678;3.00;USD"
        assertEquals(mapOf(1L to AvailableBalance("12.34", "CUP", 123L)), AccountBalanceMatcher.match(listOf(card), "PAGOxMOVIL", message, 123L))
    }
    @Test fun doesNotGuessFromSuffixMaskedNumbersOrDuplicates() {
        assertEquals(mapOf(1L to AvailableBalance("3.00", "CUP", 1L)), AccountBalanceMatcher.match(listOf(card), "PAGOxMOVIL", header + "A;923595XXXXXX1234;3.00;CUP", 1))
        assertTrue(AccountBalanceMatcher.match(listOf(card.copy(cardNumber = "9235950000009999", last4 = "9999")), "PAGOxMOVIL", header + "A;9235950000001234;3.00;CUP", 1)!!.isEmpty())
        assertEquals(mapOf(1L to AvailableBalance("3.00", "CUP", 1L), 2L to AvailableBalance("3.00", "CUP", 1L)), AccountBalanceMatcher.match(listOf(card, card.copy(id = 2)), "PAGOxMOVIL", header + "A;9235950000001234;3.00;CUP", 1))
        assertTrue(AccountBalanceMatcher.match(listOf(card), "PAGOxMOVIL", header + "A;9235950000001234;3.00;CUP\nB;9235950000001234;4.00;USD", 1)!!.isEmpty())
    }
    @Test fun rejectsDifferentSenderOrUnparseableMessages() {
        assertNull(AccountBalanceMatcher.match(listOf(card), "otro", header + "A;9235950000001234;3.00;CUP", 1))
        assertNull(AccountBalanceMatcher.match(listOf(card), "PAGOxMOVIL", "Saldo: 1.00 CUP", 1))
    }
    @Test fun matchesAccountWhenDailyLimitNoticeFollows() {
        val message = header + "A;9235950000001234;12.34;CUP\n. Esta es su ultima consulta en el dia. Solo se permiten 12 consultas diarias."
        assertEquals(mapOf(1L to AvailableBalance("12.34", "CUP", 123L)), AccountBalanceMatcher.match(listOf(card), "PAGOxMOVIL", message, 123L))
    }
    @Test fun maskedNumbersRequireUniqueCardsAndRows() {
        val masked = "A;923595XXXXXX1234;12.34;CUP"
        val otherCard = card.copy(id = 2, cardNumber = "9235951111111234")
        assertTrue(AccountBalanceMatcher.match(listOf(card, otherCard), "PAGOxMOVIL", header + masked, 1)!!.isEmpty())
        assertTrue(AccountBalanceMatcher.match(listOf(card), "PAGOxMOVIL", header + masked + "\nB;923595XXXXXX1234;2.00;CUP", 1)!!.isEmpty())
        assertTrue(AccountBalanceMatcher.match(listOf(card), "PAGOxMOVIL", header + "A;XXXXXXXXXXXX1234;2.00;CUP", 1)!!.isEmpty())
    }
    @Test fun sameCardWithDifferentAliasesReceivesTheSameMaskedAccountBalance() {
        val duplicate = card.copy(id = 2, alias = "Otro alias")
        val message = header + "MLC;923111XXXXXX9999;0.01;USD\n;923595XXXXXX1234;1568.13;CUP"
        val balance = AvailableBalance("1568.13", "CUP", 123L)
        assertEquals(mapOf(1L to balance, 2L to balance), AccountBalanceMatcher.match(listOf(card, duplicate), "PAGOxMOVIL", message, 123L))
    }
    @Test fun changingCardSetInvalidatesCachedAssociation() {
        val signature = AccountBalanceMatcher.cardSetFingerprint(listOf(card))
        assertEquals(signature, AccountBalanceMatcher.cardSetFingerprint(listOf(card.copy(alias = "Otro nombre"))))
        assertNotEquals(signature, AccountBalanceMatcher.cardSetFingerprint(listOf(card, card.copy(id = 2, cardNumber = "9235951111111234"))))
    }
}
