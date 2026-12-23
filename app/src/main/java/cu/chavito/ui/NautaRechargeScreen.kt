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
import java.math.RoundingMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NautaRechargeScreen(home: HomeState, onBack: () -> Unit) {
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
    val validUsername = NautaRechargeInput.validUsername(username)
    val validPhone = NautaRechargeInput.validConfirmationPhone(confirmationPhone)
    val typeLabel = when (accountType) {
        "international" -> stringResource(R.string.nauta_type_international)
        "national" -> stringResource(R.string.nauta_type_national)
        else -> ""
    }
    if (review && selected != null && parsedAmount != null && validUsername && validPhone && accountType != null) {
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
                    Text(stringResource(R.string.nauta_review_unavailable), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Text(stringResource(if (cards.isEmpty() && !home.loading) R.string.recharge_no_cards else R.string.recharge_reference_help), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(24.dp))
            Button(onClick = { attempted = true; if (validUsername && validPhone && accountType != null && parsedAmount != null && selected != null) review = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) {
                Text(stringResource(R.string.recharge_review_button), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.nauta_draft_note), modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(32.dp))
        }
    }
}
