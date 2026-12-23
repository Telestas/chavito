package cu.chavito.ui

import cu.chavito.data.Card
import org.junit.Assert.assertEquals
import org.junit.Test

class PrimaryCardTest {
    private val cards = listOf(
        Card(id = 1, alias = "A", bank = "Banco", last4 = "1111"),
        Card(id = 2, alias = "B", bank = "Banco", last4 = "2222"),
        Card(id = 3, alias = "C", bank = "Banco", last4 = "3333")
    )

    @Test fun chosenCardMovesFirstAndOtherCardsKeepTheirOrder() {
        assertEquals(listOf(3L, 1L, 2L), primaryFirst(cards, 3).map { it.id })
    }

    @Test fun noSelectionOrMissingSelectionKeepsOriginalOrder() {
        assertEquals(cards, primaryFirst(cards, null))
        assertEquals(cards, primaryFirst(cards, 99))
    }
}
