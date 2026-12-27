package cu.chavito.ui

import android.content.Intent
import android.Manifest
import android.animation.ValueAnimator
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cu.chavito.R
import cu.chavito.data.Card
import cu.chavito.ussd.AutomaticBalanceState
import cu.chavito.ussd.AutomaticPhase
import cu.chavito.ussd.TransfermovilEncoder
import cu.chavito.ussd.RechargeSms
import java.math.RoundingMode
import java.util.UUID
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileRechargeScreen(home: HomeState, automatic: AutomaticBalanceState, onBack: () -> Unit) {
    val context = LocalContext.current
    val cards = home.cards.filter { it.bank.equals("Metropolitano", true) || it.bank.equals("Banco Metropolitano", true) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var phone by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var review by remember { mutableStateOf(false) }
    var contactError by remember { mutableStateOf(false) }
    val attemptPrefs = remember(context) { context.getSharedPreferences("recharge_pending", Context.MODE_PRIVATE) }
    var pending by remember { mutableStateOf(attemptPrefs.getBoolean("pending", false)) }
    var smsMatched by remember { mutableStateOf(attemptPrefs.getBoolean("sms_matched", false)) }
    var smsLimit by remember { mutableStateOf(attemptPrefs.getBoolean("sms_limit", false)) }
    var sending by remember { mutableStateOf(false) }
    var lineBusy by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<Int?>(null) }
    var acknowledge by remember { mutableStateOf(false) }
    LaunchedEffect(attemptPrefs) { attemptPrefs.edit().remove("ussd_response").apply() }
    LaunchedEffect(sending) {
        if (sending) {
            delay(45_000L)
            if (sending) { sending = false; sendError = R.string.recharge_result_unknown }
        }
    }
    DisposableEffect(attemptPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "sms_matched") smsMatched = attemptPrefs.getBoolean("sms_matched", false)
            if (key == "sms_limit") smsLimit = attemptPrefs.getBoolean("sms_limit", false)
        }
        attemptPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { attemptPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val phonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { !it }) sendError = R.string.recharge_phone_permission
    }
    val contactPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            val number = runCatching {
                context.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull()?.let(MobileRechargeInput::contactPhone)
            if (number != null) { phone = number; contactError = false } else contactError = true
        }
    }
    LaunchedEffect(home.loading, home.primaryCardId, cards.map { it.id }) {
        if (!home.loading && cards.none { it.id == selectedId }) {
            selectedId = cards.firstOrNull { it.id == home.primaryCardId }?.id ?: cards.singleOrNull()?.id
        }
    }
    val selected = cards.find { it.id == selectedId }
    val parsedAmount = MobileRechargeInput.parseAmount(amount)
    val validPhone = MobileRechargeInput.validPhone(phone)
    if (review && selected != null && parsedAmount != null && validPhone) {
        AlertDialog(
            onDismissRequest = { review = false },
            title = { Text(stringResource(R.string.recharge_review_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.recharge_review_phone, phone))
                    Text(stringResource(R.string.recharge_review_amount, parsedAmount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()))
                    Text(stringResource(R.string.recharge_review_card, selected.alias, selected.last4))
                    Text(stringResource(R.string.recharge_send_confirmation), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = {
                review = false
                val phoneService = context.getSystemService(TelephonyManager::class.java)
                when {
                    context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED || context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED -> phonePermission.launch(arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.RECEIVE_SMS))
                    pending || sending || lineBusy || automatic.phase == AutomaticPhase.AUTHENTICATING || automatic.phase == AutomaticPhase.QUERYING -> sendError = R.string.recharge_busy
                    phoneService == null -> sendError = R.string.recharge_not_sent
                    else -> {
                        val localNumber = MobileRechargeInput.contactPhone(phone)
                        val command = runCatching { TransfermovilEncoder.buildMobileRecharge(localNumber!!, parsedAmount.intValueExact(), context.getString(R.string.transfermovil_protocol_version)) }.getOrNull()
                        if (command == null) sendError = R.string.recharge_not_sent
                        else {
                            val attemptId = UUID.randomUUID().toString()
                            val stored = attemptPrefs.edit().clear().putBoolean("pending", true).putString("last4", localNumber!!.takeLast(4))
                                .putString("amount", parsedAmount.toPlainString()).putString("id", attemptId)
                                .putString("phone_hash", RechargeSms.fingerprint(localNumber, attemptId)).putLong("started", System.currentTimeMillis()).commit()
                            if (!stored) { sendError = R.string.recharge_not_sent; return@TextButton }
                            pending = true
                            smsMatched = false
                            smsLimit = false
                            sending = true
                            sendError = null
                            try {
                                phoneService.sendUssdRequest(command, object : TelephonyManager.UssdResponseCallback() {
                                    override fun onReceiveUssdResponse(telephonyManager: TelephonyManager, request: String, result: CharSequence) {
                                        if (attemptPrefs.getString("id", null) != attemptId) return
                                        sending = false
                                    }
                                    override fun onReceiveUssdResponseFailed(telephonyManager: TelephonyManager, request: String, failureCode: Int) {
                                        if (attemptPrefs.getString("id", null) != attemptId) return
                                        sending = false
                                        sendError = R.string.recharge_result_unknown
                                    }
                                }, Handler(Looper.getMainLooper()))
                            } catch (_: RuntimeException) { sending = false; sendError = R.string.recharge_result_unknown }
                        }
                    }
                }
            }, enabled = !pending && !sending && !lineBusy) { Text(stringResource(R.string.recharge_send)) } },
            dismissButton = { TextButton(onClick = { review = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (acknowledge) AlertDialog(
        onDismissRequest = { acknowledge = false },
        title = { Text(stringResource(R.string.recharge_ack_title)) },
        text = { Text(stringResource(R.string.recharge_ack_message)) },
        confirmButton = { TextButton(onClick = {
            if (attemptPrefs.edit().clear().commit()) { pending = false; smsMatched = false; smsLimit = false; sendError = null; acknowledge = false }
            else sendError = R.string.recharge_save_error
        }) { Text(stringResource(R.string.recharge_ack_confirm)) } },
        dismissButton = { TextButton(onClick = { acknowledge = false }) { Text(stringResource(R.string.cancel)) } }
    )
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.back)) }
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.recharge_mobile_title), style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(18.dp))
            MobileLineBalancePanel(bankBusy = sending || automatic.phase == AutomaticPhase.AUTHENTICATING || automatic.phase == AutomaticPhase.QUERYING, onBusyChanged = { lineBusy = it })
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.recharge_mobile_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = phone, onValueChange = { phone = it.filter { c -> c in '0'..'9' }.take(10); contactError = false },
                modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.recharge_phone)) },
                supportingText = { if (contactError || attempted && !validPhone) Text(stringResource(if (contactError) R.string.recharge_contact_error else R.string.recharge_phone_error)) },
                isError = contactError || attempted && !validPhone, singleLine = true,
                trailingIcon = {
                    IconButton(onClick = {
                        contactError = false
                        runCatching { contactPicker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }
                            .onFailure { contactError = true }
                    }) { Icon(painterResource(R.drawable.ic_recharge_contact), contentDescription = stringResource(R.string.recharge_choose_contact)) }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = amount, onValueChange = { amount = it.filter { c -> c in '0'..'9' || c == '.' || c == ',' }.take(12) },
                modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.recharge_amount)) },
                supportingText = { if (attempted && parsedAmount == null) Text(stringResource(R.string.recharge_amount_error)) },
                isError = attempted && parsedAmount == null, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(8.dp))
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { if (cards.isNotEmpty()) expanded = it }) {
                OutlinedTextField(
                    value = selected?.let { stringResource(R.string.recharge_card_label, it.alias, it.last4) }.orEmpty(),
                    onValueChange = {}, readOnly = true,
                    label = { Text(stringResource(R.string.recharge_reference_card)) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                    isError = attempted && selected == null, singleLine = true, shape = RoundedCornerShape(14.dp)
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    cards.forEach { card: Card ->
                        DropdownMenuItem(text = { Text(stringResource(R.string.recharge_card_label, card.alias, card.last4)) }, onClick = { selectedId = card.id; expanded = false })
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(if (cards.isEmpty() && !home.loading) R.string.recharge_no_cards else R.string.recharge_reference_help), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(24.dp))
            Button(onClick = { attempted = true; if (validPhone && parsedAmount != null && selected != null) review = true }, enabled = !pending && !sending && !lineBusy && automatic.phase != AutomaticPhase.AUTHENTICATING && automatic.phase != AutomaticPhase.QUERYING, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) {
                Text(stringResource(R.string.recharge_review_button), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
            if (pending) {
                val last4 = attemptPrefs.getString("last4", "").orEmpty()
                val savedAmount = attemptPrefs.getString("amount", "").orEmpty()
                if (smsMatched || smsLimit) {
                    RechargeResult(success = smsMatched, date = attemptPrefs.getString("after_date", "").orEmpty())
                } else Text(stringResource(if (sending) R.string.recharge_sending else R.string.recharge_pending, last4, savedAmount), modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                if (!sending) TextButton(onClick = { acknowledge = true }) { Text(stringResource(R.string.recharge_ack_button)) }
            }
            if (!smsMatched && !smsLimit) sendError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun RechargeResult(success: Boolean, date: String) {
    val scale = remember(success) { Animatable(if (ValueAnimator.areAnimatorsEnabled()) 0f else 1f) }
    LaunchedEffect(success) {
        if (ValueAnimator.areAnimatorsEnabled()) scale.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }
    val color = if (success) Color(0xFF3AAE77) else MaterialTheme.colorScheme.error
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.size(64.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
            drawCircle(color.copy(alpha = .16f))
            val width = 3.dp.toPx()
            if (success) {
                val path = Path().apply { moveTo(size.width * .27f, size.height * .51f); lineTo(size.width * .44f, size.height * .67f); lineTo(size.width * .75f, size.height * .33f) }
                drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round))
            } else {
                drawLine(color, Offset(size.width * .34f, size.height * .34f), Offset(size.width * .66f, size.height * .66f), width, cap = StrokeCap.Round)
                drawLine(color, Offset(size.width * .66f, size.height * .34f), Offset(size.width * .34f, size.height * .66f), width, cap = StrokeCap.Round)
            }
        }
        Text(stringResource(if (success) R.string.recharge_success_title else R.string.recharge_failure_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (!success && date.isNotBlank()) Text(stringResource(R.string.recharge_limit_message, date), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}
