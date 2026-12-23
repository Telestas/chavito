package cu.chavito.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cu.chavito.R
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private enum class LineBalanceStatus { NEED_PERMISSION, WAITING, LOADING, RECEIVED, ERROR }
private data class SimChoice(val subscriptionId: Int, val label: String)

/** Displays the network's response verbatim; never guesses an amount or a different SIM. */
@Composable
internal fun MobileLineBalancePanel(bankBusy: Boolean) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    var permission by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) }
    var requestNumber by remember { mutableIntStateOf(0) }
    var lastAttempt by remember { mutableIntStateOf(-1) }
    var status by remember { mutableStateOf(if (permission) LineBalanceStatus.WAITING else LineBalanceStatus.NEED_PERMISSION) }
    var response by remember { mutableStateOf<String?>(null) }
    var selection by remember { mutableStateOf<SimChoice?>(null) }
    var options by remember { mutableStateOf<List<SimChoice>>(emptyList()) }
    var showSimPicker by remember { mutableStateOf(false) }
    var showPermissionExplanation by remember { mutableStateOf(false) }
    var simError by remember { mutableStateOf<Int?>(null) }

    val showAvailableSims: () -> Unit = {
        if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            simError = R.string.mobile_sim_permission_denied
        } else {
            val found = runCatching {
                val manager = context.getSystemService(SubscriptionManager::class.java)
                manager?.activeSubscriptionInfoList.orEmpty().filter { it.subscriptionId >= 0 }.mapIndexed { index, info ->
                    val slot = if (info.simSlotIndex >= 0) info.simSlotIndex + 1 else index + 1
                    val label = context.getString(R.string.mobile_sim_slot, slot)
                    val name = info.displayName?.toString()?.trim().orEmpty().take(40)
                    SimChoice(info.subscriptionId, if (name.isBlank() || name.equals(label, ignoreCase = true)) label else context.getString(R.string.mobile_sim_named, label, name))
                }.distinctBy { it.subscriptionId }
            }.getOrNull()
            if (found.isNullOrEmpty()) simError = R.string.mobile_sim_unavailable
            else { options = found; simError = null; showSimPicker = true }
        }
    }
    val askSimPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showAvailableSims() else simError = R.string.mobile_sim_permission_denied
    }
    val askCallPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission = granted
        if (!granted) status = LineBalanceStatus.NEED_PERMISSION
    }
    if (showPermissionExplanation) AlertDialog(
        onDismissRequest = { showPermissionExplanation = false },
        title = { Text(stringResource(R.string.mobile_sim_permission_title)) },
        text = { Text(stringResource(R.string.mobile_sim_permission_explanation)) },
        confirmButton = { TextButton(onClick = { showPermissionExplanation = false; askSimPermission.launch(Manifest.permission.READ_PHONE_STATE) }) { Text(stringResource(R.string.mobile_sim_continue)) } },
        dismissButton = { TextButton(onClick = { showPermissionExplanation = false }) { Text(stringResource(R.string.cancel)) } }
    )
    if (showSimPicker) AlertDialog(
        onDismissRequest = { showSimPicker = false },
        title = { Text(stringResource(R.string.mobile_sim_choose)) },
        text = {
            Column {
                TextButton(onClick = { selection = null; response = null; showSimPicker = false; requestNumber++ }) { Text(stringResource(R.string.mobile_sim_default)) }
                options.forEach { choice ->
                    TextButton(onClick = { selection = choice; response = null; showSimPicker = false; requestNumber++ }) { Text(choice.label) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { showSimPicker = false }) { Text(stringResource(R.string.cancel)) } }
    )
    LaunchedEffect(permission, bankBusy, requestNumber) {
        when {
            !permission -> status = LineBalanceStatus.NEED_PERMISSION
            bankBusy -> status = if (status == LineBalanceStatus.LOADING) LineBalanceStatus.ERROR else LineBalanceStatus.WAITING
            lastAttempt != requestNumber -> {
                lastAttempt = requestNumber
                response = null
                status = LineBalanceStatus.LOADING
                val text = withTimeoutOrNull(45_000L) { requestLineBalance(appContext, selection?.subscriptionId) }
                response = text
                status = if (text.isNullOrBlank()) LineBalanceStatus.ERROR else LineBalanceStatus.RECEIVED
            }
            status == LineBalanceStatus.WAITING -> status = LineBalanceStatus.ERROR
        }
    }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(16.dp)) {
        Text(stringResource(R.string.mobile_line_balance_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.mobile_line_balance_selected, selection?.label ?: stringResource(R.string.mobile_sim_default)), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.mobile_line_balance_description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(8.dp))
        when (status) {
            LineBalanceStatus.NEED_PERMISSION -> Text(stringResource(R.string.mobile_line_balance_permission), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LineBalanceStatus.WAITING -> Text(stringResource(R.string.mobile_line_balance_wait), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LineBalanceStatus.LOADING -> Text(stringResource(R.string.mobile_line_balance_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LineBalanceStatus.RECEIVED -> Text(response.orEmpty(), style = MaterialTheme.typography.bodyMedium)
            LineBalanceStatus.ERROR -> Text(stringResource(R.string.mobile_line_balance_error), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        simError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = {
                if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) askCallPermission.launch(Manifest.permission.CALL_PHONE)
                else { permission = true; requestNumber++ }
            }, enabled = !bankBusy && status != LineBalanceStatus.LOADING) { Text(stringResource(R.string.mobile_line_balance_refresh)) }
            TextButton(onClick = {
                if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) showAvailableSims()
                else showPermissionExplanation = true
            }, enabled = !bankBusy && status != LineBalanceStatus.LOADING) { Text(stringResource(R.string.mobile_sim_choose)) }
        }
    }
}

private suspend fun requestLineBalance(context: Context, subscriptionId: Int?): String? {
    if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) return null
    val defaultPhone = context.getSystemService(TelephonyManager::class.java) ?: return null
    val phone = if (subscriptionId == null) defaultPhone else {
        if (context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) return null
        val available = try { context.getSystemService(SubscriptionManager::class.java)?.activeSubscriptionInfoList.orEmpty().any { it.subscriptionId == subscriptionId } }
            catch (_: RuntimeException) { false }
        if (!available) return null
        try { defaultPhone.createForSubscriptionId(subscriptionId) } catch (_: RuntimeException) { return null }
    }
    return suspendCancellableCoroutine { continuation ->
        try {
            phone.sendUssdRequest(context.getString(R.string.mobile_line_balance_ussd), object : TelephonyManager.UssdResponseCallback() {
                override fun onReceiveUssdResponse(telephonyManager: TelephonyManager, request: String, response: CharSequence) {
                    if (continuation.isActive) continuation.resume(response.toString().trim().takeIf { it.isNotEmpty() })
                }
                override fun onReceiveUssdResponseFailed(telephonyManager: TelephonyManager, request: String, failureCode: Int) {
                    if (continuation.isActive) continuation.resume(null)
                }
            }, Handler(Looper.getMainLooper()))
        } catch (_: RuntimeException) { if (continuation.isActive) continuation.resume(null) }
    }
}
