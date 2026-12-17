package cu.chavito.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import cu.chavito.ChavitoApp
import cu.chavito.R

private val colors = lightColorScheme(primary = Color(0xFFC8202A), onPrimary = Color.White, background = Color(0xFFFCF9F8), surface = Color.White, onBackground = Color(0xFF1C1B1B))
private val baseTypography = Typography()
private val typography = baseTypography.copy(
    headlineMedium = baseTypography.headlineMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
    titleLarge = baseTypography.titleLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
    bodyLarge = baseTypography.bodyLarge.copy(fontFamily = FontFamily.SansSerif),
)
@Composable fun Chavito(app: ChavitoApp) {
    MaterialTheme(colorScheme = colors, typography = typography) {
        val nav = rememberNavController()
        NavHost(navController = nav, startDestination = "lock") {
            composable("lock") { val vm: LockViewModel = viewModel(); val state by vm.state.collectAsState(); if (!state.unused) Page(R.string.lock) { Text(stringResource(R.string.lock_placeholder)); Button(onClick = { nav.navigate("home") { popUpTo("lock") { inclusive = true } } }) { Text(stringResource(R.string.continue_label)) } } }
            composable("home") { val vm: HomeViewModel = viewModel(factory = Factory { HomeViewModel(app) }); val state by vm.state.collectAsState(); Page(R.string.home) {
                Button(onClick = { nav.navigate("edit/0") }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_card)) }
                OutlinedButton(onClick = { nav.navigate("settings") }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings)) }
                when { state.loading -> Text(stringResource(R.string.loading)); state.error -> Text(stringResource(R.string.error_loading)); state.cards.isEmpty() -> Text(stringResource(R.string.empty_cards)); else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(state.cards, key = { it.id }) { card -> OutlinedCard(onClick = { nav.navigate("detail/${card.id}") }, modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { Text(card.alias, fontWeight = FontWeight.Bold); Text(stringResource(R.string.card_subtitle, card.bank, card.last4)) } } } } }
            } }
            composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry -> val id = entry.arguments?.getLong("id") ?: 0L; val vm: EditViewModel = viewModel(factory = Factory { EditViewModel(app, id) }); val state by vm.state.collectAsState(); LaunchedEffect(state.done) { if (state.done) nav.popBackStack() }; Page(if (id == 0L) R.string.add_card else R.string.edit_card) {
                if (state.loading) Text(stringResource(R.string.loading)) else if (state.missing) Text(stringResource(R.string.not_found)) else {
                    OutlinedTextField(state.card.alias, { vm.change(state.card.copy(alias = it)) }, label = { Text(stringResource(R.string.alias)) }, isError = state.attempted && state.card.alias.isBlank(), supportingText = { if (state.attempted && state.card.alias.isBlank()) Text(stringResource(R.string.alias_error)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(state.card.bank, { vm.change(state.card.copy(bank = it)) }, label = { Text(stringResource(R.string.bank)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(state.card.last4, { if (it.length <= 4 && it.all { c -> c in '0'..'9' }) vm.change(state.card.copy(last4 = it)) }, label = { Text(stringResource(R.string.last4)) }, isError = state.attempted && !state.card.last4.matches(Regex("[0-9]{4}")), supportingText = { if (state.attempted && !state.card.last4.matches(Regex("[0-9]{4}"))) Text(stringResource(R.string.last4_error)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (state.error) Text(stringResource(R.string.error_saving), color = MaterialTheme.colorScheme.error)
                    Button(onClick = vm::save, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.save)) }
                    if (id != 0L) { var confirm by remember { mutableStateOf(false) }; OutlinedButton(onClick = { confirm = true }, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.delete)) }; if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text(stringResource(R.string.confirm_delete)) }, confirmButton = { TextButton(onClick = { confirm = false; vm.delete() }) { Text(stringResource(R.string.delete)) } }, dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } }) }
                }
                TextButton(onClick = { nav.popBackStack() }) { Text(stringResource(R.string.back)) }
            } }
            composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry -> val id = entry.arguments?.getLong("id") ?: 0L; val vm: DetailViewModel = viewModel(factory = Factory { DetailViewModel(app, id) }); val state by vm.state.collectAsState(); Page(R.string.detail) { when { state.loading -> Text(stringResource(R.string.loading)); state.card == null -> Text(stringResource(R.string.not_found)); else -> { val card = state.card!!; Text(card.alias, style = MaterialTheme.typography.titleLarge); Text(stringResource(R.string.card_subtitle, card.bank, card.last4)); Button(onClick = { nav.navigate("edit/$id") }) { Text(stringResource(R.string.edit_card)) } } }; TextButton(onClick = { nav.popBackStack() }) { Text(stringResource(R.string.back)) } } }
            composable("settings") { val vm: SettingsViewModel = viewModel(); val state by vm.state.collectAsState(); if (!state.unused) Page(R.string.settings) { Text(stringResource(R.string.settings_placeholder)); TextButton(onClick = { nav.popBackStack() }) { Text(stringResource(R.string.back)) } } }
        }
    }
}
@Composable private fun Page(title: Int, content: @Composable ColumnScope.() -> Unit) { Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold); content() } } }
