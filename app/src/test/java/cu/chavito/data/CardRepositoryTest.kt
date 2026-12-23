package cu.chavito.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CardRepositoryTest {
    private class FakeDao : CardDao {
        val rows = MutableStateFlow<List<Card>>(emptyList())
        override fun observeAll() = rows
        override suspend fun get(id: Long) = rows.value.find { it.id == id }
        override fun observe(id: Long): kotlinx.coroutines.flow.Flow<Card?> = kotlinx.coroutines.flow.flow { emit(get(id)) }
        override suspend fun insert(card: Card): Long { val id = 1L; rows.value = rows.value + card.copy(id = id); return id }
        override suspend fun update(card: Card): Int { if (rows.value.none { it.id == card.id }) return 0; rows.value = rows.value.map { if (it.id == card.id) card else it }; return 1 }
        override suspend fun delete(card: Card): Int { if (rows.value.none { it.id == card.id }) return 0; rows.value = rows.value.filterNot { it.id == card.id }; return 1 }
    }
    @Test fun createUpdateDelete() = runBlocking {
        val dao = FakeDao(); val repo = CardRepository(dao)
        repo.save(Card(alias = "Casa", bank = "Banco", last4 = "0123", cardNumber = "0012345678900123"))
        val card = repo.get(1)!!; assertEquals("0123", card.last4); assertEquals("0012345678900123", card.cardNumber)
        repo.save(card.copy(alias = "Viaje")); assertEquals("Viaje", repo.get(1)?.alias)
        repo.delete(card); assertNull(repo.get(1))
    }
    @Test fun preservesLegacyCardAndAllowsAddingFullNumber() = runBlocking {
        val dao = FakeDao(); val repo = CardRepository(dao)
        val id = dao.insert(Card(alias = "Anterior", bank = "Banco", last4 = "0123"))
        val legacy = repo.get(id)!!
        repo.save(legacy.copy(alias = "Editada"))
        assertNull(repo.get(id)?.cardNumber)
        repo.save(legacy.copy(cardNumber = "0012345678900123"))
        assertEquals("0012345678900123", repo.get(id)?.cardNumber)
        assertEquals("0123", repo.get(id)?.last4)
    }
    @Test fun rejectsInvalidCards() = runBlocking {
        val repo = CardRepository(FakeDao())
        for (card in listOf(Card(alias = " ", bank = "", last4 = "1234"), Card(alias = "A", bank = "", last4 = "123"), Card(alias = "A", bank = "", last4 = "12a4"), Card(alias = "A", bank = "", last4 = "1234", cardNumber = "1234"), Card(alias = "A", bank = "", last4 = "1234", cardNumber = "0012345678900123"), Card(alias = "A", bank = "", last4 = "1234", cardNumber = "00123456789012a4"))) {
            assertTrue(runCatching { repo.save(card) }.exceptionOrNull() is IllegalArgumentException)
        }
    }
}
