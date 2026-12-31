package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.data.BudgetNotificationHelper
import com.example.data.CurrencyOption
import com.example.data.ExportHelper
import com.example.data.FinanceRepository
import com.example.data.FinanceTransaction
import com.example.data.UiState
import com.example.ui.components.AddTransactionSheet
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.OverviewHolidayHeader
import com.example.ui.components.SupportSheet
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BudgetsScreen
import com.example.ui.screens.OverviewScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class ClearSpendTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW("overview", R.string.nav_overview, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    ANALYTICS("analytics", R.string.nav_analytics, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    BUDGETS("budgets", R.string.nav_budgets, Icons.Rounded.TrackChanges, Icons.Outlined.TrackChanges),
    ACTIVITY("activity", R.string.nav_activity, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong)
}

@Composable
fun ClearSpendApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: user.email ?: "",
                userEmail = user.email ?: ""
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val dbId = remember(context) { context.getString(R.string.firestore_database_id) }
    val vm: FinanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(dbId)
                FinanceViewModel(
                    repository = FinanceRepository(db),
                    fallbackDisplayName = userDisplayName
                )
            }
        }
    )

    val dashboardUi by vm.dashboardState.collectAsStateWithLifecycle()
    val scanState by vm.scanState.collectAsStateWithLifecycle()
    val isSaving by vm.isSaving.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(ClearSpendTab.OVERVIEW) }
    var showAddSheet by remember { mutableStateOf(false) }
    var launchScanDirectly by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<FinanceTransaction?>(null) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showSupportSheet by remember { mutableStateOf(false) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingCsvContent
        pendingCsvContent = null
        if (uri != null && content != null) {
            ExportHelper.writeCsvToUri(context, uri, content).fold(
                onSuccess = { vm.emitMessage("CSV report saved") },
                onFailure = { vm.emitMessage(it.message ?: "Failed to save CSV file.") }
            )
        }
    }

    LaunchedEffect(Unit) {
        BudgetNotificationHelper.ensureChannel(context)
        vm.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val currentData = (dashboardUi as? UiState.Success)?.data

    fun handleShareCsv() {
        val data = currentData ?: return
        val csv = ExportHelper.buildCsvContent(data.monthTransactions, data.currencyCode)
        ExportHelper.shareCsvFile(context, data.selectedMonth, csv).onFailure {
            vm.emitMessage(it.message ?: "Unable to share CSV.")
        }
    }

    fun handleSaveCsvToDevice() {
        val data = currentData ?: return
        pendingCsvContent = ExportHelper.buildCsvContent(data.monthTransactions, data.currencyCode)
        saveCsvLauncher.launch("clearspend_${data.selectedMonth}.csv")
    }

    fun handleShareSummary() {
        val data = currentData ?: return
        val summary = ExportHelper.buildMonthlySummaryText(
            monthKey = data.selectedMonth,
            transactions = data.monthTransactions,
            budgets = data.monthBudgets,
            currencyCode = data.currencyCode
        )
        ExportHelper.shareSummaryText(context, data.selectedMonth, summary).onFailure {
            vm.emitMessage(it.message ?: "Unable to share summary.")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (activeTab == ClearSpendTab.OVERVIEW) {
                    OverviewHolidayHeader(
                        onSettingsClick = { showSettingsDialog = true }
                    )
                } else {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_clearspend_logo),
                                    contentDescription = stringResource(R.string.cd_app_logo),
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showSettingsDialog = true },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.cd_settings)
                                )
                            }
                        }
                    )
                }
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        editingTransaction = null
                        launchScanDirectly = false
                        showAddSheet = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("fab_add_entry")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.action_add_expense)
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        ClearSpendTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        ClearSpendTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (val state = dashboardUi) {
                        UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyStatePanel(
                                    icon = Icons.Rounded.ErrorOutline,
                                    title = "Couldn't sync finances",
                                    subtitle = state.message
                                )
                            }
                        }
                        is UiState.Success -> {
                            val data = state.data
                            when (activeTab) {
                                ClearSpendTab.OVERVIEW -> OverviewScreen(
                                    data = data,
                                    onPreviousMonth = { vm.shiftMonth(-1) },
                                    onNextMonth = { vm.shiftMonth(1) },
                                    onScanReceiptClick = {
                                        editingTransaction = null
                                        launchScanDirectly = true
                                        showAddSheet = true
                                    },
                                    onAddManualClick = {
                                        editingTransaction = null
                                        launchScanDirectly = false
                                        showAddSheet = true
                                    },
                                    onExportClick = { handleShareCsv() },
                                    onOpenBudgets = { activeTab = ClearSpendTab.BUDGETS },
                                    onOpenActivity = { activeTab = ClearSpendTab.ACTIVITY },
                                    onTransactionClick = { tx ->
                                        editingTransaction = tx
                                        launchScanDirectly = false
                                        showAddSheet = true
                                    }
                                )
                                ClearSpendTab.ANALYTICS -> AnalyticsScreen(
                                    data = data,
                                    onPreviousMonth = { vm.shiftMonth(-1) },
                                    onNextMonth = { vm.shiftMonth(1) },
                                    onSelectMonth = { vm.selectMonth(it) },
                                    onExportCsv = { handleShareCsv() },
                                    onShareSummary = { handleShareSummary() }
                                )
                                ClearSpendTab.BUDGETS -> BudgetsScreen(
                                    data = data,
                                    isSaving = isSaving,
                                    onPreviousMonth = { vm.shiftMonth(-1) },
                                    onNextMonth = { vm.shiftMonth(1) },
                                    onSaveBudget = { monthKey, cat, limit, threshold, alertsOn ->
                                        vm.saveBudget(monthKey, cat, limit, threshold, alertsOn)
                                    },
                                    onDeleteBudget = { vm.deleteBudget(it) },
                                    onNotifyPermissionChanged = { granted ->
                                        vm.emitMessage(
                                            if (granted) "Budget notifications enabled"
                                            else "Notifications disabled — in-app alerts remain active"
                                        )
                                    }
                                )
                                ClearSpendTab.ACTIVITY -> ActivityScreen(
                                    data = data,
                                    onPreviousMonth = { vm.shiftMonth(-1) },
                                    onNextMonth = { vm.shiftMonth(1) },
                                    onExportCsvShare = { handleShareCsv() },
                                    onSaveCsvToDevice = { handleSaveCsvToDevice() },
                                    onTransactionClick = { tx ->
                                        editingTransaction = tx
                                        launchScanDirectly = false
                                        showAddSheet = true
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showAddSheet && currentData != null) {
            AddTransactionSheet(
                editingTransaction = editingTransaction,
                currencyCode = currentData.currencyCode,
                scanState = scanState,
                isSaving = isSaving,
                launchReceiptScannerInitially = launchScanDirectly,
                onScanReceipt = { uri -> vm.scanReceipt(context, uri) },
                onClearScanState = { vm.clearScanState() },
                onSave = { id, title, amount, type, category, dateMillis, notes, source ->
                    vm.saveTransaction(
                        context = context,
                        editingId = id,
                        title = title,
                        amount = amount,
                        type = type,
                        category = category,
                        dateMillis = dateMillis,
                        notes = notes,
                        source = source
                    ) { success ->
                        if (success) {
                            vm.clearScanState()
                            showAddSheet = false
                            editingTransaction = null
                            launchScanDirectly = false
                        }
                    }
                },
                onDelete = { id -> vm.deleteTransaction(id) },
                onDismiss = {
                    showAddSheet = false
                    editingTransaction = null
                    launchScanDirectly = false
                }
            )
        }

        if (showSettingsDialog) {
            SettingsDialog(
                displayName = currentData?.displayName?.ifBlank { userDisplayName } ?: userDisplayName,
                userEmail = userEmail,
                currentCurrency = CurrencyOption.fromCode(currentData?.currencyCode),
                overallAlertsEnabled = currentData?.overallAlertsEnabled ?: true,
                onSave = { currency, alertsOn ->
                    vm.saveSettings(
                        displayName = userDisplayName,
                        currencyOption = currency,
                        overallAlertsEnabled = alertsOn
                    ) {
                        showSettingsDialog = false
                    }
                },
                onOpenSupport = {
                    showSettingsDialog = false
                    showSupportSheet = true
                },
                onSignOut = {
                    showSettingsDialog = false
                    signOutUser(credentialManager, scope)
                },
                onDismiss = { showSettingsDialog = false }
            )
        }

        if (showSupportSheet) {
            val syncLabel = when (dashboardUi) {
                is UiState.Success -> "Connected"
                UiState.Loading -> "Syncing…"
                is UiState.Error -> "Sync error"
            }
            SupportSheet(
                userEmail = userEmail,
                syncStatusLabel = syncLabel,
                onFeedbackMessage = { vm.emitMessage(it) },
                onDismiss = { showSupportSheet = false }
            )
        }
    }
}

@Composable
private fun SettingsDialog(
    displayName: String,
    userEmail: String,
    currentCurrency: CurrencyOption,
    overallAlertsEnabled: Boolean,
    onSave: (CurrencyOption, Boolean) -> Unit,
    onOpenSupport: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCurrency by remember(currentCurrency) { mutableStateOf(currentCurrency) }
    var alertsEnabled by remember(overallAlertsEnabled) { mutableStateOf(overallAlertsEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(text = stringResource(R.string.action_settings))
                if (userEmail.isNotBlank()) {
                    Text(
                        text = "$displayName · $userEmail".trimStart(' ', '·'),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Budget alerts", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Notify when spending hits targets",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = alertsEnabled, onCheckedChange = { alertsEnabled = it })
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Display currency",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CurrencyOption.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedCurrency = option }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedCurrency == option,
                            onClick = { selectedCurrency = option }
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(option.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenSupport)
                        .testTag("settings_support_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SupportAgent,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_support_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(R.string.settings_support_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sign_out),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(selectedCurrency, alertsEnabled) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
