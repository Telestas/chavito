package cu.chavito.ui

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cu.chavito.R
import cu.chavito.data.Card
import cu.chavito.ussd.AutomaticBalanceState
import cu.chavito.ussd.AutomaticPhase
import java.math.RoundingMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileRechargeScreen(home: HomeState, automatic: AutomaticBalanceState, onBack: () -> Unit) {
    val cards = home.cards.filter { it.bank.equals("Metropolitano", true) || it.bank.equals("Banco Metropolitano", true) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var phone by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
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
                    Text(stringResource(R.string.recharge_review_unavailable), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { review = false }) { Text(stringResource(R.string.recharge_review_close)) } }
        )
    }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.back)) }
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.recharge_mobile_title), style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(18.dp))
            MobileLineBalancePanel(bankBusy = automatic.phase == AutomaticPhase.AUTHENTICATING || automatic.phase == AutomaticPhase.QUERYING)
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.recharge_mobile_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = phone, onValueChange = { phone = it.filter { c -> c in '0'..'9' }.take(10) },
                modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.recharge_phone)) },
                supportingText = { if (attempted && !validPhone) Text(stringResource(R.string.recharge_phone_error)) },
                isError = attempted && !validPhone, singleLine = true,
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
            Button(onClick = { attempted = true; if (validPhone && parsedAmount != null && selected != null) review = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) {
                Text(stringResource(R.string.recharge_review_button), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.recharge_draft_note), modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(32.dp))
        }
    }
}
