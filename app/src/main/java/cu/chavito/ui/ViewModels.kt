package cu.chavito.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import cu.chavito.ChavitoApp
import cu.chavito.data.Card
import cu.chavito.data.CardBankDetector
import cu.chavito.data.UssdFlow
import cu.chavito.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Factory<T : ViewModel>(private val create: () -> T) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST") override fun <V : ViewModel> create(modelClass: Class<V>): V = create() as V
}
data class SimpleState(val unused: Boolean = false)
class LockViewModel : ViewModel() { val state = MutableStateFlow(SimpleState()).asStateFlow() }
class SettingsViewModel : ViewModel() { val state = MutableStateFlow(SimpleState()).asStateFlow() }
data class HomeState(val loading: Boolean = true, val cards: List<Card> = emptyList(), val error: Boolean = false, val primaryCardId: Long? = null)

internal fun primaryFirst(cards: List<Card>, primaryCardId: Long?): List<Card> =
    if (primaryCardId == null) cards else cards.sortedBy { if (it.id == primaryCardId) 0 else 1 }

class HomeViewModel(app: ChavitoApp) : ViewModel() {
    private val prefs = app.getSharedPreferences("card_preferences", android.content.Context.MODE_PRIVATE)
    private val selected = MutableStateFlow(prefs.getLong("primary_card_id", 0L).takeIf { it > 0L })
    private val mutable = MutableStateFlow(HomeState()); val state = mutable.asStateFlow()
    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                combine(app.cards.observeAll(), selected) { cards, primary -> cards to primary }.collect { (cards, requested) ->
                    val primary = requested?.takeIf { id -> cards.any { it.id == id } }
                    if (requested != null && primary == null) {
                        prefs.edit().remove("primary_card_id").apply()
                        selected.value = null
                    }
                    mutable.value = HomeState(loading = false, cards = cards, primaryCardId = primary)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                mutable.value = HomeState(loading = false, error = true)
            }
        }
    }
    fun selectPrimary(cardId: Long?) {
        if (cardId != null && state.value.cards.none { it.id == cardId }) return
        if (cardId == null) prefs.edit().remove("primary_card_id").apply()
        else prefs.edit().putLong("primary_card_id", cardId).apply()
        selected.value = cardId
    }
}
data class DetailState(val loading: Boolean = true, val card: Card? = null, val authenticationCode: String = "", val accountsCode: String = "")
class DetailViewModel(private val app: ChavitoApp, private val id: Long) : ViewModel() {
    private val mutable = MutableStateFlow(DetailState()); val state = mutable.asStateFlow()
    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                app.cards.observe(id).collect { card ->
                    val steps = card?.ussdFlowId?.let { app.database.flows().get(it)?.steps }.orEmpty()
                    mutable.value = DetailState(
                        false, card,
                        steps.getOrNull(0)?.ifEmpty { null } ?: app.getString(R.string.metropolitano_default_ussd),
                        steps.getOrNull(1)?.ifEmpty { null } ?: app.getString(R.string.accounts_default_ussd)
                    )
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                mutable.value = DetailState(false, null)
            }
        }
    }
    suspend fun saveServiceCode(code: String, accounts: Boolean): Boolean = withContext(Dispatchers.IO) {
        try {
            app.database.withTransaction {
                val card = app.database.cards().get(id) ?: error("Card not found")
                val flows = app.database.flows()
                val existing = card.ussdFlowId?.let { flows.get(it) }
                val steps = existing?.steps?.toMutableList() ?: mutableListOf()
                val index = if (accounts) 1 else 0
                while (steps.size <= index) steps.add("")
                steps[index] = code
                val flowId = if (existing == null) {
                    flows.insert(UssdFlow(steps = steps))
                } else {
                    check(flows.update(existing.copy(steps = steps)) == 1)
                    existing.id
                }
                check(app.database.cards().update(card.copy(ussdFlowId = flowId)) == 1)
            }
            true
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            false
        }
    }
}
data class EditState(val loading: Boolean = false, val card: Card = Card(alias = "", bank = "", last4 = ""), val attempted: Boolean = false, val saving: Boolean = false, val done: Boolean = false, val error: Boolean = false, val missing: Boolean = false, val legacyCard: Boolean = false)
class EditViewModel(private val app: ChavitoApp, private val id: Long) : ViewModel() {
    private val mutable = MutableStateFlow(EditState(loading = id != 0L)); val state = mutable.asStateFlow()
    init { if (id != 0L) viewModelScope.launch { val card = withContext(Dispatchers.IO) { runCatching { app.cards.get(id) }.getOrNull() }; mutable.update { it.copy(loading = false, card = card ?: it.card, missing = card == null, legacyCard = card != null && card.cardNumber == null) } } }
    fun change(card: Card) {
        mutable.update { current ->
            val updated = if (id == 0L && card.cardNumber != current.card.cardNumber) {
                val bankResource = when (CardBankDetector.detect(card.cardNumber.orEmpty())) {
                    CardBankDetector.Type.BPA -> R.string.bank_bpa
                    CardBankDetector.Type.BANDEC -> R.string.bank_bandec
                    CardBankDetector.Type.METROPOLITANO -> R.string.bank_metropolitano
                    CardBankDetector.Type.BFI -> R.string.bank_bfi
                    CardBankDetector.Type.MI_TRANSFER -> R.string.bank_mitransfer
                    CardBankDetector.Type.CLASICA_EMP -> R.string.bank_clasica_emp
                    null -> null
                }
                card.copy(bank = bankResource?.let(app::getString).orEmpty())
            } else card
            current.copy(card = updated, error = false)
        }
    }
    fun save() {
        val current = mutable.value
        mutable.update { it.copy(attempted = true) }
        val number = current.card.cardNumber
        val validNumber = if (number == null) current.legacyCard && current.card.last4.matches(Regex("[0-9]{4}")) else number.matches(Regex("[0-9]{12,19}"))
        if (current.card.alias.isBlank() || !validNumber || current.saving) return
        val cardToSave = current.card.copy(alias = current.card.alias.trim(), bank = current.card.bank.trim(), last4 = number?.takeLast(4) ?: current.card.last4)
        viewModelScope.launch { mutable.update { it.copy(saving = true, error = false) }; val ok = withContext(Dispatchers.IO) { runCatching { app.cards.save(cardToSave) }.isSuccess }; mutable.update { it.copy(saving = false, done = ok, error = !ok) } }
    }
    fun delete() { val card = mutable.value.card; if (mutable.value.saving) return; viewModelScope.launch { mutable.update { it.copy(saving = true) }; val ok = withContext(Dispatchers.IO) { runCatching { app.cards.delete(card) }.isSuccess }; mutable.update { it.copy(saving = false, done = ok, error = !ok) } } }
}
