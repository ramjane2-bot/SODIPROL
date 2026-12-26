package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Client
import com.example.data.CreditPayment
import com.example.data.DistriFluxRepository
import com.example.data.Formatters
import com.example.data.LoadingSlip
import com.example.data.LoadingSlipItem
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.RecoveryLineRequest
import com.example.data.Sale
import com.example.data.Seller
import com.example.data.StockMovement
import com.example.data.SupermarketDelivery
import com.example.data.SupermarketDeliveryItem
import com.example.data.Supplier
import com.example.data.TransactionLineItem
import com.example.data.UiState
import com.example.data.extractFirestoreErrorOrRethrow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardData(
    val products: List<Product> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val purchases: List<Purchase> = emptyList(),
    val sellers: List<Seller> = emptyList(),
    val clients: List<Client> = emptyList(),
    val sales: List<Sale> = emptyList(),
    val creditPayments: List<CreditPayment> = emptyList(),
    val loadingSlips: List<LoadingSlip> = emptyList(),
    val stockMovements: List<StockMovement> = emptyList(),
    val supermarketDeliveries: List<SupermarketDelivery> = emptyList(),
) {
    val totalStockValue: Double get() = products.sumOf { it.stockValue }
    val lowStockProducts: List<Product> get() = products.filter { it.isLowStock }
    val totalClientCredit: Double get() = clients.sumOf { it.creditBalance }
    val overLimitClients: List<Client> get() = clients.filter { it.isOverLimit }
    val activeSlips: List<LoadingSlip> get() = loadingSlips.filter { !it.isClosed }
    val closedSlips: List<LoadingSlip> get() = loadingSlips.filter { it.isClosed }
    val pendingGmsDeliveries: List<SupermarketDelivery> get() = supermarketDeliveries.filter { !it.isRecovered }
    val pendingGmsUnits: Long get() = pendingGmsDeliveries.sumOf { it.totalRemainingUnits }
    val totalPurchasesAmount: Double get() = purchases.sumOf { it.totalAmount }
    val unpaidPurchasesAmount: Double get() = purchases.sumOf { it.remainingAmount }
    val todaySalesTotal: Double
        get() {
            val today = Formatters.todayIso()
            val direct = sales.filter { it.dateStr == today }.sumOf { it.totalAmount }
            val closed = closedSlips.filter { it.dateStr == today }.sumOf { it.totalSoldValue }
            return direct + closed
        }
    val allTimeSalesTotal: Double
        get() = sales.sumOf { it.totalAmount } + closedSlips.sumOf { it.totalSoldValue }
}

sealed interface SnackbarMessage {
    data class Success(val text: String) : SnackbarMessage
    data class Error(val text: String) : SnackbarMessage
}

class DistriFluxViewModel(
    private val repository: DistriFluxRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _currency = MutableStateFlow("DH")
    val currency: StateFlow<String> = _currency.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<SnackbarMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<SnackbarMessage> = _messages.asSharedFlow()

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts(currentUserId).asUiState("Impossible de charger le stock")

    val suppliersState: StateFlow<UiState<List<Supplier>>> =
        repository.observeSuppliers(currentUserId).asUiState("Impossible de charger les fournisseurs")

    val purchasesState: StateFlow<UiState<List<Purchase>>> =
        repository.observePurchases(currentUserId).asUiState("Impossible de charger les achats")

    val sellersState: StateFlow<UiState<List<Seller>>> =
        repository.observeSellers(currentUserId).asUiState("Impossible de charger les vendeurs")

    val clientsState: StateFlow<UiState<List<Client>>> =
        repository.observeClients(currentUserId).asUiState("Impossible de charger les clients")

    val salesState: StateFlow<UiState<List<Sale>>> =
        repository.observeSales(currentUserId).asUiState("Impossible de charger les ventes")

    val creditPaymentsState: StateFlow<UiState<List<CreditPayment>>> =
        repository.observeCreditPayments(currentUserId).asUiState("Impossible de charger les règlements")

    val loadingSlipsState: StateFlow<UiState<List<LoadingSlip>>> =
        repository.observeLoadingSlips(currentUserId).asUiState("Impossible de charger les bons")

    val stockMovementsState: StateFlow<UiState<List<StockMovement>>> =
        repository.observeStockMovements(currentUserId).asUiState("Impossible de charger l'historique")

    val supermarketDeliveriesState: StateFlow<UiState<List<SupermarketDelivery>>> =
        repository.observeSupermarketDeliveries(currentUserId).asUiState("Impossible de charger les livraisons GMS")

    val dashboardData: StateFlow<DashboardData> = combine(
        productsState,
        suppliersState,
        purchasesState,
        sellersState,
        clientsState,
        salesState,
        creditPaymentsState,
        loadingSlipsState,
        stockMovementsState,
        supermarketDeliveriesState,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        DashboardData(
            products = (arr[0] as? UiState.Success<List<Product>>)?.data.orEmpty(),
            suppliers = (arr[1] as? UiState.Success<List<Supplier>>)?.data.orEmpty(),
            purchases = (arr[2] as? UiState.Success<List<Purchase>>)?.data.orEmpty(),
            sellers = (arr[3] as? UiState.Success<List<Seller>>)?.data.orEmpty(),
            clients = (arr[4] as? UiState.Success<List<Client>>)?.data.orEmpty(),
            sales = (arr[5] as? UiState.Success<List<Sale>>)?.data.orEmpty(),
            creditPayments = (arr[6] as? UiState.Success<List<CreditPayment>>)?.data.orEmpty(),
            loadingSlips = (arr[7] as? UiState.Success<List<LoadingSlip>>)?.data.orEmpty(),
            stockMovements = (arr[8] as? UiState.Success<List<StockMovement>>)?.data.orEmpty(),
            supermarketDeliveries = (arr[9] as? UiState.Success<List<SupermarketDelivery>>)?.data.orEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DashboardData(),
    )

    private fun <T> Flow<List<T>>.asUiState(fallbackError: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val root = error.extractFirestoreErrorOrRethrow()
                emit(UiState.Error(root.localizedMessage ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    fun setCurrency(symbol: String) {
        _currency.value = symbol
    }

    private fun launchMutation(
        successMessage: String,
        onDone: () -> Unit = {},
        block: suspend () -> Result<Unit>,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _messages.tryEmit(SnackbarMessage.Success(successMessage))
                    onDone()
                },
                onFailure = { error ->
                    _messages.tryEmit(
                        SnackbarMessage.Error(
                            error.localizedMessage ?: "Une erreur est survenue."
                        )
                    )
                },
            )
        }
    }

    // --- Stock ---
    fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePrice: Double,
        salePrice: Double,
        stockQty: Long,
        minStockAlert: Long,
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = if (existingId.isNullOrBlank()) "Produit ajouté au stock" else "Produit mis à jour",
        onDone = onDone,
    ) {
        repository.saveProduct(
            existingId = existingId,
            name = name,
            sku = sku,
            category = category,
            unit = unit,
            purchasePrice = purchasePrice,
            salePrice = salePrice,
            stockQty = stockQty,
            minStockAlert = minStockAlert,
        )
    }

    fun adjustStock(product: Product, delta: Long, note: String, onDone: () -> Unit = {}) =
        launchMutation("Stock ajusté", onDone) {
            repository.adjustStock(product, delta, note)
        }

    fun deleteProduct(productId: String) =
        launchMutation("Produit supprimé") { repository.deleteProduct(productId) }

    // --- Suppliers & Purchases ---
    fun saveSupplier(
        existingId: String?,
        name: String,
        phone: String,
        city: String,
        notes: String,
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = if (existingId.isNullOrBlank()) "Fournisseur enregistré" else "Fournisseur modifié",
        onDone = onDone,
    ) {
        repository.saveSupplier(existingId, name, phone, city, notes)
    }

    fun deleteSupplier(supplierId: String) =
        launchMutation("Fournisseur supprimé") { repository.deleteSupplier(supplierId) }

    fun recordPurchase(
        supplier: Supplier,
        items: List<TransactionLineItem>,
        amountPaid: Double,
        notes: String,
        onDone: () -> Unit = {},
    ) = launchMutation("Achat enregistré — stock mis à jour", onDone) {
        val map = dashboardData.value.products.associateBy { it.id }
        repository.recordPurchase(supplier, items, amountPaid, notes, map)
    }

    fun settlePurchase(purchase: Purchase, extraPaid: Double, onDone: () -> Unit = {}) =
        launchMutation("Règlement fournisseur enregistré", onDone) {
            repository.settlePurchase(purchase, extraPaid)
        }

    // --- Sellers ---
    fun saveSeller(
        existingId: String?,
        name: String,
        phone: String,
        vehicle: String,
        routeZone: String,
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = if (existingId.isNullOrBlank()) "Vendeur ajouté" else "Vendeur modifié",
        onDone = onDone,
    ) {
        repository.saveSeller(existingId, name, phone, vehicle, routeZone)
    }

    fun deleteSeller(sellerId: String) =
        launchMutation("Vendeur supprimé") { repository.deleteSeller(sellerId) }

    // --- Clients & Credit ---
    fun saveClient(
        existingId: String?,
        name: String,
        phone: String,
        zone: String,
        creditLimit: Double,
        initialBalance: Double = 0.0,
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = if (existingId.isNullOrBlank()) "Client ajouté" else "Client modifié",
        onDone = onDone,
    ) {
        repository.saveClient(existingId, name, phone, zone, creditLimit, initialBalance)
    }

    fun deleteClient(clientId: String) =
        launchMutation("Client supprimé") { repository.deleteClient(clientId) }

    fun recordCreditEntry(
        client: Client,
        seller: Seller?,
        amount: Double,
        isPayment: Boolean,
        notes: String,
        onDone: () -> Unit = {},
    ) = launchMutation(
        successMessage = if (isPayment) "Règlement client encaissé" else "Crédit ajouté au client",
        onDone = onDone,
    ) {
        repository.recordCreditEntry(client, seller, amount, isPayment, notes)
    }

    // --- Sales ---
    fun recordSale(
        seller: Seller,
        client: Client?,
        items: List<TransactionLineItem>,
        cashAmount: Double,
        deductWarehouseStock: Boolean,
        loadingSlipId: String = "",
        onDone: () -> Unit = {},
    ) = launchMutation("Vente enregistrée", onDone) {
        val map = dashboardData.value.products.associateBy { it.id }
        repository.recordSale(
            seller = seller,
            client = client,
            items = items,
            cashAmount = cashAmount,
            deductWarehouseStock = deductWarehouseStock,
            loadingSlipId = loadingSlipId,
            currentProducts = map,
        )
    }

    // --- Loading Slips & Returns ---
    fun createLoadingSlip(
        seller: Seller,
        vehicle: String,
        routeZone: String,
        dateStr: String,
        items: List<LoadingSlipItem>,
        onDone: () -> Unit = {},
    ) = launchMutation("Bon de chargement créé — stock déduit", onDone) {
        val map = dashboardData.value.products.associateBy { it.id }
        repository.createLoadingSlip(seller, vehicle, routeZone, dateStr, items, map)
    }

    fun updateLoadingSlip(
        slip: LoadingSlip,
        newItems: List<LoadingSlipItem>,
        notes: String,
        onDone: () -> Unit = {},
    ) = launchMutation("Bon de chargement modifié — stock ajusté", onDone) {
        val map = dashboardData.value.products.associateBy { it.id }
        repository.updateLoadingSlip(slip, newItems, notes, map)
    }

    fun closeLoadingSlipWithReturn(
        slip: LoadingSlip,
        updatedItems: List<LoadingSlipItem>,
        cashCollected: Double,
        creditSalesTotal: Double,
        returnNotes: String,
        onDone: () -> Unit = {},
    ) = launchMutation("Tournée clôturée — retours réintégrés au stock", onDone) {
        val map = dashboardData.value.products.associateBy { it.id }
        val seller = dashboardData.value.sellers.firstOrNull { it.id == slip.sellerId }
        repository.closeLoadingSlipWithReturn(
            slip = slip,
            updatedItems = updatedItems,
            cashCollected = cashCollected,
            creditSalesTotal = creditSalesTotal,
            returnNotes = returnNotes,
            currentProducts = map,
            currentSeller = seller,
        )
    }

    // --- Supermarket Deliveries (GMS sans valeur & récupération fournisseur) ---
    fun createSupermarketDelivery(
        storeName: String,
        supplier: Supplier,
        dateStr: String,
        items: List<SupermarketDeliveryItem>,
        notes: String,
        onDone: () -> Unit = {},
    ) = launchMutation("Livraison GMS enregistrée — stock débité (sans valeur)", onDone) {
        val map = dashboardData.value.products.associateBy { it.id }
        repository.createSupermarketDelivery(storeName, supplier, dateStr, items, notes, map)
    }

    fun recoverFromSupplier(
        delivery: SupermarketDelivery,
        requests: List<RecoveryLineRequest>,
        notes: String,
        onDone: () -> Unit = {},
    ) = launchMutation("Marchandise équivalente récupérée — stock mis à jour", onDone) {
        val map = dashboardData.value.products.associateBy { it.id }
        repository.recoverFromSupplier(delivery, requests, notes, map)
    }

    fun cancelSupermarketDelivery(
        delivery: SupermarketDelivery,
        onDone: () -> Unit = {},
    ) = launchMutation("Bon GMS annulé — stock restitué", onDone) {
        val map = dashboardData.value.products.associateBy { it.id }
        repository.cancelSupermarketDelivery(delivery, map)
    }
}
