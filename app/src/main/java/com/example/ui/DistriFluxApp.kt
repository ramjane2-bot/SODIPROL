package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.DistriFluxRepository
import com.example.data.Formatters
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PurchasesScreen
import com.example.ui.screens.RoutesScreen
import com.example.ui.screens.SalesCreditsScreen
import com.example.ui.screens.StockScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class NavDestination(
    val label: String,
    val title: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val fabLabel: String?,
)

private val destinations = listOf(
    NavDestination("Accueil", "Tableau de bord", Icons.Outlined.Dashboard, Icons.Rounded.Dashboard, null),
    NavDestination("Stock", "Stock entrepôt", Icons.Outlined.Inventory2, Icons.Rounded.Inventory2, "Produit"),
    NavDestination("Achats", "Achats fournisseurs", Icons.Outlined.AddShoppingCart, Icons.Rounded.AddShoppingCart, "Achat"),
    NavDestination("Tournée", "Chargement & Retours", Icons.Outlined.LocalShipping, Icons.Rounded.LocalShipping, "Bon"),
    NavDestination("Ventes", "Ventes & Crédits", Icons.Outlined.AccountBalanceWallet, Icons.Rounded.AccountBalanceWallet, "Vente"),
)

@Composable
fun DistriFluxApp() {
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
            AuthenticatedDistriFluxShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore("@") ?: "Gérant",
                userEmail = user.email ?: "",
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedDistriFluxShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: DistriFluxViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                DistriFluxViewModel(DistriFluxRepository(db), currentUserId)
            }
        },
    )

    val data by viewModel.dashboardData.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var stockSubTab by remember { mutableIntStateOf(0) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    // Contextual FAB dialog triggers
    var showAddProduct by remember { mutableStateOf(false) }
    var showNewGmsDelivery by remember { mutableStateOf(false) }
    var showNewPurchase by remember { mutableStateOf(false) }
    var showNewSlip by remember { mutableStateOf(false) }
    var showNewSale by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            when (msg) {
                is SnackbarMessage.Success -> snackbarHostState.showSnackbar(msg.text)
                is SnackbarMessage.Error -> snackbarHostState.showSnackbar("Erreur : ${msg.text}")
            }
        }
    }

    val currentDest = destinations[selectedTab]

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (selectedTab != 0) {
                    TopAppBar(
                        title = {
                            Text(
                                text = currentDest.title,
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        destinations.forEachIndexed { index, dest ->
                            val selected = selectedTab == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.icon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_$index"),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                val fabText = if (selectedTab == 1) {
                    when (stockSubTab) {
                        0 -> "Produit"
                        1 -> "GMS"
                        else -> null
                    }
                } else {
                    currentDest.fabLabel
                }
                if (fabText != null) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            when (selectedTab) {
                                1 -> if (stockSubTab == 0) showAddProduct = true else showNewGmsDelivery = true
                                2 -> showNewPurchase = true
                                3 -> showNewSlip = true
                                4 -> showNewSale = true
                            }
                        },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(fabText) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("main_fab_$selectedTab"),
                    )
                }
            },
            snackbarHost = {
                SnackbarHost(snackbarHostState) { snack ->
                    Snackbar(
                        snackbarData = snack,
                        shape = RoundedCornerShape(14.dp),
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        destinations.forEachIndexed { index, dest ->
                            val selected = selectedTab == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.icon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }

                val contentModifier = Modifier.weight(1f).fillMaxSize()
                when (selectedTab) {
                    0 -> DashboardScreen(
                        data = data,
                        currency = currency,
                        userDisplayName = userDisplayName,
                        onNavigateTab = { selectedTab = it },
                        onOpenGms = {
                            stockSubTab = 1
                            selectedTab = 1
                        },
                        onOpenSettings = { showSettingsDialog = true },
                        modifier = contentModifier,
                    )

                    1 -> StockScreen(
                        products = data.products,
                        movements = data.stockMovements,
                        supermarketDeliveries = data.supermarketDeliveries,
                        suppliers = data.suppliers,
                        selectedTab = stockSubTab,
                        onSelectTab = { stockSubTab = it },
                        currency = currency,
                        isBusy = isBusy,
                        showAddDialog = showAddProduct,
                        onDismissAddDialog = { showAddProduct = false },
                        showNewGmsDialog = showNewGmsDelivery,
                        onDismissNewGmsDialog = { showNewGmsDelivery = false },
                        onRequestNewGmsDelivery = { showNewGmsDelivery = true },
                        onRequestAddProduct = { showAddProduct = true },
                        onSaveProduct = { id, name, sku, cat, unit, pp, sp, qty, min ->
                            viewModel.saveProduct(id, name, sku, cat, unit, pp, sp, qty, min)
                        },
                        onAdjustStock = { prod, delta, note ->
                            viewModel.adjustStock(prod, delta, note)
                        },
                        onDeleteProduct = { viewModel.deleteProduct(it) },
                        onCreateGmsDelivery = { store, sup, dateStr, items, notes ->
                            viewModel.createSupermarketDelivery(store, sup, dateStr, items, notes)
                        },
                        onRecoverFromSupplier = { delivery, reqs, notes ->
                            viewModel.recoverFromSupplier(delivery, reqs, notes)
                        },
                        onCancelGmsDelivery = { delivery ->
                            viewModel.cancelSupermarketDelivery(delivery)
                        },
                        modifier = contentModifier,
                    )

                    2 -> PurchasesScreen(
                        suppliers = data.suppliers,
                        purchases = data.purchases,
                        products = data.products,
                        currency = currency,
                        isBusy = isBusy,
                        showNewPurchaseDialog = showNewPurchase,
                        onDismissNewPurchase = { showNewPurchase = false },
                        onRequestNewPurchase = { showNewPurchase = true },
                        onSaveSupplier = { id, name, phone, city, notes ->
                            viewModel.saveSupplier(id, name, phone, city, notes)
                        },
                        onDeleteSupplier = { viewModel.deleteSupplier(it) },
                        onRecordPurchase = { sup, items, paid, notes ->
                            viewModel.recordPurchase(sup, items, paid, notes)
                        },
                        onSettlePurchase = { pur, extra ->
                            viewModel.settlePurchase(pur, extra)
                        },
                        modifier = contentModifier,
                    )

                    3 -> RoutesScreen(
                        loadingSlips = data.loadingSlips,
                        sellers = data.sellers,
                        products = data.products,
                        currency = currency,
                        isBusy = isBusy,
                        showNewSlipDialog = showNewSlip,
                        onDismissNewSlip = { showNewSlip = false },
                        onRequestNewSlip = { showNewSlip = true },
                        onCreateLoadingSlip = { seller, vehicle, zone, dateStr, items ->
                            viewModel.createLoadingSlip(seller, vehicle, zone, dateStr, items)
                        },
                        onUpdateLoadingSlip = { slip, newItems, notes ->
                            viewModel.updateLoadingSlip(slip, newItems, notes)
                        },
                        onCloseLoadingSlip = { slip, items, cash, credit, notes ->
                            viewModel.closeLoadingSlipWithReturn(slip, items, cash, credit, notes)
                        },
                        onSaveSeller = { id, name, phone, vehicle, zone ->
                            viewModel.saveSeller(id, name, phone, vehicle, zone)
                        },
                        onDeleteSeller = { viewModel.deleteSeller(it) },
                        modifier = contentModifier,
                    )

                    4 -> SalesCreditsScreen(
                        sales = data.sales,
                        loadingSlips = data.loadingSlips,
                        clients = data.clients,
                        creditPayments = data.creditPayments,
                        sellers = data.sellers,
                        products = data.products,
                        currency = currency,
                        isBusy = isBusy,
                        showNewSaleDialog = showNewSale,
                        onDismissNewSale = { showNewSale = false },
                        onRequestNewSale = { showNewSale = true },
                        onRecordSale = { seller, client, items, cash, deduct ->
                            viewModel.recordSale(seller, client, items, cash, deduct)
                        },
                        onSaveClient = { id, name, phone, zone, limit, initialBal ->
                            viewModel.saveClient(id, name, phone, zone, limit, initialBal)
                        },
                        onDeleteClient = { viewModel.deleteClient(it) },
                        onRecordCreditEntry = { client, seller, amount, isPay, notes ->
                            viewModel.recordCreditEntry(client, seller, amount, isPay, notes)
                        },
                        modifier = contentModifier,
                    )
                }
            }
        }
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Paramètres & Compte") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text(userDisplayName, style = MaterialTheme.typography.titleMedium)
                        if (userEmail.isNotBlank()) {
                            Text(
                                userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider()
                    Text("Devise d'affichage", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Formatters.currencies.forEach { sym ->
                            FilterChip(
                                selected = currency == sym,
                                onClick = { viewModel.setCurrency(sym) },
                                label = { Text(sym) },
                            )
                        }
                    }
                    HorizontalDivider()
                    Button(
                        onClick = {
                            showSettingsDialog = false
                            signOutUser(credentialManager, scope)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Se déconnecter")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("Fermer") }
            },
        )
    }
}
