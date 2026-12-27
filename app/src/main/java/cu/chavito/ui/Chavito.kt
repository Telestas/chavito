package cu.chavito.ui

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.provider.Telephony
import android.os.SystemClock
import android.text.format.DateUtils
import kotlinx.coroutines.delay
import cu.chavito.ussd.AuthenticationSms
import cu.chavito.ussd.BalanceSms
import cu.chavito.ussd.MetropolitanoBalance
import cu.chavito.ussd.MetropolitanoBalanceParser
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.text.input.PasswordVisualTransformation
import cu.chavito.ussd.TransfermovilEncoder
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.os.Build
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import cu.chavito.ChavitoApp
import cu.chavito.R
import cu.chavito.data.Card
import cu.chavito.security.TelebancaPinVault
import cu.chavito.ussd.AutomaticBalanceViewModel
import cu.chavito.ussd.AutomaticBalanceState
import cu.chavito.ussd.AutomaticPhase
import cu.chavito.ussd.AutomaticFailure
import cu.chavito.ussd.AvailableBalance
import cu.chavito.updates.AppUpdateViewModel
import cu.chavito.updates.UpdateState
import java.text.DateFormat
import java.util.Date

private const val ALIAS_MAX_LENGTH = 24
private val darkColors = darkColorScheme(
    primary = Color(0xFFFF525B), onPrimary = Color(0xFF2B0004),
    primaryContainer = Color(0xFF76232B), onPrimaryContainer = Color.White,
    background = Color(0xFF100F11), onBackground = Color(0xFFF9F3F2),
    surface = Color(0xFF1D1B1E), onSurface = Color(0xFFF9F3F2),
    surfaceVariant = Color(0xFF30292B), onSurfaceVariant = Color(0xFFBEB4B5),
    outline = Color(0xFF8D7D7F), outlineVariant = Color(0xFF3A3033), error = Color(0xFFFFB4AB)
)
private val lightColors = lightColorScheme(
    primary = Color(0xFFAA2632), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADC), onPrimaryContainer = Color(0xFF41000B),
    background = Color(0xFFFFF8F7), onBackground = Color(0xFF23191A),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF23191A),
    surfaceVariant = Color(0xFFF4E4E4), onSurfaceVariant = Color(0xFF5A474A),
    outline = Color(0xFF8F7376), outlineVariant = Color(0xFFE2C8CA), error = Color(0xFFBA1A1A)
)
private val typography = Typography().let { t -> t.copy(
    headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
    headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
    labelLarge = t.labelLarge.copy(fontWeight = FontWeight.Bold)
) }

@Composable fun Chavito(app: ChavitoApp) {
    val preferences = remember(app) { app.getSharedPreferences("appearance", Context.MODE_PRIVATE) }
    var darkTheme by remember(preferences) { mutableStateOf(preferences.getBoolean("dark_theme", true)) }
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT < 35) {
                window.statusBarColor = (if (darkTheme) darkColors.background else lightColors.background).toArgb()
                window.navigationBarColor = (if (darkTheme) darkColors.background else lightColors.background).toArgb()
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    MaterialTheme(colorScheme = if (darkTheme) darkColors else lightColors, typography = typography) {
        val homeVm: HomeViewModel = viewModel(factory = Factory { HomeViewModel(app) })
        val homeState by homeVm.state.collectAsState()
        val automaticVm: AutomaticBalanceViewModel = viewModel(factory = Factory { AutomaticBalanceViewModel(app) })
        val automatic by automaticVm.state.collectAsState()
        val updates: AppUpdateViewModel = viewModel(factory = Factory {
            AppUpdateViewModel(app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty())
        })
        val updateState by updates.state.collectAsState()
        val nav = rememberNavController()
        val currentEntry by nav.currentBackStackEntryAsState()
        val currentRoute = currentEntry?.destination?.route
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (currentRoute == "home" || currentRoute == "transactions" || currentRoute == "settings") {
                    ChavitoNavigationBar(
                        selectedRoute = currentRoute,
                        onHome = { if (currentRoute != "home") nav.popBackStack("home", false) },
                        onTransactions = { if (currentRoute != "transactions") nav.navigate("transactions") { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true } },
                        onSettings = { if (currentRoute != "settings") nav.navigate("settings") { popUpTo("home") { saveState = true }; launchSingleTop = true; restoreState = true } }
                    )
                }
            }
        ) { innerPadding ->
        NavHost(navController = nav, startDestination = "lock", modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
            composable("lock") {
                val vm: LockViewModel = viewModel(); val state by vm.state.collectAsState()
                if (!state.unused) {
                    if (automatic.enabled) LaunchedEffect(Unit) { nav.navigate("home") { popUpTo("lock") { inclusive = true } } }
                    else WelcomeScreen { nav.navigate("home") { popUpTo("lock") { inclusive = true } } }
                }
            }
            composable("home") {
                HomeScreen(app, homeState, automaticVm, automatic, updates, updateState, onAdd = { nav.navigate("edit/0") }, onEdit = { nav.navigate("edit/$it") })
            }
            composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                val vm: EditViewModel = viewModel(factory = Factory { EditViewModel(app, id) }); val state by vm.state.collectAsState()
                LaunchedEffect(state.done) { if (state.done) nav.popBackStack() }
                EditScreen(state, id != 0L, vm::change, vm::save, vm::delete) { nav.popBackStack() }
            }
            composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                val vm: DetailViewModel = viewModel(factory = Factory { DetailViewModel(app, id) }); val state by vm.state.collectAsState()
                DetailScreen(state, onEdit = { nav.navigate("edit/$id") }, onBack = { nav.popBackStack() })
            }
            composable("transactions") { TransactionsScreen(onMobileRecharge = { nav.navigate("recharge_mobile") }, onNautaRecharge = { nav.navigate("recharge_nauta") }) }
            composable("recharge_mobile") { MobileRechargeScreen(homeState, automatic, onBack = { nav.popBackStack() }) }
            composable("recharge_nauta") { NautaRechargeScreen(homeState, automatic, onBack = { nav.popBackStack() }) }
            composable("settings") {
                val vm: SettingsViewModel = viewModel(); val state by vm.state.collectAsState()
                if (!state.unused) SettingsScreen(automatic.enabled, automaticVm::refreshSetting, homeState, homeVm::selectPrimary, darkTheme, updates, updateState) { selected -> darkTheme = selected; preferences.edit().putBoolean("dark_theme", selected).apply() }
            }
        }
        }
    }
}

@Composable private fun ChavitoNavigationBar(selectedRoute: String?, onHome: () -> Unit, onTransactions: () -> Unit, onSettings: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
        NavigationBar(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).clip(RoundedCornerShape(28.dp)),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets(0, 0, 0, 0)
        ) {
            NavigationBarItem(
                selected = selectedRoute == "home", onClick = onHome,
                icon = { Icon(painterResource(R.drawable.ic_home), contentDescription = null) },
                label = { Text(stringResource(R.string.nav_home)) },
                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer, selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.onSurface, unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            NavigationBarItem(
                selected = selectedRoute == "transactions", onClick = onTransactions,
                icon = { Icon(painterResource(R.drawable.ic_transactions), contentDescription = null) },
                label = { Text(stringResource(R.string.transactions)) },
                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer, selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.onSurface, unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant)
            )
            NavigationBarItem(
                selected = selectedRoute == "settings", onClick = onSettings,
                icon = { Icon(painterResource(R.drawable.ic_settings), contentDescription = null) },
                label = { Text(stringResource(R.string.settings)) },
                colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer, selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.onSurface, unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant)
            )
        }
    }
}

private data class TransactionOption(val icon: Int, val title: Int, val onClick: (() -> Unit)? = null)

@Composable private fun TransactionsScreen(onMobileRecharge: () -> Unit, onNautaRecharge: () -> Unit) {
    var pendingAction by remember { mutableStateOf<Int?>(null) }
    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text(stringResource(action)) },
            text = { Text(stringResource(R.string.tx_action_coming_soon)) },
            confirmButton = { TextButton(onClick = { pendingAction = null }) { Text(stringResource(R.string.recharge_review_close)) } }
        )
    }
    val services = listOf(
        TransactionOption(R.drawable.ic_tx_phone, R.string.tx_telephone),
        TransactionOption(R.drawable.ic_tx_electricity, R.string.tx_electricity),
        TransactionOption(R.drawable.ic_tx_water, R.string.tx_water),
        TransactionOption(R.drawable.ic_tx_gas, R.string.tx_gas),
        TransactionOption(R.drawable.ic_tx_taxes, R.string.tx_taxes)
    )
    val topUps = listOf(
        TransactionOption(R.drawable.ic_tx_mobile, R.string.tx_mobile, onMobileRecharge),
        TransactionOption(R.drawable.ic_tx_nauta, R.string.tx_nauta, onNautaRecharge)
    )
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { BrandMark() }
            item {
                Column(Modifier.padding(top = 12.dp)) {
                    Text(stringResource(R.string.transactions), style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.transactions_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                }
            }
            item { TransactionQuickActions(onAction = { pendingAction = it }) }
            item {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.transactions_coming_soon), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { TransactionSectionTitle(R.string.tx_topups_section) }
            topUps.chunked(2).forEach { pair ->
                item { TransactionOptionsRow(pair) }
            }
            item { TransactionSectionTitle(R.string.tx_services_section) }
            services.chunked(2).forEach { pair ->
                item { TransactionOptionsRow(pair) }
            }
        }
    }
}

@Composable private fun TransactionQuickActions(onAction: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(
            Brush.linearGradient(listOf(Color(0xFF8D1C2A), Color(0xFF541C28), Color(0xFF30212A))),
            RoundedCornerShape(24.dp)
        ).padding(horizontal = 8.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TransactionQuickAction(R.drawable.ic_tx_scan, R.string.tx_scan, false, Modifier.weight(1f)) { onAction(R.string.tx_scan) }
        TransactionQuickAction(R.drawable.ic_transactions, R.string.tx_transfer_short, true, Modifier.weight(1f)) { onAction(R.string.tx_transfer_short) }
        TransactionQuickAction(R.drawable.ic_tx_receive, R.string.tx_receive, false, Modifier.weight(1f)) { onAction(R.string.tx_receive) }
    }
}

@Composable private fun TransactionQuickAction(icon: Int, label: Int, emphasized: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(if (emphasized) 64.dp else 54.dp)
                .background(Color.White.copy(alpha = if (emphasized) .22f else .10f), CircleShape)
                .border(1.dp, Color.White.copy(alpha = if (emphasized) .42f else .18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(if (emphasized) 32.dp else 28.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(label), color = Color.White, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable private fun TransactionSectionTitle(title: Int) {
    Text(stringResource(title), modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable private fun TransactionOptionsRow(options: List<TransactionOption>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        options.forEach { option ->
            Column(
                Modifier.weight(1f).heightIn(min = 126.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)).then(if (option.onClick != null) Modifier.clickable(onClick = option.onClick) else Modifier).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                TransactionIcon(option.icon)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(option.title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
        }
        if (options.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable private fun TransactionIcon(icon: Int) {
    Box(Modifier.size(42.dp).background(Color(0xFF49272E), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = Color(0xFFFFA5A4), modifier = Modifier.size(22.dp))
    }
}

@Composable private fun SettingsScreen(enabled: Boolean, onChanged: () -> Unit, home: HomeState, onSelectPrimary: (Long?) -> Unit, darkTheme: Boolean, updates: AppUpdateViewModel, updateState: UpdateState, onThemeChanged: (Boolean) -> Unit) {

    val context = LocalContext.current
    val vault = remember(context) { TelebancaPinVault(context.applicationContext) }
    var showPin by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var pendingPin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val unlock = rememberDeviceUnlock { success ->
        if (success && pendingPin.length == 4) {
            val value = pendingPin.toCharArray()
            pendingPin = ""
            if (runCatching { vault.save(value) }.isSuccess) { message = "PIN protegido. Al volver al inicio se actualizarán los saldos."; onChanged() }
            else message = "No se pudo guardar el PIN. Revisa el bloqueo del teléfono o desactiva y configura la opción de nuevo."
        } else { pendingPin = ""; message = "No se pudo desbloquear el teléfono." }
    }
    if (showPin) AlertDialog(
        onDismissRequest = { pin = ""; showPin = false },
        title = { Text("PIN de Telebanca") },
        text = { Column { Text("Se guardará cifrado en este teléfono."); Spacer(Modifier.height(12.dp)); OutlinedTextField(value = pin, onValueChange = { pin = it.filter { c -> c in '0'..'9' }.take(4) }, label = { Text("PIN de 4 dígitos") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)) } },
        confirmButton = { TextButton(enabled = pin.length == 4, onClick = { pendingPin = pin; pin = ""; showPin = false; unlock() }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = { pin = ""; showPin = false }) { Text("Cancelar") } }
    )
    val packageInfo = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0) }
    @Suppress("DEPRECATION")
    val versionCode = if (Build.VERSION.SDK_INT >= 28) packageInfo.longVersionCode else packageInfo.versionCode.toLong()
    ScreenFrame {
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(18.dp)) {
            PrimaryCardOption(stringResource(R.string.theme_dark), null, darkTheme) { onThemeChanged(true) }
            PrimaryCardOption(stringResource(R.string.theme_light), null, !darkTheme) { onThemeChanged(false) }
        }
        Spacer(Modifier.height(24.dp))
        Text("Seguridad y acceso", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Autenticación y saldo automáticos", modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Switch(checked = enabled, onCheckedChange = { checked ->
                    if (checked) { message = null; showPin = true }
                    else if (runCatching { vault.disable() }.isSuccess) { message = "PIN eliminado de este teléfono."; onChanged() }
                    else message = "No se pudo eliminar el PIN."
                })
            }
            Text("Al abrir, desbloquea con la seguridad del teléfono y consulta las cuentas de Metropolitano. El PIN se guarda cifrado localmente.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            if (enabled) TextButton(onClick = { message = null; showPin = true }) { Text("Cambiar PIN") }
            message?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.primary_card_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(18.dp)) {
            Text(stringResource(R.string.primary_card_description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            when {
                home.loading -> Text(stringResource(R.string.loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
                home.error -> Text(stringResource(R.string.error_loading), color = MaterialTheme.colorScheme.onSurfaceVariant)
                home.cards.isEmpty() -> Text(stringResource(R.string.primary_card_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> {
                    PrimaryCardOption(stringResource(R.string.primary_card_none), null, home.primaryCardId == null) { onSelectPrimary(null) }
                    home.cards.forEach { card ->
                        PrimaryCardOption(card.alias, stringResource(R.string.card_subtitle, card.bank, card.last4), home.primaryCardId == card.id) { onSelectPrimary(card.id) }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.about_app), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(18.dp)) {
            Text(stringResource(R.string.app_version), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.version_details, packageInfo.versionName ?: stringResource(R.string.version_unknown), versionCode), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            UpdateStatus(updateState)
            UpdateActions(updates, updateState)
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable private fun PrimaryCardOption(label: String, subtitle: String?, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable private fun ScreenFrame(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), content = content)
    }
}
@Composable private fun WelcomeScreen(onContinue: () -> Unit) {
    ScreenFrame {
        Spacer(Modifier.height(56.dp))
        BrandMark()
        Spacer(Modifier.height(42.dp))
        Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.welcome_description), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(34.dp))
        DecorativeCard()
        Spacer(Modifier.height(32.dp))
        InfoPanel(stringResource(R.string.lock_placeholder))
        Spacer(Modifier.height(24.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(16.dp)) { Text(stringResource(R.string.continue_label)) }
        Spacer(Modifier.height(32.dp))
    }
}
@Composable private fun BrandMark() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(42.dp).background(Color(0xFFC8202A), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Image(painter = painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize())
        }
        Column { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Text(stringResource(R.string.brand_subtitle), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
@Composable private fun HomeScreen(app: ChavitoApp, state: HomeState, automaticVm: AutomaticBalanceViewModel, automatic: AutomaticBalanceState, updates: AppUpdateViewModel, updateState: UpdateState, onAdd: () -> Unit, onEdit: (Long) -> Unit) {
    AutomaticRefresh(state, automaticVm, automatic)
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        LazyColumn(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) { BrandMark(); UpdateNotification(updates, updateState) } }
            item { Spacer(Modifier.height(12.dp)); Text(stringResource(R.string.home), style = MaterialTheme.typography.headlineLarge); Spacer(Modifier.height(8.dp)); Text(stringResource(R.string.home_intro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.cards_section), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); TextButton(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.add_card)) } } }
            if (automatic.enabled && automatic.phase == AutomaticPhase.FAILED) item {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(16.dp)) {
                    val message = when (automatic.failure) {
                        AutomaticFailure.UNLOCK -> R.string.auto_error_unlock
                        AutomaticFailure.PERMISSIONS -> R.string.auto_error_permissions
                        AutomaticFailure.CARDS -> R.string.auto_error_cards
                        AutomaticFailure.AUTH_TIMEOUT -> R.string.auto_error_auth_timeout
                        AutomaticFailure.BALANCE_TIMEOUT -> R.string.auto_error_balance_timeout
                        AutomaticFailure.BALANCE_FORMAT -> R.string.auto_error_balance_format
                        AutomaticFailure.REQUEST -> R.string.auto_error_request
                        AutomaticFailure.LIMIT -> R.string.auto_error_limit
                        else -> R.string.auto_error_general
                    }
                    Text(stringResource(message), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    if (automatic.failure != AutomaticFailure.LIMIT) TextButton(onClick = automaticVm::retry) { Text(stringResource(R.string.auto_retry)) }
                }
            }
            when {
                state.loading -> item { InfoPanel(stringResource(R.string.loading)) }
                state.error -> item { InfoPanel(stringResource(R.string.error_loading)) }
                state.cards.isEmpty() -> item { EmptyCards(onAdd) }
                else -> itemsIndexed(primaryFirst(state.cards, state.primaryCardId), key = { _, card -> card.id }) { index, card ->
                    FlipCard(app, card, index, card.id == state.primaryCardId, automatic, automaticVm.balanceFor(card, state.cards), onRefresh = automaticVm::retry, onEdit = { onEdit(card.id) })
                }
            }
        }
    }
}
@Composable private fun AutomaticRefresh(home: HomeState, vm: AutomaticBalanceViewModel, automatic: AutomaticBalanceState) {
    val context = LocalContext.current
    val vault = remember(context) { TelebancaPinVault(context.applicationContext) }
    val cards by rememberUpdatedState(home.cards)
    val unlock = rememberDeviceUnlock { success ->
        if (!vault.isEnabled) Unit
        else if (!success) vm.fail(AutomaticFailure.UNLOCK)
        else {
            val pin = runCatching { vault.load() }.getOrNull()
            if (pin == null) vm.fail(AutomaticFailure.UNLOCK) else vm.startWithStoredPin(pin, cards)
        }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (!vault.isEnabled) Unit
        else if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED && context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED) unlock()
        else vm.fail(AutomaticFailure.PERMISSIONS)
    }
    LaunchedEffect(home.loading, automatic.enabled, automatic.retryToken) {
        if (!home.loading && automatic.enabled && vm.claimAttempt()) {
            if (home.error || home.cards.none { it.bank.equals("Metropolitano", true) || it.bank.equals("Banco Metropolitano", true) }) vm.fail(AutomaticFailure.CARDS)
            else if (!vm.prepareAttempt(home.cards)) Unit
            else if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED || context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED)
                permissions.launch(arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.RECEIVE_SMS))
            else unlock()
        }
    }
}
@Composable private fun EmptyCards(onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)).padding(24.dp)) {
        CardOutline()
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.empty_description), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.add_card)) }
    }
}
@Composable private fun CardOutline() {
    val c = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(46.dp)) {
        drawRoundRect(c, topLeft = Offset(size.width * .07f, size.height * .2f), size = androidx.compose.ui.geometry.Size(size.width * .86f, size.height * .6f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx()))
        drawLine(c, Offset(size.width * .1f, size.height * .42f), Offset(size.width * .9f, size.height * .42f), 2.dp.toPx(), cap = StrokeCap.Round)
    }
}
@Composable private fun DecorativeCard() {
    Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.linearGradient(listOf(Color(0xFF8B1E28), Color(0xFFC8202A), Color(0xFFF47E72))), RoundedCornerShape(24.dp)).padding(22.dp)) {
        Text(stringResource(R.string.app_name), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.welcome_card_label), modifier = Modifier.align(Alignment.BottomStart), color = Color.White, style = MaterialTheme.typography.titleMedium)
        Box(Modifier.align(Alignment.TopEnd).size(68.dp).border(1.dp, Color.White.copy(alpha = .35f), CircleShape))
    }
}
@Composable private fun BankCard(card: Card, index: Int, isPrimary: Boolean = false, onClick: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val palette = if (index % 2 == 0) listOf(Color(0xFF681722), Color(0xFFC8202A), Color(0xFFEF706B)) else listOf(Color(0xFF35252E), Color(0xFF6D2935), Color(0xFFAB4C52))
    val shape = RoundedCornerShape(24.dp)
    val interaction = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Column(Modifier.fillMaxWidth().then(modifier).background(Brush.linearGradient(palette), shape).then(interaction).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Text(card.alias, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.app_name), color = Color.White.copy(alpha = .85f), style = MaterialTheme.typography.labelLarge)
        }
        Text(stringResource(R.string.masked_last4, card.last4), style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(card.bank.ifBlank { stringResource(R.string.bank_unspecified) }, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            if (isPrimary) Text(stringResource(R.string.primary_card_badge), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}
private enum class CardQuickAction { AUTHENTICATE, BALANCE }

@Composable private fun FlipCard(app: ChavitoApp, card: Card, index: Int, isPrimary: Boolean, automatic: AutomaticBalanceState, balance: AvailableBalance?, onRefresh: () -> Unit, onEdit: () -> Unit) {
    var flipped by remember(card.id) { mutableStateOf(false) }
    var activated by remember(card.id) { mutableStateOf(false) }
    var action by remember(card.id) { mutableStateOf<CardQuickAction?>(null) }
    var busy by remember(card.id) { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (flipped) 180f else 0f, animationSpec = tween(450), label = "card_flip")
    val density = LocalDensity.current.density
    val palette = if (index % 2 == 0) listOf(Color(0xFF681722), Color(0xFFC8202A), Color(0xFFEF706B)) else listOf(Color(0xFF35252E), Color(0xFF6D2935), Color(0xFFAB4C52))
    Column {
        Box(Modifier.fillMaxWidth().graphicsLayer {
            rotationY = if (rotation <= 90f) rotation else rotation - 180f
            cameraDistance = 12f * density
        }) {
            if (rotation <= 90f) {
                BankCard(card, index, isPrimary, onClick = { activated = true; flipped = true }, modifier = Modifier.heightIn(min = 180.dp))
            } else {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 180.dp).background(Brush.linearGradient(palette), RoundedCornerShape(24.dp))
                        .clickable { flipped = false }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (automatic.enabled) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Saldo disponible", color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodyMedium)
                                val label = balance?.let { "${it.amount} ${it.currency}" } ?: when (automatic.phase) {
                                    AutomaticPhase.AUTHENTICATING, AutomaticPhase.QUERYING -> stringResource(R.string.auto_updating)
                                    AutomaticPhase.FAILED -> stringResource(R.string.auto_unavailable)
                                    else -> stringResource(R.string.auto_unidentified)
                                }
                                Text(label, color = Color.White, style = if (balance != null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                                if (balance != null) {
                                    val format = if (DateUtils.isToday(balance.updatedAt)) DateFormat.getTimeInstance(DateFormat.SHORT) else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                                    Text(stringResource(R.string.auto_last_update, format.format(Date(balance.updatedAt))), color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                                }
                                if (balance != null && (automatic.phase == AutomaticPhase.AUTHENTICATING || automatic.phase == AutomaticPhase.QUERYING)) Text(stringResource(R.string.auto_updating), color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onRefresh, enabled = automatic.phase != AutomaticPhase.AUTHENTICATING && automatic.phase != AutomaticPhase.QUERYING && automatic.failure != AutomaticFailure.LIMIT, modifier = Modifier.size(40.dp)) {
                                Icon(painterResource(R.drawable.ic_refresh), contentDescription = stringResource(R.string.auto_refresh), tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                                Icon(painterResource(R.drawable.ic_card_edit), contentDescription = stringResource(R.string.card_action_edit), tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                        }
                    } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        QuickCardAction(R.drawable.ic_card_auth, R.string.card_action_auth, enabled = !busy) { action = CardQuickAction.AUTHENTICATE }
                        QuickCardAction(R.drawable.ic_card_balance, R.string.card_action_balance, enabled = !busy) { action = CardQuickAction.BALANCE }
                        QuickCardAction(R.drawable.ic_card_edit, R.string.card_action_edit, enabled = !busy, onClick = onEdit)
                    }
                }
            }
        }
        if (activated && !automatic.enabled) {
            val vm: DetailViewModel = viewModel(key = "card-actions-${card.id}", factory = Factory { DetailViewModel(app, card.id) })
            val detail by vm.state.collectAsState()
            DetailScreen(detail, onEdit, onBack = { flipped = false }, inline = true,
                showInlineContent = flipped, requestedAction = action, onActionConsumed = { action = null }, onBusyChanged = { busy = it })
        }
    }
}

@Composable private fun QuickCardAction(icon: Int, label: Int, enabled: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 80.dp)) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(52.dp).background(Color.White.copy(alpha = .16f), CircleShape)) {
            Icon(painterResource(icon), contentDescription = stringResource(label), tint = Color.White, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(label), color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable private fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.back)) }
        Spacer(Modifier.width(8.dp)); Text(title, style = MaterialTheme.typography.titleLarge)
    }
}
@Composable private fun InfoPanel(text: String) {
    Text(text, modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(18.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun BankSelector(value: String, onValueChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(
        stringResource(R.string.bank_bandec) to stringResource(R.string.bank_bandec_full),
        stringResource(R.string.bank_bpa) to stringResource(R.string.bank_bpa_full),
        stringResource(R.string.bank_bfi) to stringResource(R.string.bank_bfi_full),
        stringResource(R.string.bank_metropolitano) to stringResource(R.string.bank_metropolitano_full)
    )
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.bank)) },
            placeholder = { Text(stringResource(R.string.bank_select)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.bank_unspecified)) }, onClick = { onValueChange(""); expanded = false })
            options.forEach { (name, fullName) ->
                DropdownMenuItem(
                    text = { Column { Text(name); Text(fullName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
                    onClick = { onValueChange(name); expanded = false }
                )
            }
        }
    }
}
@Composable private fun EditScreen(state: EditState, editing: Boolean, onChange: (Card) -> Unit, onSave: () -> Unit, onDelete: () -> Unit, onBack: () -> Unit) {
    ScreenFrame {
        ScreenHeader(stringResource(if (editing) R.string.edit_card else R.string.add_card), onBack)
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.edit_intro), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
        if (state.loading) InfoPanel(stringResource(R.string.loading)) else if (state.missing) InfoPanel(stringResource(R.string.not_found)) else {
            val aliasLength = state.card.alias.codePointCount(0, state.card.alias.length)
            OutlinedTextField(
                value = state.card.alias,
                onValueChange = { updated ->
                    val updatedLength = updated.codePointCount(0, updated.length)
                    // Existing longer aliases remain editable and can be shortened.
                    if (updatedLength <= ALIAS_MAX_LENGTH || (aliasLength > ALIAS_MAX_LENGTH && updatedLength < aliasLength)) {
                        onChange(state.card.copy(alias = updated))
                    }
                },
                label = { Text(stringResource(R.string.alias)) },
                isError = state.attempted && state.card.alias.isBlank(),
                supportingText = {
                    if (state.attempted && state.card.alias.isBlank()) Text(stringResource(R.string.alias_error))
                    else Text(stringResource(R.string.alias_count, aliasLength, ALIAS_MAX_LENGTH))
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            if (editing) {
                BankSelector(value = state.card.bank, onValueChange = { onChange(state.card.copy(bank = it)) })
                Spacer(Modifier.height(8.dp))
            }
            val cardNumber = state.card.cardNumber.orEmpty()
            val numberIsValid = if (cardNumber.isEmpty()) state.legacyCard else cardNumber.matches(Regex("[0-9]{12,19}"))
            OutlinedTextField(
                value = cardNumber,
                onValueChange = { value ->
                    normalizeCardNumberInput(value)?.let { digits ->
                        onChange(state.card.copy(cardNumber = digits.ifEmpty { null }))
                    }
                },
                label = { Text(stringResource(R.string.card_number)) },
                visualTransformation = CardNumberVisualTransformation,
                isError = state.attempted && !numberIsValid,
                supportingText = {
                    if (state.attempted && !numberIsValid) Text(stringResource(R.string.card_number_error))
                    else if (state.legacyCard && cardNumber.isEmpty()) Text(stringResource(R.string.legacy_card_number, state.card.last4))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp)
            )
            if (!editing) {
                val bankMessage = when {
                    state.card.bank.isNotEmpty() -> stringResource(R.string.detected_bank, state.card.bank)
                    cardNumber.length >= 12 -> stringResource(R.string.bank_not_detected)
                    else -> stringResource(R.string.bank_auto_hint)
                }
                Text(bankMessage, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            if (state.error) Text(stringResource(R.string.error_saving), color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onSave, enabled = !state.saving, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.save)) }
            if (editing) {
                var confirm by remember { mutableStateOf(false) }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { confirm = true }, enabled = !state.saving, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.delete)) }
                if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text(stringResource(R.string.confirm_delete)) }, confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text(stringResource(R.string.delete)) } }, dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } })
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}
@Composable private fun BankBalanceMessage(body: String, cardLast4: String) {
    when (val parsed = MetropolitanoBalanceParser.parse("PAGOxMOVIL", body)) {
        is MetropolitanoBalance.Single -> {
            InfoPanel(stringResource(R.string.single_balance_values, parsed.available, parsed.accounting))
            Text(stringResource(R.string.single_balance_unidentified), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        is MetropolitanoBalance.Accounts -> {
            val uniqueMatch = cardLast4.matches(Regex("[0-9]{4}")) && parsed.accounts.count { it.last4 == cardLast4 } == 1
            parsed.accounts.forEach { account ->
                val name = account.name ?: stringResource(R.string.balance_account_unnamed)
                InfoPanel(stringResource(R.string.account_balance_values, name, account.last4, account.available, account.currency))
                if (uniqueMatch && account.last4 == cardLast4) {
                    Text(stringResource(R.string.balance_possible_match), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        null -> InfoPanel(body)
    }
}

@Composable private fun DetailScreen(
    state: DetailState, onEdit: () -> Unit, onBack: () -> Unit,
    inline: Boolean = false, showInlineContent: Boolean = true, requestedAction: CardQuickAction? = null,
    onActionConsumed: () -> Unit = {}, onBusyChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    var showDirectAuth by remember { mutableStateOf(false) }
    var directPin by remember { mutableStateOf("") }
    var directMessage by remember { mutableStateOf<Int?>(null) }
    var authUssdResponse by remember { mutableStateOf<String?>(null) }
    var authRequestId by remember { mutableIntStateOf(0) }
    var pendingSince by remember { mutableLongStateOf(0L) }
    var balanceSmsSince by remember { mutableLongStateOf(0L) }
    val balanceSmsMessages = remember { mutableStateListOf<String>() }
    var balancePending by remember { mutableStateOf(false) }
    var balanceRequestId by remember { mutableIntStateOf(0) }
    var balanceStatus by remember { mutableStateOf<Int?>(null) }
    var balanceFailureCode by remember { mutableStateOf<Int?>(null) }
    var balanceFailedRequest by remember { mutableStateOf<String?>(null) }
    val smsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        directMessage = if (granted) R.string.auth_sms_permission else R.string.auth_sms_permission_denied
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
                val now = SystemClock.elapsedRealtime()
                val awaitingAuth = pendingSince != 0L && now - pendingSince <= 120_000L
                val awaitingBalanceSms = balanceSmsSince != 0L && now - balanceSmsSince <= 120_000L
                if (!awaitingAuth && !awaitingBalanceSms) return
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                val sender = messages.firstOrNull()?.originatingAddress
                if (messages.any { it.originatingAddress != sender }) return
                val body = messages.joinToString("") { it.messageBody.orEmpty() }
                when {
                    awaitingAuth && AuthenticationSms.isMetropolitanoSuccess(sender, body) -> {
                        pendingSince = 0L
                        authRequestId++
                        directMessage = R.string.auth_sms_success
                    }
                    awaitingAuth && AuthenticationSms.isKnownSender(sender) && AuthenticationSms.isAlreadyAuthenticated(body) -> {
                        pendingSince = 0L
                        authRequestId++
                        directMessage = R.string.auth_already_authenticated
                    }
                    awaitingBalanceSms && BalanceSms.isPotentialResponse(sender, body) -> {
                        if (body !in balanceSmsMessages && balanceSmsMessages.size < 10) balanceSmsMessages.add(body)
                        balancePending = false
                        balanceRequestId++
                        balanceFailureCode = null
                        balanceFailedRequest = null
                        balanceStatus = R.string.balance_sms_received
                    }
                }
            }
        }
        val filter = IntentFilter(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        else @Suppress("DEPRECATION") context.registerReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(pendingSince) {
        if (pendingSince != 0L) {
            delay(120_000L)
            if (pendingSince != 0L) { pendingSince = 0L; authRequestId++; directMessage = R.string.auth_sms_timeout }
        }
    }
    var pinError by remember { mutableStateOf(false) }
    val callPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        directMessage = if (granted) R.string.direct_auth_permission_granted else R.string.direct_auth_permission
    }
    var showBalanceCurrency by remember { mutableStateOf(false) }
    var showAllAccountsConfirmation by remember { mutableStateOf(false) }
    var balanceResponse by remember { mutableStateOf<String?>(null) }
    val balancePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        balanceStatus = R.string.balance_permission
    }
    val balanceSmsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        balanceStatus = if (granted) R.string.balance_sms_permission_granted else R.string.balance_sms_permission_denied
    }
    LaunchedEffect(balanceSmsSince) {
        if (balanceSmsSince != 0L) {
            delay(120_000L)
            balanceSmsSince = 0L
        }
    }
    LaunchedEffect(balanceRequestId, balancePending) {
        if (balancePending) {
            delay(120_000L)
            if (balancePending) {
                balancePending = false
                balanceRequestId++
                balanceStatus = R.string.balance_timeout
            }
        }
    }
    val sendBalanceRequest: (String) -> Unit = { request ->
        balanceResponse = null
        balanceFailureCode = null
        balanceFailedRequest = null
        balanceSmsSince = 0L
        balanceSmsMessages.clear()
        when {
            context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED -> balancePermission.launch(Manifest.permission.CALL_PHONE)
            context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED -> balanceSmsPermission.launch(Manifest.permission.RECEIVE_SMS)
            else -> {
                val phone = context.getSystemService(TelephonyManager::class.java)
                if (phone == null) {
                    balanceStatus = R.string.balance_ussd_failed
                } else {
                    val currentId = ++balanceRequestId
                    balancePending = true
                    balanceSmsSince = SystemClock.elapsedRealtime()
                    balanceStatus = R.string.balance_waiting
                    try {
                        phone.sendUssdRequest(request, object : TelephonyManager.UssdResponseCallback() {
                            override fun onReceiveUssdResponse(telephonyManager: TelephonyManager, request: String, response: CharSequence) {
                                if (currentId != balanceRequestId) return
                                balancePending = false
                                balanceResponse = response.toString().trim().takeIf { it.isNotEmpty() }
                                balanceStatus = if (balanceResponse == null) R.string.balance_sms_pending else R.string.balance_result_title
                            }
                            override fun onReceiveUssdResponseFailed(telephonyManager: TelephonyManager, request: String, failureCode: Int) {
                                if (currentId != balanceRequestId) return
                                balancePending = false
                                balanceFailureCode = failureCode
                                balanceFailedRequest = request
                                balanceStatus = when (failureCode) {
                                    TelephonyManager.USSD_RETURN_FAILURE -> R.string.balance_network_failure
                                    TelephonyManager.USSD_ERROR_SERVICE_UNAVAIL -> R.string.balance_service_unavailable
                                    else -> R.string.balance_ussd_failed
                                }
                            }
                        }, Handler(Looper.getMainLooper()))
                    } catch (_: RuntimeException) {
                        balancePending = false
                        balanceSmsSince = 0L
                        balanceFailedRequest = request
                        balanceStatus = R.string.balance_ussd_failed
                    }
                }
            }
        }
    }
    val metroName = stringResource(R.string.bank_metropolitano)
    val metroFull = stringResource(R.string.bank_metropolitano_full)
    val isMetropolitano = state.card?.bank?.trim()?.let { it.equals(metroName, true) || it.equals(metroFull, true) } == true
    LaunchedEffect(pendingSince, balancePending) { onBusyChanged(pendingSince != 0L || balancePending) }
    LaunchedEffect(requestedAction, state.loading, state.card?.id) {
        val requested = requestedAction
        if (requested != null && !state.loading) {
            if (state.card == null) directMessage = R.string.not_found
            else if (!isMetropolitano) directMessage = R.string.bank_auth_development
            else if (pendingSince == 0L && !balancePending) {
                when (requested) {
                    CardQuickAction.AUTHENTICATE -> { directPin = ""; pinError = false; directMessage = null; authUssdResponse = null; showDirectAuth = true }
                    CardQuickAction.BALANCE -> showBalanceCurrency = true
                }
            }
            onActionConsumed()
        }
    }
    val detailContent: @Composable ColumnScope.() -> Unit = {
        if (!inline) {
            ScreenHeader(stringResource(R.string.detail), onBack)
            Spacer(Modifier.height(28.dp))
        }
        when {
            state.loading -> InfoPanel(stringResource(R.string.loading))
            state.card == null -> InfoPanel(stringResource(R.string.not_found))
            else -> {
                if (!inline) {
                    BankCard(state.card, 0)
                    Spacer(Modifier.height(24.dp))
                }
                if (isMetropolitano) {
                    if (!inline) Button(onClick = { directPin = ""; pinError = false; directMessage = null; authUssdResponse = null; showDirectAuth = true }, enabled = pendingSince == 0L && !balancePending, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.direct_auth)) }
                    if (!inline) Spacer(Modifier.height(12.dp))
                    if (!inline) OutlinedButton(onClick = { showBalanceCurrency = true }, enabled = pendingSince == 0L && !balancePending, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.balance_action)) }
                    balanceStatus?.let { InfoPanel(stringResource(it)) }
                    balanceFailureCode?.let { Text(stringResource(R.string.balance_error_code, it), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                    balanceFailedRequest?.let { failedRequest ->
                        TextButton(onClick = {
                            try {
                                balanceSmsMessages.clear()
                                balanceSmsSince = SystemClock.elapsedRealtime()
                                context.startActivity(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", failedRequest, null)))
                                balanceFailureCode = null
                                balanceFailedRequest = null
                                balanceStatus = R.string.balance_system_started
                            } catch (_: RuntimeException) {
                                balanceSmsSince = 0L
                                balanceStatus = R.string.balance_system_failed
                            }
                        }) { Text(stringResource(R.string.balance_system_retry)) }
                    }
                    balanceResponse?.let { InfoPanel(it) }
                    balanceSmsMessages.forEach { BankBalanceMessage(it, state.card?.last4.orEmpty()) }
                    directMessage?.let { InfoPanel(stringResource(it)) }
                    authUssdResponse?.let { InfoPanel(stringResource(R.string.auth_ussd_response, it)) }
                    if (pendingSince != 0L) {
                        TextButton(onClick = { pendingSince = 0L; authRequestId++; directMessage = R.string.auth_wait_cancelled }) {
                            Text(stringResource(R.string.auth_stop_waiting))
                        }
                    }
                    OutlinedButton(onClick = { showAllAccountsConfirmation = true }, enabled = pendingSince == 0L && !balancePending, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.all_accounts_action)) }
                    Spacer(Modifier.height(16.dp))
                    InfoPanel(stringResource(R.string.all_accounts_note))
                } else {
                    InfoPanel(stringResource(R.string.bank_auth_development))
                }
                if (!inline) {
                    Spacer(Modifier.height(24.dp))
                    OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.edit_card)) }
                }
            }
        }
        if (!inline) Spacer(Modifier.height(32.dp))
    }
    if (inline) {
        if (showInlineContent) Column(Modifier.fillMaxWidth().padding(top = 8.dp), content = detailContent)
    } else ScreenFrame(content = detailContent)
    if (showBalanceCurrency) {
        AlertDialog(
            onDismissRequest = { showBalanceCurrency = false },
            title = { Text(stringResource(R.string.balance_currency_title)) },
            text = { Text(stringResource(R.string.balance_currency_description)) },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        showBalanceCurrency = false
                        if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                            balancePermission.launch(Manifest.permission.CALL_PHONE)
                        } else if (!state.authenticationCode.matches(Regex("\\*[0-9]{3}\\*40\\*03#"))) {
                            balanceStatus = R.string.direct_auth_configuration_error
                        } else {
                            sendBalanceRequest(TransfermovilEncoder.buildCurrencyBalanceRequest(1, state.authenticationCode.substring(1, 4), context.getString(R.string.transfermovil_protocol_version)))
                        }
                    }) { Text("CUP") }
                    TextButton(onClick = {
                        showBalanceCurrency = false
                        if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                            balancePermission.launch(Manifest.permission.CALL_PHONE)
                        } else if (!state.authenticationCode.matches(Regex("\\*[0-9]{3}\\*40\\*03#"))) {
                            balanceStatus = R.string.direct_auth_configuration_error
                        } else {
                            sendBalanceRequest(TransfermovilEncoder.buildCurrencyBalanceRequest(3, state.authenticationCode.substring(1, 4), context.getString(R.string.transfermovil_protocol_version)))
                        }
                    }) { Text("USD") }
                }
            },
            dismissButton = { TextButton(onClick = { showBalanceCurrency = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (showAllAccountsConfirmation) {
        AlertDialog(
            onDismissRequest = { showAllAccountsConfirmation = false },
            title = { Text(stringResource(R.string.all_accounts_action)) },
            text = { Text(stringResource(R.string.all_accounts_confirm)) },
            confirmButton = { TextButton(onClick = { showAllAccountsConfirmation = false; sendBalanceRequest(state.accountsCode) }) { Text(stringResource(R.string.all_accounts_send)) } },
            dismissButton = { TextButton(onClick = { showAllAccountsConfirmation = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (showDirectAuth) {
        AlertDialog(
            onDismissRequest = { directPin = ""; showDirectAuth = false },
            title = { Text(stringResource(R.string.direct_auth)) },
            text = {
                Column {
                    Text(stringResource(R.string.direct_auth_description))
                    OutlinedTextField(
                        value = directPin,
                        onValueChange = { directPin = it.filter { ch -> ch in '0'..'9' }.take(4); pinError = false },
                        label = { Text(stringResource(R.string.direct_auth_pin)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        isError = pinError
                    )
                    if (pinError) Text(stringResource(R.string.direct_auth_pin_error), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        directPin.length != 4 -> pinError = true
                        context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED -> {
                            directPin = ""
                            showDirectAuth = false
                            callPermission.launch(Manifest.permission.CALL_PHONE)
                        }
                        context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED -> {
                            directPin = ""
                            showDirectAuth = false
                            directMessage = R.string.auth_sms_permission
                            smsPermission.launch(Manifest.permission.RECEIVE_SMS)
                        }
                        !state.authenticationCode.matches(Regex("\\*[0-9]{3}\\*40\\*03#")) -> {
                            directPin = ""
                            showDirectAuth = false
                            directMessage = R.string.direct_auth_configuration_error
                        }
                        else -> {
                            val access = state.authenticationCode.substring(1, 4)
                            val version = context.getString(R.string.transfermovil_protocol_version)
                            val request = TransfermovilEncoder.buildMetropolitanoRequest(directPin, access, version)
                            directPin = ""
                            showDirectAuth = false
                            try {
                                val phone = context.getSystemService(TelephonyManager::class.java)
                                if (phone == null) {
                                    directMessage = R.string.direct_auth_error
                                } else {
                                    pendingSince = SystemClock.elapsedRealtime()
                                    val requestId = ++authRequestId
                                    directMessage = R.string.direct_auth_pending
                                    phone.sendUssdRequest(request, object : TelephonyManager.UssdResponseCallback() {
                                        override fun onReceiveUssdResponse(telephonyManager: TelephonyManager, request: String, response: CharSequence) {
                                            if (requestId != authRequestId || pendingSince == 0L) return
                                            val message = response.toString().trim()
                                            if (message.isEmpty()) return
                                            if (AuthenticationSms.isAlreadyAuthenticated(message)) {
                                                pendingSince = 0L
                                                authRequestId++
                                                directMessage = R.string.auth_already_authenticated
                                            } else {
                                                authUssdResponse = message
                                            }
                                        }
                                        override fun onReceiveUssdResponseFailed(telephonyManager: TelephonyManager, request: String, failureCode: Int) {
                                            if (requestId == authRequestId && pendingSince != 0L) directMessage = R.string.direct_auth_error
                                        }
                                    }, Handler(Looper.getMainLooper()))
                                }
                            } catch (_: RuntimeException) {
                                pendingSince = 0L
                                directMessage = R.string.direct_auth_error
                            }
                        }
                    }
                }) { Text(stringResource(R.string.direct_auth_send)) }
            },
            dismissButton = { TextButton(onClick = { directPin = ""; showDirectAuth = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}
