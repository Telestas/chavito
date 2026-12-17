package cu.chavito.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

@Entity(tableName = "cards")
data class Card(@PrimaryKey(autoGenerate = true) val id: Long = 0, val alias: String, val bank: String, val last4: String, val ussdFlowId: Long? = null)
@Entity(tableName = "balance_queries", foreignKeys = [ForeignKey(entity = Card::class, parentColumns = ["id"], childColumns = ["cardId"], onDelete = ForeignKey.CASCADE)], indices = [Index("cardId")])
data class BalanceQuery(@PrimaryKey(autoGenerate = true) val id: Long = 0, val cardId: Long, val balance: String?, val rawResponse: String, val timestamp: Long, val success: Boolean)
@Entity(tableName = "ussd_flows")
data class UssdFlow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val steps: List<String> = emptyList(), val balanceRegex: String = "")
class Converters {
    @TypeConverter fun encode(value: List<String>): String = JSONArray(value).toString()
    @TypeConverter fun decode(value: String): List<String> = JSONArray(value).let { a -> List(a.length()) { a.getString(it) } }
}
@Dao interface CardDao {
    @Query("SELECT * FROM cards ORDER BY alias COLLATE NOCASE, id") fun observeAll(): Flow<List<Card>>
    @Query("SELECT * FROM cards WHERE id = :id") suspend fun get(id: Long): Card?
    @Query("SELECT * FROM cards WHERE id = :id") fun observe(id: Long): Flow<Card?>
    @Insert suspend fun insert(card: Card): Long
    @Update suspend fun update(card: Card): Int
    @Delete suspend fun delete(card: Card): Int
}
@Dao interface BalanceQueryDao {
    @Query("SELECT * FROM balance_queries WHERE cardId = :cardId ORDER BY timestamp DESC") fun observeForCard(cardId: Long): Flow<List<BalanceQuery>>
    @Insert suspend fun insert(query: BalanceQuery): Long
}
@Dao interface UssdFlowDao {
    @Query("SELECT * FROM ussd_flows ORDER BY id") fun observeAll(): Flow<List<UssdFlow>>
    @Query("SELECT * FROM ussd_flows WHERE id = :id") suspend fun get(id: Long): UssdFlow?
    @Insert suspend fun insert(flow: UssdFlow): Long
    @Update suspend fun update(flow: UssdFlow): Int
    @Delete suspend fun delete(flow: UssdFlow): Int
}
@Database(entities = [Card::class, BalanceQuery::class, UssdFlow::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class ChavitoDatabase : RoomDatabase() {
    abstract fun cards(): CardDao
    abstract fun queries(): BalanceQueryDao
    abstract fun flows(): UssdFlowDao
}
class CardRepository(private val dao: CardDao) {
    fun observeAll() = dao.observeAll()
    fun observe(id: Long) = dao.observe(id)
    suspend fun get(id: Long) = dao.get(id)
    suspend fun save(card: Card) { require(card.alias.isNotBlank() && card.last4.matches(Regex("[0-9]{4}"))); if (card.id == 0L) dao.insert(card) else check(dao.update(card) == 1) }
    suspend fun delete(card: Card) { check(dao.delete(card) == 1) }
}
class BalanceQueryRepository(private val dao: BalanceQueryDao) { fun observeForCard(id: Long) = dao.observeForCard(id); suspend fun add(query: BalanceQuery) = dao.insert(query) }
class UssdFlowRepository(private val dao: UssdFlowDao) { fun observeAll() = dao.observeAll(); suspend fun get(id: Long) = dao.get(id); suspend fun add(flow: UssdFlow) = dao.insert(flow); suspend fun update(flow: UssdFlow) = dao.update(flow); suspend fun delete(flow: UssdFlow) = dao.delete(flow) }
