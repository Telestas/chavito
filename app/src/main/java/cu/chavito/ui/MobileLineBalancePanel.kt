package cu.chavito.ui

import android.Manifest
import android.animation.ValueAnimator
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cu.chavito.R
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private enum class LineBalanceStatus { NEED_PERMISSION, WAITING, LOADING, RECEIVED, ERROR }

/** Shows recognized fields for the default mobile line. */
@Composable
internal fun MobileLineBalancePanel(bankBusy: Boolean, onBusyChanged: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    var permission by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) }
    var requestNumber by remember { mutableIntStateOf(0) }
    var lastAttempt by remember { mutableIntStateOf(-1) }
    var status by remember { mutableStateOf(if (permission) LineBalanceStatus.WAITING else LineBalanceStatus.NEED_PERMISSION) }
    var response by remember { mutableStateOf<String?>(null) }
    var bundlesResponse by remember { mutableStateOf<String?>(null) }
    var loadingBonuses by remember { mutableStateOf(false) }
    LaunchedEffect(status, loadingBonuses) { onBusyChanged(status == LineBalanceStatus.LOADING || loadingBonuses) }
    DisposableEffect(Unit) { onDispose { onBusyChanged(false) } }
    val askCallPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission = granted
        if (!granted) status = LineBalanceStatus.NEED_PERMISSION
    }
    LaunchedEffect(permission, bankBusy, requestNumber) {
        when {
            !permission -> status = LineBalanceStatus.NEED_PERMISSION
            bankBusy -> status = if (status == LineBalanceStatus.LOADING) LineBalanceStatus.ERROR else LineBalanceStatus.WAITING
            lastAttempt != requestNumber -> {
                lastAttempt = requestNumber
                response = null
                bundlesResponse = null
                loadingBonuses = false
                status = LineBalanceStatus.LOADING
                val text = withTimeoutOrNull(45_000L) { requestLineBalance(appContext, appContext.getString(R.string.mobile_line_balance_ussd)) }
                response = text
                status = if (text.isNullOrBlank()) LineBalanceStatus.ERROR else LineBalanceStatus.RECEIVED
                if (!text.isNullOrBlank()) {
                    loadingBonuses = true
                    try {
                        bundlesResponse = withTimeoutOrNull(45_000L) {
                            requestLineBalance(appContext, appContext.getString(R.string.mobile_line_bundles_ussd))
                        }
                    } finally { loadingBonuses = false }
                }
            }
            status == LineBalanceStatus.WAITING -> status = LineBalanceStatus.ERROR
        }
    }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.mobile_line_balance_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            IconButton(onClick = {
                if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) askCallPermission.launch(Manifest.permission.CALL_PHONE)
                else { permission = true; requestNumber++ }
            }, enabled = !bankBusy && status != LineBalanceStatus.LOADING && !loadingBonuses) {
                Icon(painterResource(R.drawable.ic_refresh), contentDescription = stringResource(R.string.mobile_line_balance_refresh))
            }
        }
        when (status) {
            LineBalanceStatus.NEED_PERMISSION -> Text(stringResource(R.string.mobile_line_balance_permission), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LineBalanceStatus.WAITING -> Text(stringResource(R.string.mobile_line_balance_wait), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LineBalanceStatus.LOADING -> Text(stringResource(R.string.mobile_line_balance_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LineBalanceStatus.RECEIVED -> MobileLineBalanceSummary(response.orEmpty(), bundlesResponse, loadingBonuses)
            LineBalanceStatus.ERROR -> Text(stringResource(R.string.mobile_line_balance_error), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

    }
}

@Composable
private fun MobileLineBalanceSummary(response: String, bundlesResponse: String?, loadingBonuses: Boolean) {
    val summary = remember(response) { MobileLineBalanceParser.parse(response) }
    val bonus = remember(bundlesResponse) { bundlesResponse?.let(MobileLineBalanceParser::bonus) }
    val unavailable = stringResource(R.string.mobile_line_unavailable)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(animatedLineBalance(summary.balance) ?: unavailable, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineInfoCard(stringResource(R.string.mobile_line_internet), summary.internet ?: unavailable, R.drawable.ic_line_internet, Modifier.weight(1f))
            LineInfoCard(stringResource(R.string.mobile_line_minutes), summary.voice ?: unavailable, R.drawable.ic_line_minutes, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LineInfoCard(stringResource(R.string.mobile_line_messages), summary.messages ?: unavailable, R.drawable.ic_line_messages, Modifier.weight(1f))
            val bonusValue = bonus?.let { stringResource(R.string.mobile_line_bonus_count, it.count) }
                ?: bundlesResponse ?: stringResource(if (loadingBonuses) R.string.mobile_line_balance_loading else R.string.mobile_line_bonuses_unavailable)
            LineInfoCard(stringResource(R.string.mobile_line_bonuses), bonusValue, R.drawable.ic_line_bonus, Modifier.weight(1f), bonus?.expiry?.let { stringResource(R.string.mobile_line_bonus_expiry, it) })
        }
    }
}

@Composable
private fun LineInfoCard(title: String, value: String, icon: Int, modifier: Modifier = Modifier, detail: String? = null) {
    Column(modifier.heightIn(min = 100.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(18.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(5.dp))
        Text(value, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
        if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun animatedLineBalance(balance: String?): String? {
    val amountText = balance?.substringBefore(' ') ?: return null
    val target = remember(amountText) { amountText.replace(',', '.').toBigDecimalOrNull() } ?: return balance
    val progress = remember(amountText) { Animatable(if (ValueAnimator.areAnimatorsEnabled()) 0f else 1f) }
    LaunchedEffect(amountText) {
        if (ValueAnimator.areAnimatorsEnabled()) progress.animateTo(1f, tween(1400, easing = FastOutSlowInEasing))
    }
    if (progress.value >= 1f) return balance
    val scale = amountText.substringAfterLast('.', amountText.substringAfterLast(',', "")).length
    val current = target.multiply(BigDecimal.valueOf(progress.value.toDouble())).setScale(scale, RoundingMode.HALF_UP).toPlainString()
    return "${if (',' in amountText) current.replace('.', ',') else current} ${balance.substringAfter(' ')}"
}

private suspend fun requestLineBalance(context: Context, code: String): String? {
    if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) return null
    val phone = context.getSystemService(TelephonyManager::class.java) ?: return null
    return suspendCancellableCoroutine { continuation ->
        try {
            phone.sendUssdRequest(code, object : TelephonyManager.UssdResponseCallback() {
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
