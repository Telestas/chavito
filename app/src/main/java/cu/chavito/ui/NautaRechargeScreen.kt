package cu.chavito.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cu.chavito.R
import cu.chavito.ussd.AutomaticBalanceState
import cu.chavito.ussd.AutomaticPhase
import cu.chavito.ussd.NautaRechargeSms
import cu.chavito.ussd.TransfermovilEncoder
import java.math.RoundingMode
import java.util.UUID
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NautaRechargeScreen(home: HomeState, automatic: AutomaticBalanceState, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("nauta_pending", Context.MODE_PRIVATE) }
    val mobilePrefs = remember(context) { context.getSharedPreferences("recharge_pending", Context.MODE_PRIVATE) }
    var pending by remember { mutableStateOf(prefs.getBoolean("pending", false)) }
    var smsMatched by remember { mutableStateOf(prefs.getBoolean("sms_matched", false)) }
    var sending by remember { mutableStateOf(pending && System.currentTimeMillis() - prefs.getLong("started", 0L) in 0 until 45_000L) }
    var sendError by remember { mutableStateOf(false) }
    var acknowledge by remember { mutableStateOf(false) }
    var permissionVersion by remember { mutableIntStateOf(0) }
    var selectedSubscription by rememberSaveable { mutableStateOf<Int?>(null) }
    var sessionConfirmed by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        permissionVersion++
        sendError = grants.values.any { !it }
    }
    val permissionsGranted = remember(permissionVersion) {
        context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED &&
            context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED &&
            context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    }
    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "sms_matched") {
                smsMatched = prefs.getBoolean("sms_matched", false)
                if (smsMatched) sending = false
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val subscriptions = remember(permissionsGranted, permissionVersion) {
        if (!permissionsGranted) emptyList() else {
            val listed = runCatching {
                context.getSystemService(SubscriptionManager::class.java)?.activeSubscriptionInfoList.orEmpty()
                    .map { it.subscriptionId to "SIM ${it.simSlotIndex + 1} · ${it.displayName}" }
            }.getOrDefault(emptyList())
            if (listed.isNotEmpty()) listed else {
                val phone = context.getSystemService(TelephonyManager::class.java)
                val singleReady = runCatching {
                    val modemCount = if (phone == null) 0 else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) phone.activeModemCount else phone.phoneCount
                    phone != null && (0 until modemCount).count { phone.getSimState(it) == TelephonyManager.SIM_STATE_READY } == 1
                }.getOrDefault(false)
                if (singleReady) listOf(SubscriptionManager.INVALID_SUBSCRIPTION_ID to context.getString(R.string.nauta_default_sim)) else emptyList()
            }
        }
    }
    LaunchedEffect(subscriptions) {
        if (subscriptions.none { it.first == selectedSubscription }) selectedSubscription = subscriptions.singleOrNull()?.first
    }
    LaunchedEffect(sending) {
        if (sending) {
            val remaining = (45_000L - (System.currentTimeMillis() - prefs.getLong("started", 0L))).coerceIn(0L, 45_000L)
            delay(remaining)
            sending = false
        }
    }
    val cards = home.cards.filter { it.bank.equals("Metropolitano", true) || it.bank.equals("Banco Metropolitano", true) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var username by rememberSaveable { mutableStateOf("") }
    var accountType by rememberSaveable { mutableStateOf<String?>(null) }
    var amount by rememberSaveable { mutableStateOf("") }
    var confirmationPhone by rememberSaveable { mutableStateOf("") }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var review by remember { mutableStateOf(false) }
    LaunchedEffect(home.loading, home.primaryCardId, cards.map { it.id }) {
        if (!home.loading && cards.none { it.id == selectedId }) {
            selectedId = cards.firstOrNull { it.id == home.primaryCardId }?.id ?: cards.singleOrNull()?.id
        }
    }
    val selected = cards.find { it.id == selectedId }
    val parsedAmount = MobileRechargeInput.parseAmount(amount)
    val validUsername = NautaRechargeInput.validUsername(username) && NautaRechargeInput.matchesType(username, accountType)
    val validPhone = NautaRechargeInput.validConfirmationPhone(confirmationPhone)
    val validCard = selected?.cardNumber?.matches(Regex("[0-9]{16}")) == true && selected.cardNumber.takeLast(4) == selected.last4
    val bankBusy = automatic.phase == AutomaticPhase.AUTHENTICATING || automatic.phase == AutomaticPhase.QUERYING
    val simLabel = subscriptions.firstOrNull { it.first == selectedSubscription }?.second
    val typeLabel = when (accountType) {
        "international" -> stringResource(R.string.nauta_type_international)
        "national" -> stringResource(R.string.nauta_type_national)
        else -> ""
    }
    if (review && selected != null && parsedAmount != null && validUsername && validPhone && accountType != null && validCard) {
        AlertDialog(
            onDismissRequest = { review = false },
            title = { Text(stringResource(R.string.nauta_review_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.nauta_review_user, username.trim()))
                    Text(stringResource(R.string.nauta_review_type, typeLabel))
                    Text(stringResource(R.string.recharge_review_amount, parsedAmount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()))
                    if (confirmationPhone.isNotEmpty()) Text(stringResource(R.string.nauta_review_phone, confirmationPhone))
                    Text(stringResource(R.string.recharge_review_card, selected.alias, selected.last4))
                    Text(stringResource(R.string.nauta_review_sim, simLabel.orEmpty()))
                    Text(stringResource(R.string.nauta_send_note), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().clickable { sessionConfirmed = !sessionConfirmed }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sessionConfirmed, onCheckedChange = { sessionConfirmed = it })
                        Text(stringResource(R.string.nauta_session_confirm))
                    }
                }
            },
            confirmButton = { TextButton(onClick = {
                review = false
                when {
                    !permissionsGranted -> permission.launch(arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE, Manifest.permission.RECEIVE_SMS))
                    pending || mobilePrefs.getBoolean("pending", false) || bankBusy || simLabel == null -> sendError = true
                    else -> {
                        val phone = context.getSystemService(TelephonyManager::class.java)
                        val service = if (selectedSubscription == SubscriptionManager.INVALID_SUBSCRIPTION_ID) phone else phone?.createForSubscriptionId(selectedSubscription!!)
                        val command = runCatching {
                            TransfermovilEncoder.buildNautaRecharge(username.trim().substringBefore('@'), if (accountType == "international") 1 else 2, parsedAmount.toFloat().toString(), MobileRechargeInput.contactPhone(confirmationPhone) ?: "0000000", selected.cardNumber!!, context.getString(R.string.transfermovil_protocol_version))
                        }.getOrNull()
                        val attemptId = UUID.randomUUID().toString()
                        val domain = if (accountType == "international") "nauta.com.cu" else "nauta.co.cu"
                        val account = "${username.trim().substringBefore('@')}@$domain"
                        if (service == null || command == null || !prefs.edit().clear().putBoolean("pending", true).putString("attempt_id", attemptId).putLong("started", System.currentTimeMillis()).putString("amount", parsedAmount.toPlainString()).putString("account_hash", NautaRechargeSms.fingerprint(account, attemptId)).commit()) sendError = true
                        else {
                            pending = true; sending = true; sendError = false; smsMatched = false
                            try {
                                service.sendUssdRequest(command, object : TelephonyManager.UssdResponseCallback() {
                                    override fun onReceiveUssdResponse(telephonyManager: TelephonyManager, request: String, response: CharSequence) { if (prefs.getString("attempt_id", null) == attemptId) sending = false }
                                    override fun onReceiveUssdResponseFailed(telephonyManager: TelephonyManager, request: String, failureCode: Int) { if (prefs.getString("attempt_id", null) == attemptId) { sending = false; sendError = true } }
                                }, Handler(Looper.getMainLooper()))
                            } catch (_: RuntimeException) { sending = false; sendError = true }
                        }
                    }
                }
            }, enabled = sessionConfirmed && !pending && !sending && !bankBusy && simLabel != null) { Text(stringResource(R.string.recharge_send)) } },
            dismissButton = { TextButton(onClick = { review = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (acknowledge) AlertDialog(onDismissRequest = { acknowledge = false }, title = { Text(stringResource(R.string.recharge_ack_title)) }, text = { Text(stringResource(R.string.nauta_ack_message)) }, confirmButton = { TextButton(onClick = { if (prefs.edit().clear().commit()) { pending = false; smsMatched = false; sendError = false; acknowledge = false } }) { Text(stringResource(R.string.recharge_ack_confirm)) } }, dismissButton = { TextButton(onClick = { acknowledge = false }) { Text(stringResource(R.string.cancel)) } })
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.back)) }
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.nauta_title), style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.nauta_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = username, onValueChange = { username = it.take(80) }, modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.nauta_user)) }, singleLine = true,
                supportingText = { if (attempted && !validUsername) Text(stringResource(R.string.nauta_user_error)) },
                isError = attempted && !validUsername, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.nauta_type), style = MaterialTheme.typography.titleSmall)
            listOf("international" to R.string.nauta_type_international, "national" to R.string.nauta_type_national).forEach { (value, label) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { accountType = value }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = accountType == value, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(label))
                }
            }
            if (attempted && accountType == null) Text(stringResource(R.string.nauta_type_error), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = amount, onValueChange = { amount = it.filter { c -> c in '0'..'9' || c == '.' || c == ',' }.take(12) },
                modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.recharge_amount)) }, singleLine = true,
                supportingText = { if (attempted && parsedAmount == null) Text(stringResource(R.string.recharge_amount_error)) },
                isError = attempted && parsedAmount == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = confirmationPhone, onValueChange = { confirmationPhone = it.filter { c -> c in '0'..'9' }.take(10) },
                modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.nauta_confirmation_phone)) }, singleLine = true,
                supportingText = { if (attempted && !validPhone) Text(stringResource(R.string.recharge_phone_error)) },
                isError = attempted && !validPhone, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (cards.isNotEmpty()) expanded = it }) {
                OutlinedTextField(
                    value = selected?.let { stringResource(R.string.recharge_card_label, it.alias, it.last4) }.orEmpty(), onValueChange = {}, readOnly = true,
                    label = { Text(stringResource(R.string.recharge_reference_card)) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                    isError = attempted && selected == null, singleLine = true, shape = RoundedCornerShape(14.dp)
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    cards.forEach { card ->
                        DropdownMenuItem(text = { Text(stringResource(R.string.recharge_card_label, card.alias, card.last4)) }, onClick = { selectedId = card.id; expanded = false })
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(if (cards.isEmpty() && !home.loading) R.string.recharge_no_cards else R.string.nauta_card_help), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(16.dp))
            if (!permissionsGranted) {
                TextButton(onClick = { permission.launch(arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE, Manifest.permission.RECEIVE_SMS)) }) { Text(stringResource(R.string.nauta_grant_permissions)) }
            } else if (subscriptions.isEmpty()) {
                Text(stringResource(R.string.nauta_no_sim), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { permissionVersion++ }) { Text(stringResource(R.string.nauta_retry_sim)) }
            } else {
                Text(stringResource(R.string.nauta_choose_sim), style = MaterialTheme.typography.titleSmall)
                subscriptions.forEach { (id, label) ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { selectedSubscription = id }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedSubscription == id, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Button(onClick = { attempted = true; if (validUsername && validPhone && accountType != null && parsedAmount != null && validCard && simLabel != null) { sessionConfirmed = false; review = true } }, enabled = permissionsGranted && !pending && !sending && !bankBusy, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) {
                Text(stringResource(R.string.recharge_review_button), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
            if (attempted && selected != null && !validCard) Text(stringResource(R.string.nauta_card_error), color = MaterialTheme.colorScheme.error)
            if (pending) {
                if (smsMatched) {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.recharge_success_title), fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.nauta_paid_amount, prefs.getString("paid", "").orEmpty()))
                        Text(stringResource(R.string.nauta_transaction_id, prefs.getString("transaction", "").orEmpty()))
                    }
                } else Text(stringResource(if (sending) R.string.nauta_sending else R.string.nauta_pending), modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                if (!sending) TextButton(onClick = { acknowledge = true }) { Text(stringResource(R.string.recharge_ack_button)) }
            }
            if (sendError && !smsMatched) Text(stringResource(R.string.nauta_send_error), color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(32.dp))
        }
    }
}
