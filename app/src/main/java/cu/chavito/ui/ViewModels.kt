package cu.chavito.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cu.chavito.ChavitoApp
import cu.chavito.data.Card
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
data class HomeState(val loading: Boolean = true, val cards: List<Card> = emptyList(), val error: Boolean = false)
class HomeViewModel(app: ChavitoApp) : ViewModel() {
    private val mutable = MutableStateFlow(HomeState()); val state = mutable.asStateFlow()
    init { viewModelScope.launch(Dispatchers.IO) { try { app.cards.observeAll().collect { mutable.value = HomeState(loading = false, cards = it) } } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; mutable.value = HomeState(loading = false, error = true) } } }
}
data class DetailState(val loading: Boolean = true, val card: Card? = null)
class DetailViewModel(app: ChavitoApp, id: Long) : ViewModel() {
    private val mutable = MutableStateFlow(DetailState()); val state = mutable.asStateFlow()
    init { viewModelScope.launch(Dispatchers.IO) { try { app.cards.observe(id).collect { mutable.value = DetailState(false, it) } } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; mutable.value = DetailState(false, null) } } }
}
data class EditState(val loading: Boolean = false, val card: Card = Card(alias = "", bank = "", last4 = ""), val attempted: Boolean = false, val saving: Boolean = false, val done: Boolean = false, val error: Boolean = false, val missing: Boolean = false)
class EditViewModel(private val app: ChavitoApp, id: Long) : ViewModel() {
    private val mutable = MutableStateFlow(EditState(loading = id != 0L)); val state = mutable.asStateFlow()
    init { if (id != 0L) viewModelScope.launch { val card = withContext(Dispatchers.IO) { runCatching { app.cards.get(id) }.getOrNull() }; mutable.update { it.copy(loading = false, card = card ?: it.card, missing = card == null) } } }
    fun change(card: Card) { mutable.update { it.copy(card = card, error = false) } }
    fun save() {
        val current = mutable.value
        mutable.update { it.copy(attempted = true) }
        if (current.card.alias.isBlank() || !current.card.last4.matches(Regex("[0-9]{4}")) || current.saving) return
        viewModelScope.launch { mutable.update { it.copy(saving = true, error = false) }; val ok = withContext(Dispatchers.IO) { runCatching { app.cards.save(current.card.copy(alias = current.card.alias.trim(), bank = current.card.bank.trim())) }.isSuccess }; mutable.update { it.copy(saving = false, done = ok, error = !ok) } }
    }
    fun delete() { val card = mutable.value.card; if (mutable.value.saving) return; viewModelScope.launch { mutable.update { it.copy(saving = true) }; val ok = withContext(Dispatchers.IO) { runCatching { app.cards.delete(card) }.isSuccess }; mutable.update { it.copy(saving = false, done = ok, error = !ok) } } }
}
