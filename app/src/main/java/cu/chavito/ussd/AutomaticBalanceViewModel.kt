package cu.chavito.ussd

import android.Manifest
import android.content.pm.PackageManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.telephony.TelephonyManager
import androidx.room.withTransaction
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cu.chavito.ChavitoApp
import cu.chavito.data.Card
import cu.chavito.data.CachedBalance
import cu.chavito.data.BalanceRefreshControl
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import cu.chavito.security.TelebancaPinVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class AutomaticPhase { IDLE, AUTHENTICATING, QUERYING, COMPLETE, FAILED }
internal enum class AutomaticFailure { UNLOCK, PERMISSIONS, CARDS, PREPARATION, REQUEST, AUTH_TIMEOUT, BALANCE_TIMEOUT, BALANCE_FORMAT, PROCESSING, LIMIT }
internal fun timeoutFailure(phase: AutomaticPhase, sawBalanceMessage: Boolean): AutomaticFailure = when (phase) {
    AutomaticPhase.AUTHENTICATING -> AutomaticFailure.AUTH_TIMEOUT
    AutomaticPhase.QUERYING -> if (sawBalanceMessage) AutomaticFailure.BALANCE_FORMAT else AutomaticFailure.BALANCE_TIMEOUT
    else -> AutomaticFailure.PREPARATION
}
internal data class AutomaticBalanceState(
    val enabled: Boolean = false,
    val phase: AutomaticPhase = AutomaticPhase.IDLE,
    val balances: Map<Long, AvailableBalance> = emptyMap(),
    val failure: AutomaticFailure? = null,
    val retryToken: Int = 0
)

/** Coordinates one opt-in foreground refresh; PIN and SMS bodies are not persisted. */
internal class AutomaticBalanceViewModel(private val app: ChavitoApp) : ViewModel() {
    private val vault = TelebancaPinVault(app)
    private val mutable = MutableStateFlow(AutomaticBalanceState(enabled = vault.isEnabled))
    val state = mutable.asStateFlow()
    private var attempted = false
    private var receiver: BroadcastReceiver? = null
    private var timeout: Job? = null
    private var selectedCards: List<Card> = emptyList()
    private var verifiedNumbers: Map<Long, String> = emptyMap()
    private var verifiedFingerprint: String? = null
    private var generation = 0
    private var sawBalanceMessage = false
    private var manualRequested = false

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun refreshSetting() {
        stop()
        attempted = false
        verifiedNumbers = emptyMap()
        verifiedFingerprint = null
        mutable.value = AutomaticBalanceState(enabled = vault.isEnabled)
    }

    fun claimAttempt(): Boolean {
        if (attempted || !vault.isEnabled) return false
        attempted = true
        return true
    }

    /** Load the encrypted cache and claim at most one automatic attempt per device day. */
    suspend fun prepareAttempt(cards: List<Card>): Boolean {
        val isManual = manualRequested
        manualRequested = false
        return try {
            val day = today()
            val result = withContext(Dispatchers.IO) {
                val db = app.database
                db.withTransaction {
                    val dao = db.balanceCache()
                    val cached = dao.all()
                    val control = dao.control() ?: BalanceRefreshControl()
                    val allowed = BalanceQuota.canRequest(control, day)
                    val due = BalanceQuota.isDue(control, day, isManual)
                    if (allowed && due && !isManual) dao.saveControl(control.copy(automaticDay = day))
                    Triple(cached, allowed, due)
                }
            }
            if (!vault.isEnabled) return false
            val fingerprint = AccountBalanceMatcher.cardSetFingerprint(cards)
            val eligible = result.first.filter { saved -> saved.cardSetFingerprint == fingerprint && cards.any { it.id == saved.cardId && it.cardNumber == saved.cardNumber && it.bank == saved.bank } }
            verifiedNumbers = eligible.associate { it.cardId to it.cardNumber }
            verifiedFingerprint = fingerprint
            mutable.update { it.copy(balances = eligible.associate { saved -> saved.cardId to AvailableBalance(saved.amount, saved.currency, saved.timestamp) }) }
            when {
                !result.second -> { fail(AutomaticFailure.LIMIT); false }
                !result.third -> { mutable.update { it.copy(phase = AutomaticPhase.COMPLETE, failure = null) }; false }
                else -> true
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { fail(AutomaticFailure.PROCESSING); false }
    }

    fun balanceFor(card: Card, cards: List<Card>): AvailableBalance? = mutable.value.balances[card.id]
        ?.takeIf { verifiedFingerprint == AccountBalanceMatcher.cardSetFingerprint(cards) && card.cardNumber != null && verifiedNumbers[card.id] == card.cardNumber && (card.bank.equals("Metropolitano", true) || card.bank.equals("Banco Metropolitano", true)) }

    fun retry() {
        stop()
        attempted = false
        sawBalanceMessage = false
        manualRequested = true
        mutable.update { it.copy(phase = AutomaticPhase.IDLE, failure = null, retryToken = it.retryToken + 1) }
    }

    fun fail(reason: AutomaticFailure = AutomaticFailure.PREPARATION) {
        stop()
        mutable.update { it.copy(phase = AutomaticPhase.FAILED, failure = reason) }
    }

    fun startWithStoredPin(pin: CharArray, cards: List<Card>) {
        val expectedGeneration = generation
        mutable.update { it.copy(phase = AutomaticPhase.AUTHENTICATING, failure = null) }
        viewModelScope.launch {
            try {
                val bankCards = cards.filter { it.bank.equals("Metropolitano", true) || it.bank.equals("Banco Metropolitano", true) }
                val accesses = withContext(Dispatchers.IO) {
                    bankCards.map { card ->
                        val saved = card.ussdFlowId?.let { app.database.flows().get(it)?.steps?.getOrNull(0) }
                        val code = saved?.ifEmpty { null } ?: app.getString(cu.chavito.R.string.metropolitano_default_ussd)
                        if (code.matches(Regex("\\*[0-9]{3}\\*40\\*03#"))) code.substring(1, 4) else null
                    }.distinct()
                }
                if (generation != expectedGeneration || !vault.isEnabled) return@launch
                if (accesses.size != 1 || accesses.single() == null) { fail(); return@launch }
                start(pin, bankCards, accesses.single()!!, app.getString(cu.chavito.R.string.transfermovil_protocol_version))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { if (generation == expectedGeneration && vault.isEnabled) fail() }
            finally { pin.fill('\u0000') }
        }
    }

    private fun start(pin: CharArray, cards: List<Card>, access: String, version: String) {
        selectedCards = cards.toList()
        if (app.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) { pin.fill('\u0000'); fail(AutomaticFailure.PERMISSIONS); return }
        val phone = app.getSystemService(TelephonyManager::class.java)
        if (phone == null) { pin.fill('\u0000'); fail(); return }
        val request = try { TransfermovilEncoder.buildMetropolitanoRequest(String(pin), access, version) }
        catch (_: RuntimeException) { pin.fill('\u0000'); fail(); return }
        pin.fill('\u0000')
        val current = ++generation
        val listener = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION || current != generation) return
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                val sender = messages.firstOrNull()?.originatingAddress ?: return
                if (messages.any { it.originatingAddress != sender }) return
                val body = messages.joinToString("") { it.messageBody.orEmpty() }
                when (mutable.value.phase) {
                    AutomaticPhase.AUTHENTICATING -> if (AuthenticationSms.isMetropolitanoSuccess(sender, body) ||
                        (AuthenticationSms.isKnownSender(sender) && AuthenticationSms.isAlreadyAuthenticated(body))) queryAll(phone, access, current)
                    AutomaticPhase.QUERYING -> {
                        if (BalanceSms.isPotentialResponse(sender, body)) sawBalanceMessage = true
                        if (BalanceQuota.exhausted(sender, body)) {
                            stop()
                            val completedGeneration = generation
                            viewModelScope.launch {
                                try {
                                    withContext(Dispatchers.IO) { app.database.withTransaction {
                                        val dao = app.database.balanceCache()
                                        val control = dao.control() ?: BalanceRefreshControl()
                                        dao.saveControl(control.copy(blockedDay = today()))
                                    } }
                                    if (generation == completedGeneration && vault.isEnabled) fail(AutomaticFailure.LIMIT)
                                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                catch (_: Exception) { if (generation == completedGeneration) fail(AutomaticFailure.PROCESSING) }
                            }
                            return
                        }
                        if (MetropolitanoBalanceParser.parse(sender, body) !is MetropolitanoBalance.Accounts) return
                        val snapshot = selectedCards.toList()
                        stop()
                        val completedGeneration = generation
                        viewModelScope.launch {
                            try {
                                val currentCards = withContext(Dispatchers.IO) { snapshot.mapNotNull { app.cards.get(it.id) } }
                                if (generation != completedGeneration || !vault.isEnabled) return@launch
                                val unchanged = currentCards.filter { current -> snapshot.any { original -> original.id == current.id && original.cardNumber == current.cardNumber && original.bank == current.bank } }
                                val matched = AccountBalanceMatcher.match(unchanged, sender, body, System.currentTimeMillis()) ?: emptyMap()
                                val fingerprint = AccountBalanceMatcher.cardSetFingerprint(snapshot)
                                val newRows = unchanged.mapNotNull { card -> matched[card.id]?.let { balance -> CachedBalance(card.id, card.cardNumber!!, card.bank, balance.amount, balance.currency, balance.updatedAt, fingerprint) } }
                                withContext(Dispatchers.IO) { app.database.withTransaction {
                                    val dao = app.database.balanceCache()
                                    dao.clear()
                                    dao.putAll(newRows)
                                    if (BalanceQuota.lastQuery(sender, body)) {
                                        val control = dao.control() ?: BalanceRefreshControl()
                                        dao.saveControl(control.copy(blockedDay = today()))
                                    }
                                } }
                                if (generation != completedGeneration || !vault.isEnabled) return@launch
                                verifiedNumbers = unchanged.filter { matched.containsKey(it.id) }.associate { it.id to it.cardNumber!! }
                                verifiedFingerprint = fingerprint
                                mutable.update { it.copy(phase = AutomaticPhase.COMPLETE, balances = matched) }
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (_: Exception) { if (generation == completedGeneration && vault.isEnabled) fail(AutomaticFailure.PROCESSING) }
                        }
                    }
                    else -> Unit
                }
            }
        }
        receiver = listener
        try {
            val filter = IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
            if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(listener, filter, Context.RECEIVER_EXPORTED)
            else @Suppress("DEPRECATION") app.registerReceiver(listener, filter)
            mutable.update { it.copy(phase = AutomaticPhase.AUTHENTICATING, failure = null) }
            armTimeout(current)
            phone.sendUssdRequest(request, object : TelephonyManager.UssdResponseCallback() {
                override fun onReceiveUssdResponse(telephonyManager: TelephonyManager, request: String, response: CharSequence) {
                    if (current != generation || mutable.value.phase != AutomaticPhase.AUTHENTICATING) return
                    val message = response.toString()
                    if (AuthenticationSms.isAlreadyAuthenticated(message) || AuthenticationSms.isMetropolitanoSuccess("PAGOxMOVIL", message)) queryAll(phone, access, current)
                }
                override fun onReceiveUssdResponseFailed(telephonyManager: TelephonyManager, request: String, failureCode: Int) {
                    // Some networks deliver an SMS independently; the timeout remains active.
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: RuntimeException) { fail(AutomaticFailure.REQUEST) }
    }

    private fun queryAll(phone: TelephonyManager, access: String, current: Int) {
        if (current != generation || mutable.value.phase != AutomaticPhase.AUTHENTICATING) return
        if (app.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) { fail(AutomaticFailure.PERMISSIONS); return }
        sawBalanceMessage = false
        mutable.update { it.copy(phase = AutomaticPhase.QUERYING) }
        viewModelScope.launch {
            try {
                val reserved = withContext(Dispatchers.IO) { app.database.withTransaction {
                    val dao = app.database.balanceCache()
                    val control = dao.control() ?: BalanceRefreshControl()
                    val day = today()
                    if (!BalanceQuota.canRequest(control, day)) false
                    else { dao.saveControl(BalanceQuota.reserve(control, day)); true }
                } }
                if (current != generation || !vault.isEnabled) return@launch
                if (!reserved) { fail(AutomaticFailure.LIMIT); return@launch }
                armTimeout(current)
                if (app.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) { fail(AutomaticFailure.PERMISSIONS); return@launch }
                phone.sendUssdRequest("*$access*58#", object : TelephonyManager.UssdResponseCallback() {
                    override fun onReceiveUssdResponse(telephonyManager: TelephonyManager, request: String, response: CharSequence) = Unit
                    override fun onReceiveUssdResponseFailed(telephonyManager: TelephonyManager, request: String, failureCode: Int) = Unit
                }, Handler(Looper.getMainLooper()))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { if (current == generation) fail(AutomaticFailure.REQUEST) }
        }
    }

    private fun armTimeout(current: Int) {
        timeout?.cancel()
        timeout = viewModelScope.launch {
            delay(120_000L)
            if (current == generation) fail(timeoutFailure(mutable.value.phase, sawBalanceMessage))
        }
    }

    private fun stop() {
        generation++
        timeout?.cancel()
        timeout = null
        receiver?.let { runCatching { app.unregisterReceiver(it) } }
        receiver = null
        selectedCards = emptyList()
    }

    override fun onCleared() { stop(); super.onCleared() }
}
