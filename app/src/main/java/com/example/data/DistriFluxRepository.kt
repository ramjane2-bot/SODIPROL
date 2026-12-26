package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class DistriFluxRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Veuillez vous connecter avec Google pour accéder aux données.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <reified T> observeSubcollection(
        uid: String,
        collectionName: String,
    ): Flow<List<T>> {
        val path = "users/$uid/$collectionName"
        return userDoc(uid).collection(collectionName)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeProducts(uid: String): Flow<List<Product>> =
        observeSubcollection<Product>(uid, "products")
            .map { list -> list.sortedBy { it.name.lowercase() } }

    fun observeSuppliers(uid: String): Flow<List<Supplier>> =
        observeSubcollection<Supplier>(uid, "suppliers")
            .map { list -> list.sortedBy { it.name.lowercase() } }

    fun observePurchases(uid: String): Flow<List<Purchase>> =
        observeSubcollection<Purchase>(uid, "purchases")
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    fun observeSellers(uid: String): Flow<List<Seller>> =
        observeSubcollection<Seller>(uid, "sellers")
            .map { list -> list.sortedBy { it.name.lowercase() } }

    fun observeClients(uid: String): Flow<List<Client>> =
        observeSubcollection<Client>(uid, "clients")
            .map { list -> list.sortedByDescending { it.creditBalance } }

    fun observeSales(uid: String): Flow<List<Sale>> =
        observeSubcollection<Sale>(uid, "sales")
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    fun observeCreditPayments(uid: String): Flow<List<CreditPayment>> =
        observeSubcollection<CreditPayment>(uid, "creditPayments")
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    fun observeLoadingSlips(uid: String): Flow<List<LoadingSlip>> =
        observeSubcollection<LoadingSlip>(uid, "loadingSlips")
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    fun observeStockMovements(uid: String): Flow<List<StockMovement>> =
        observeSubcollection<StockMovement>(uid, "stockMovements")
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    fun observeSupermarketDeliveries(uid: String): Flow<List<SupermarketDelivery>> =
        observeSubcollection<SupermarketDelivery>(uid, "supermarketDeliveries")
            .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }

    // --- PRODUCTS (STOCK) ---

    suspend fun saveProduct(
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePrice: Double,
        salePrice: Double,
        stockQty: Long,
        minStockAlert: Long,
    ): Result<Unit> {
        var path = "users/unauthenticated/products"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            val cleanSku = sku.trim().take(40).ifBlank { "SKU-${System.currentTimeMillis() % 100000}" }
            require(cleanName.isNotEmpty()) { "Le nom du produit est requis." }
            require(purchasePrice >= 0 && salePrice >= 0) { "Les prix doivent être positifs." }
            require(stockQty >= 0 && minStockAlert >= 0) { "Les quantités doivent être positives." }

            val col = userDoc(uid).collection("products")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "sku" to cleanSku,
                    "category" to category.trim().ifBlank { "Divers" }.take(50),
                    "unit" to unit.trim().ifBlank { "Unité" }.take(20),
                    "purchasePrice" to purchasePrice,
                    "salePrice" to salePrice,
                    "stockQty" to stockQty,
                    "minStockAlert" to minStockAlert,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                val batch = db.batch()
                batch.set(docRef, payload)
                if (stockQty > 0) {
                    val movRef = userDoc(uid).collection("stockMovements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to docRef.id,
                            "productName" to cleanName,
                            "type" to "AJUSTEMENT",
                            "qtyDelta" to stockQty,
                            "reference" to cleanSku,
                            "note" to "Stock initial",
                            "dateStr" to Formatters.todayIso(),
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                batch.commit().await()
            } else {
                val docRef = col.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "sku" to cleanSku,
                        "category" to category.trim().ifBlank { "Divers" }.take(50),
                        "unit" to unit.trim().ifBlank { "Unité" }.take(20),
                        "purchasePrice" to purchasePrice,
                        "salePrice" to salePrice,
                        "stockQty" to stockQty,
                        "minStockAlert" to minStockAlert,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustStock(product: Product, delta: Long, note: String): Result<Unit> {
        var path = "users/unauthenticated/products/${product.id}"
        return try {
            val uid = requireUserId()
            val newQty = product.stockQty + delta
            require(newQty >= 0) { "Le stock ne peut pas devenir négatif (actuel: ${product.stockQty})." }
            val prodRef = userDoc(uid).collection("products").document(product.id)
            path = prodRef.path
            val movRef = userDoc(uid).collection("stockMovements").document()
            val batch = db.batch()
            batch.update(
                prodRef,
                mapOf(
                    "stockQty" to newQty,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                movRef,
                mapOf(
                    "userId" to uid,
                    "productId" to product.id,
                    "productName" to product.name.take(100),
                    "type" to "AJUSTEMENT",
                    "qtyDelta" to delta,
                    "reference" to product.sku.take(40),
                    "note" to note.trim().ifBlank { "Ajustement manuel" }.take(200),
                    "dateStr" to Formatters.todayIso(),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> =
        deleteDoc("products", productId)

    // --- SUPPLIERS (FOURNISSEURS) ---

    suspend fun saveSupplier(
        existingId: String?,
        name: String,
        phone: String,
        city: String,
        notes: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/suppliers"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Le nom du fournisseur est requis." }
            val col = userDoc(uid).collection("suppliers")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "city" to city.trim().take(60),
                        "notes" to notes.trim().take(250),
                        "totalPurchased" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                val docRef = col.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "city" to city.trim().take(60),
                        "notes" to notes.trim().take(250),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSupplier(supplierId: String): Result<Unit> =
        deleteDoc("suppliers", supplierId)

    // --- PURCHASES (ACHATS FOURNISSEURS -> ENTRÉE EN STOCK) ---

    suspend fun recordPurchase(
        supplier: Supplier,
        items: List<TransactionLineItem>,
        amountPaid: Double,
        notes: String,
        currentProducts: Map<String, Product>,
    ): Result<Unit> {
        var path = "users/unauthenticated/purchases"
        return try {
            val uid = requireUserId()
            require(items.isNotEmpty() && items.size <= 30) {
                "Ajoutez entre 1 et 30 articles à l'achat."
            }
            val total = items.sumOf { it.lineTotal }
            val safePaid = amountPaid.coerceIn(0.0, total)
            val status = when {
                safePaid >= total - 0.01 -> "PAYE"
                safePaid <= 0.01 -> "CREDIT"
                else -> "PARTIEL"
            }
            val ref = Formatters.makeRef("ACH")
            val today = Formatters.todayIso()
            val purchaseRef = userDoc(uid).collection("purchases").document()
            path = purchaseRef.path

            val batch = db.batch()
            batch.set(
                purchaseRef,
                mapOf(
                    "userId" to uid,
                    "reference" to ref,
                    "supplierId" to supplier.id,
                    "supplierName" to supplier.name.take(100),
                    "dateStr" to today,
                    "items" to items.map { it.toMap() },
                    "totalAmount" to total,
                    "amountPaid" to safePaid,
                    "paymentStatus" to status,
                    "notes" to notes.trim().take(250),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            // Increment warehouse stock for each item & log stock movements
            items.forEach { line ->
                val prod = currentProducts[line.productId]
                if (prod != null) {
                    val prodRef = userDoc(uid).collection("products").document(prod.id)
                    batch.update(
                        prodRef,
                        mapOf(
                            "stockQty" to (prod.stockQty + line.qty),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                val movRef = userDoc(uid).collection("stockMovements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to line.productId,
                        "productName" to line.productName.take(100),
                        "type" to "ACHAT",
                        "qtyDelta" to line.qty,
                        "reference" to ref,
                        "note" to "Achat ${supplier.name}".take(200),
                        "dateStr" to today,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            // Update supplier total purchased
            val supRef = userDoc(uid).collection("suppliers").document(supplier.id)
            batch.update(
                supRef,
                mapOf(
                    "totalPurchased" to (supplier.totalPurchased + total),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun settlePurchase(purchase: Purchase, extraPaid: Double): Result<Unit> {
        var path = "users/unauthenticated/purchases/${purchase.id}"
        return try {
            val uid = requireUserId()
            require(extraPaid > 0.0) { "Le montant doit être positif." }
            val newPaid = (purchase.amountPaid + extraPaid).coerceAtMost(purchase.totalAmount)
            val newStatus = if (newPaid >= purchase.totalAmount - 0.01) "PAYE" else "PARTIEL"
            val docRef = userDoc(uid).collection("purchases").document(purchase.id)
            path = docRef.path
            docRef.update(
                mapOf(
                    "amountPaid" to newPaid,
                    "paymentStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SELLERS (VENDEURS / LIVREURS) ---

    suspend fun saveSeller(
        existingId: String?,
        name: String,
        phone: String,
        vehicle: String,
        routeZone: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/sellers"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Le nom du vendeur est requis." }
            val col = userDoc(uid).collection("sellers")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "vehicle" to vehicle.trim().take(60),
                        "routeZone" to routeZone.trim().take(80),
                        "totalSales" to 0.0,
                        "totalCollected" to 0.0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                val docRef = col.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "vehicle" to vehicle.trim().take(60),
                        "routeZone" to routeZone.trim().take(80),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSeller(sellerId: String): Result<Unit> =
        deleteDoc("sellers", sellerId)

    // --- CLIENTS (CRÉDIT CLIENT) ---

    suspend fun saveClient(
        existingId: String?,
        name: String,
        phone: String,
        zone: String,
        creditLimit: Double,
        initialBalance: Double = 0.0,
    ): Result<Unit> {
        var path = "users/unauthenticated/clients"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Le nom du client est requis." }
            require(creditLimit >= 0.0 && initialBalance >= 0.0) { "Les montants doivent être positifs." }
            val col = userDoc(uid).collection("clients")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                path = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "zone" to zone.trim().take(80),
                        "creditLimit" to creditLimit,
                        "creditBalance" to initialBalance,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                val docRef = col.document(existingId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "phone" to phone.trim().take(30),
                        "zone" to zone.trim().take(80),
                        "creditLimit" to creditLimit,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCreditEntry(
        client: Client,
        seller: Seller?,
        amount: Double,
        isPayment: Boolean,
        notes: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/creditPayments"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Le montant doit être supérieur à zéro." }
            val newBalance = if (isPayment) {
                (client.creditBalance - amount).coerceAtLeast(0.0)
            } else {
                client.creditBalance + amount
            }
            val payRef = userDoc(uid).collection("creditPayments").document()
            path = payRef.path
            val batch = db.batch()
            batch.set(
                payRef,
                mapOf(
                    "userId" to uid,
                    "clientId" to client.id,
                    "clientName" to client.name.take(100),
                    "sellerId" to (seller?.id ?: ""),
                    "sellerName" to (seller?.name ?: "").take(100),
                    "amount" to amount,
                    "type" to if (isPayment) "REGLEMENT" else "CREDIT_AJOUT",
                    "dateStr" to Formatters.todayIso(),
                    "notes" to notes.trim().take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                userDoc(uid).collection("clients").document(client.id),
                mapOf(
                    "creditBalance" to newBalance,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (isPayment && seller != null) {
                batch.update(
                    userDoc(uid).collection("sellers").document(seller.id),
                    mapOf(
                        "totalSales" to seller.totalSales,
                        "totalCollected" to (seller.totalCollected + amount),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteClient(clientId: String): Result<Unit> =
        deleteDoc("clients", clientId)

    // --- SALES (VENTES VENDEURS) ---

    suspend fun recordSale(
        seller: Seller,
        client: Client?,
        items: List<TransactionLineItem>,
        cashAmount: Double,
        deductWarehouseStock: Boolean,
        loadingSlipId: String,
        currentProducts: Map<String, Product>,
    ): Result<Unit> {
        var path = "users/unauthenticated/sales"
        return try {
            val uid = requireUserId()
            require(items.isNotEmpty() && items.size <= 30) {
                "Ajoutez entre 1 et 30 articles à la vente."
            }
            val total = items.sumOf { it.lineTotal }
            val safeCash = cashAmount.coerceIn(0.0, total)
            val creditAmount = (total - safeCash).coerceAtLeast(0.0)
            if (creditAmount > 0.01 && client == null) {
                throw IllegalArgumentException("Sélectionnez un client pour une vente à crédit.")
            }
            if (deductWarehouseStock) {
                items.forEach { line ->
                    val prod = currentProducts[line.productId]
                        ?: throw IllegalArgumentException("Produit introuvable : ${line.productName}")
                    require(prod.stockQty >= line.qty) {
                        "Stock insuffisant pour ${prod.name} (dispo: ${prod.stockQty})."
                    }
                }
            }
            val paymentType = when {
                creditAmount <= 0.01 -> "ESPECES"
                safeCash <= 0.01 -> "CREDIT"
                else -> "MIXTE"
            }
            val ref = Formatters.makeRef("VTE")
            val today = Formatters.todayIso()
            val saleRef = userDoc(uid).collection("sales").document()
            path = saleRef.path

            val batch = db.batch()
            batch.set(
                saleRef,
                mapOf(
                    "userId" to uid,
                    "reference" to ref,
                    "sellerId" to seller.id,
                    "sellerName" to seller.name.take(100),
                    "clientId" to (client?.id ?: ""),
                    "clientName" to (client?.name ?: "Client comptoir").take(100),
                    "dateStr" to today,
                    "items" to items.map { it.toMap() },
                    "totalAmount" to total,
                    "cashAmount" to safeCash,
                    "creditAmount" to creditAmount,
                    "paymentType" to paymentType,
                    "loadingSlipId" to loadingSlipId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            // Update seller totals
            batch.update(
                userDoc(uid).collection("sellers").document(seller.id),
                mapOf(
                    "totalSales" to (seller.totalSales + total),
                    "totalCollected" to (seller.totalCollected + safeCash),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            // Deduct warehouse stock if direct sale
            if (deductWarehouseStock) {
                items.forEach { line ->
                    val prod = currentProducts.getValue(line.productId)
                    batch.update(
                        userDoc(uid).collection("products").document(prod.id),
                        mapOf(
                            "stockQty" to (prod.stockQty - line.qty),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    val movRef = userDoc(uid).collection("stockMovements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to prod.id,
                            "productName" to prod.name.take(100),
                            "type" to "VENTE",
                            "qtyDelta" to -line.qty,
                            "reference" to ref,
                            "note" to "Vente ${seller.name}".take(200),
                            "dateStr" to today,
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }

            // Update client credit if creditAmount > 0
            if (creditAmount > 0.01 && client != null) {
                batch.update(
                    userDoc(uid).collection("clients").document(client.id),
                    mapOf(
                        "creditBalance" to (client.creditBalance + creditAmount),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                val payRef = userDoc(uid).collection("creditPayments").document()
                batch.set(
                    payRef,
                    mapOf(
                        "userId" to uid,
                        "clientId" to client.id,
                        "clientName" to client.name.take(100),
                        "sellerId" to seller.id,
                        "sellerName" to seller.name.take(100),
                        "amount" to creditAmount,
                        "type" to "CREDIT_AJOUT",
                        "dateStr" to today,
                        "notes" to "Vente $ref".take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- LOADING SLIP (BON DE CHARGEMENT JOURNALIER) & RETURN (RETOUR APRÈS TOURNÉE) ---

    suspend fun createLoadingSlip(
        seller: Seller,
        vehicle: String,
        routeZone: String,
        dateStr: String,
        items: List<LoadingSlipItem>,
        currentProducts: Map<String, Product>,
    ): Result<Unit> {
        var path = "users/unauthenticated/loadingSlips"
        return try {
            val uid = requireUserId()
            require(items.isNotEmpty() && items.size <= 30) {
                "Ajoutez entre 1 et 30 produits au bon de chargement."
            }
            // Validate stock availability before committing
            items.forEach { line ->
                val prod = currentProducts[line.productId]
                    ?: throw IllegalArgumentException("Produit introuvable : ${line.productName}")
                require(line.loadedQty > 0) { "La quantité chargée doit être positive." }
                require(prod.stockQty >= line.loadedQty) {
                    "Stock insuffisant pour ${prod.name} (dispo: ${prod.stockQty}, demandé: ${line.loadedQty})."
                }
            }

            val ref = Formatters.makeRef("BC")
            val totalLoaded = items.sumOf { it.loadedQty * it.unitPrice }
            val slipRef = userDoc(uid).collection("loadingSlips").document()
            path = slipRef.path
            val batch = db.batch()

            // No closedAt key when EN_COURS (enforced by firestore.rules)
            batch.set(
                slipRef,
                mapOf(
                    "userId" to uid,
                    "reference" to ref,
                    "dateStr" to dateStr.trim().ifBlank { Formatters.todayIso() }.take(20),
                    "sellerId" to seller.id,
                    "sellerName" to seller.name.take(100),
                    "vehicle" to vehicle.trim().ifBlank { seller.vehicle }.take(60),
                    "routeZone" to routeZone.trim().ifBlank { seller.routeZone }.take(80),
                    "status" to "EN_COURS",
                    "items" to items.map { it.toMap() },
                    "totalLoadedValue" to totalLoaded,
                    "totalSoldValue" to 0.0,
                    "cashCollected" to 0.0,
                    "creditSalesTotal" to 0.0,
                    "varianceAmount" to 0.0,
                    "returnNotes" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            // Deduct from warehouse stock and log CHARGEMENT movements
            items.forEach { line ->
                val prod = currentProducts.getValue(line.productId)
                batch.update(
                    userDoc(uid).collection("products").document(prod.id),
                    mapOf(
                        "stockQty" to (prod.stockQty - line.loadedQty),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                val movRef = userDoc(uid).collection("stockMovements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to prod.id,
                        "productName" to prod.name.take(100),
                        "type" to "CHARGEMENT",
                        "qtyDelta" to -line.loadedQty,
                        "reference" to ref,
                        "note" to "Bon de chargement - ${seller.name}".take(200),
                        "dateStr" to dateStr.trim().ifBlank { Formatters.todayIso() }.take(20),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLoadingSlip(
        slip: LoadingSlip,
        newItems: List<LoadingSlipItem>,
        returnNotes: String,
        currentProducts: Map<String, Product>,
    ): Result<Unit> {
        var path = "users/unauthenticated/loadingSlips/${slip.id}"
        return try {
            val uid = requireUserId()
            require(!slip.isClosed) { "Impossible de modifier un bon déjà clôturé." }
            require(newItems.isNotEmpty() && newItems.size <= 30) {
                "Le bon doit contenir entre 1 et 30 produits."
            }

            val oldMap = slip.items.associateBy { it.productId }
            val newMap = newItems.associateBy { it.productId }
            val allProductIds = oldMap.keys + newMap.keys

            // Validate deltas against warehouse stock
            val deltas = mutableMapOf<String, Long>()
            allProductIds.forEach { prodId ->
                val oldQty = oldMap[prodId]?.loadedQty ?: 0L
                val newQty = newMap[prodId]?.loadedQty ?: 0L
                require(newQty >= 0L) { "La quantité ne peut pas être négative." }
                val deltaLoaded = newQty - oldQty // >0 takes more from warehouse, <0 returns to warehouse
                if (deltaLoaded != 0L) {
                    val prod = currentProducts[prodId]
                    if (deltaLoaded > 0L) {
                        require(prod != null) { "Produit introuvable." }
                        require(prod.stockQty >= deltaLoaded) {
                            "Stock insuffisant pour ${prod.name} (dispo: ${prod.stockQty}, ajout demandé: $deltaLoaded)."
                        }
                    }
                    deltas[prodId] = deltaLoaded
                }
            }

            val cleanItems = newItems.filter { it.loadedQty > 0L }
            require(cleanItems.isNotEmpty()) { "Gardez au moins un article avec quantité > 0." }
            val totalLoaded = cleanItems.sumOf { it.loadedQty * it.unitPrice }
            val today = Formatters.todayIso()

            val slipRef = userDoc(uid).collection("loadingSlips").document(slip.id)
            path = slipRef.path
            val batch = db.batch()
            // Matches firestore.rules EN_COURS update branch: items, totalLoadedValue, returnNotes, updatedAt
            batch.update(
                slipRef,
                mapOf(
                    "items" to cleanItems.map { it.toMap() },
                    "totalLoadedValue" to totalLoaded,
                    "returnNotes" to returnNotes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            deltas.forEach { (prodId, deltaLoaded) ->
                val prod = currentProducts[prodId] ?: return@forEach
                val newStock = (prod.stockQty - deltaLoaded).coerceAtLeast(0L)
                batch.update(
                    userDoc(uid).collection("products").document(prodId),
                    mapOf(
                        "stockQty" to newStock,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                val movRef = userDoc(uid).collection("stockMovements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to prodId,
                        "productName" to prod.name.take(100),
                        "type" to if (deltaLoaded > 0L) "CHARGEMENT" else "RETOUR",
                        "qtyDelta" to -deltaLoaded,
                        "reference" to slip.reference,
                        "note" to "Édition bon de chargement - ${slip.sellerName}".take(200),
                        "dateStr" to today,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun closeLoadingSlipWithReturn(
        slip: LoadingSlip,
        updatedItems: List<LoadingSlipItem>,
        cashCollected: Double,
        creditSalesTotal: Double,
        returnNotes: String,
        currentProducts: Map<String, Product>,
        currentSeller: Seller?,
    ): Result<Unit> {
        var path = "users/unauthenticated/loadingSlips/${slip.id}"
        return try {
            val uid = requireUserId()
            require(!slip.isClosed) { "Ce bon de chargement est déjà clôturé." }
            require(cashCollected >= 0.0 && creditSalesTotal >= 0.0) {
                "Les montants doivent être positifs."
            }

            val reconciled = updatedItems.map { line ->
                val ret = line.returnedQty.coerceAtLeast(0L)
                val dmg = line.damagedQty.coerceAtLeast(0L)
                require(ret + dmg <= line.loadedQty) {
                    "Retours + avaries dépassent la quantité chargée pour ${line.productName}."
                }
                line.copy(
                    returnedQty = ret,
                    damagedQty = dmg,
                    soldQty = (line.loadedQty - ret - dmg).coerceAtLeast(0L),
                )
            }

            val totalSold = reconciled.sumOf { it.soldQty * it.unitPrice }
            val rawVariance = (cashCollected + creditSalesTotal) - totalSold
            val variance = if (abs(rawVariance) < 0.005) 0.0 else rawVariance
            val today = Formatters.todayIso()

            val slipRef = userDoc(uid).collection("loadingSlips").document(slip.id)
            path = slipRef.path
            val batch = db.batch()

            batch.update(
                slipRef,
                mapOf(
                    "status" to "CLOTURE",
                    "items" to reconciled.map { it.toMap() },
                    "totalSoldValue" to totalSold,
                    "cashCollected" to cashCollected,
                    "creditSalesTotal" to creditSalesTotal,
                    "varianceAmount" to variance,
                    "returnNotes" to returnNotes.trim().take(300),
                    "closedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            // Restock undamaged returned quantities back to warehouse stock
            reconciled.forEach { line ->
                if (line.returnedQty > 0) {
                    val prod = currentProducts[line.productId]
                    if (prod != null) {
                        batch.update(
                            userDoc(uid).collection("products").document(prod.id),
                            mapOf(
                                "stockQty" to (prod.stockQty + line.returnedQty),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                    val movRef = userDoc(uid).collection("stockMovements").document()
                    batch.set(
                        movRef,
                        mapOf(
                            "userId" to uid,
                            "productId" to line.productId,
                            "productName" to line.productName.take(100),
                            "type" to "RETOUR",
                            "qtyDelta" to line.returnedQty,
                            "reference" to slip.reference,
                            "note" to "Retour après tournée - ${slip.sellerName}".take(200),
                            "dateStr" to today,
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }

            // Update seller turnover stats
            if (currentSeller != null) {
                batch.update(
                    userDoc(uid).collection("sellers").document(currentSeller.id),
                    mapOf(
                        "totalSales" to (currentSeller.totalSales + totalSold),
                        "totalCollected" to (currentSeller.totalCollected + cashCollected),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SUPERMARKET DELIVERIES (GRANDES SURFACES SANS VALEUR -> RÉCUPÉRATION FOURNISSEUR) ---

    suspend fun createSupermarketDelivery(
        storeName: String,
        supplier: Supplier,
        dateStr: String,
        items: List<SupermarketDeliveryItem>,
        deliveryNotes: String,
        currentProducts: Map<String, Product>,
    ): Result<Unit> {
        var path = "users/unauthenticated/supermarketDeliveries"
        return try {
            val uid = requireUserId()
            val cleanStore = storeName.trim().take(100)
            require(cleanStore.isNotEmpty()) { "Indiquez le nom de la grande surface." }
            require(items.isNotEmpty() && items.size <= 30) {
                "Ajoutez entre 1 et 30 produits à la livraison."
            }
            items.forEach { line ->
                val prod = currentProducts[line.productId]
                    ?: throw IllegalArgumentException("Produit introuvable : ${line.productName}")
                require(line.deliveredQty > 0L) { "La quantité livrée doit être positive." }
                require(prod.stockQty >= line.deliveredQty) {
                    "Stock insuffisant pour ${prod.name} (dispo: ${prod.stockQty}, demandé: ${line.deliveredQty})."
                }
            }

            val ref = Formatters.makeRef("GMS")
            val cleanDate = dateStr.trim().ifBlank { Formatters.todayIso() }.take(20)
            val docRef = userDoc(uid).collection("supermarketDeliveries").document()
            path = docRef.path
            val batch = db.batch()

            // No recoveredAt key when EN_ATTENTE (enforced by firestore.rules)
            batch.set(
                docRef,
                mapOf(
                    "userId" to uid,
                    "reference" to ref,
                    "dateStr" to cleanDate,
                    "storeName" to cleanStore,
                    "supplierId" to supplier.id,
                    "supplierName" to supplier.name.take(100),
                    "status" to "EN_ATTENTE",
                    "items" to items.map { it.copy(recoveredQty = 0L).toMap() },
                    "deliveryNotes" to deliveryNotes.trim().take(300),
                    "recoveryNotes" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            // Debit warehouse stock immediately (no financial value) & log stock movements
            items.forEach { line ->
                val prod = currentProducts.getValue(line.productId)
                batch.update(
                    userDoc(uid).collection("products").document(prod.id),
                    mapOf(
                        "stockQty" to (prod.stockQty - line.deliveredQty),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                val movRef = userDoc(uid).collection("stockMovements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to prod.id,
                        "productName" to prod.name.take(100),
                        "type" to "LIVRAISON_GMS",
                        "qtyDelta" to -line.deliveredQty,
                        "reference" to ref,
                        "note" to "Livraison $cleanStore (sans valeur) — à récup. chez ${supplier.name}".take(200),
                        "dateStr" to cleanDate,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recoverFromSupplier(
        delivery: SupermarketDelivery,
        requests: List<RecoveryLineRequest>,
        recoveryNotes: String,
        currentProducts: Map<String, Product>,
    ): Result<Unit> {
        var path = "users/unauthenticated/supermarketDeliveries/${delivery.id}"
        return try {
            val uid = requireUserId()
            require(!delivery.isRecovered) { "Cette livraison a déjà été intégralement récupérée." }
            val reqByOrig = requests.associateBy { it.originalProductId }
            val activeRecoveries = requests.filter { it.recoverNowQty > 0L }
            require(activeRecoveries.isNotEmpty()) {
                "Indiquez au moins une quantité récupérée auprès du fournisseur."
            }

            val updatedItems = delivery.items.map { line ->
                val req = reqByOrig[line.productId]
                val addQty = (req?.recoverNowQty ?: 0L).coerceAtLeast(0L)
                require(addQty <= line.remainingQty) {
                    "La quantité récupérée dépasse le restant dû pour ${line.productName} (reste: ${line.remainingQty})."
                }
                line.copy(recoveredQty = line.recoveredQty + addQty)
            }

            val allRecovered = updatedItems.all { it.recoveredQty >= it.deliveredQty }
            val newStatus = if (allRecovered) "RECUPERE" else "PARTIEL"
            val today = Formatters.todayIso()

            val mergedNotes = listOf(delivery.recoveryNotes.trim(), recoveryNotes.trim())
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(" | ")
                .take(300)

            val docRef = userDoc(uid).collection("supermarketDeliveries").document(delivery.id)
            path = docRef.path
            val batch = db.batch()

            val updatePayload = mutableMapOf<String, Any>(
                "status" to newStatus,
                "items" to updatedItems.map { it.toMap() },
                "recoveryNotes" to mergedNotes,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (allRecovered) {
                updatePayload["recoveredAt"] = FieldValue.serverTimestamp()
            }
            batch.update(docRef, updatePayload)

            // Increment warehouse stock for recovered equivalent merchandise
            // Aggregate increments per target productId to avoid double batch.update on same doc
            val stockAdds = mutableMapOf<String, Long>()
            activeRecoveries.forEach { req ->
                val targetProd = currentProducts[req.targetProductId]
                    ?: throw IllegalArgumentException("Produit de remplacement introuvable.")
                stockAdds[targetProd.id] = (stockAdds[targetProd.id] ?: 0L) + req.recoverNowQty

                val origLine = delivery.items.firstOrNull { it.productId == req.originalProductId }
                val isEquivalentSwap = origLine != null && req.targetProductId != origLine.productId
                val note = if (isEquivalentSwap) {
                    "Récup. ${delivery.supplierName} (${delivery.storeName}) — équiv. ${origLine?.productName}"
                } else {
                    "Récup. ${delivery.supplierName} (${delivery.storeName})"
                }
                val movRef = userDoc(uid).collection("stockMovements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to targetProd.id,
                        "productName" to targetProd.name.take(100),
                        "type" to "RECUP_FOURNISSEUR",
                        "qtyDelta" to req.recoverNowQty,
                        "reference" to delivery.reference,
                        "note" to note.take(200),
                        "dateStr" to today,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            stockAdds.forEach { (prodId, addQty) ->
                val prod = currentProducts.getValue(prodId)
                batch.update(
                    userDoc(uid).collection("products").document(prodId),
                    mapOf(
                        "stockQty" to (prod.stockQty + addQty),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelSupermarketDelivery(
        delivery: SupermarketDelivery,
        currentProducts: Map<String, Product>,
    ): Result<Unit> {
        var path = "users/unauthenticated/supermarketDeliveries/${delivery.id}"
        return try {
            val uid = requireUserId()
            require(delivery.status == "EN_ATTENTE" && delivery.totalRecoveredUnits == 0L) {
                "Seul un bon en attente (aucune récupération) peut être annulé."
            }
            val today = Formatters.todayIso()
            val docRef = userDoc(uid).collection("supermarketDeliveries").document(delivery.id)
            path = docRef.path
            val batch = db.batch()
            batch.delete(docRef)
            delivery.items.forEach { line ->
                val prod = currentProducts[line.productId]
                if (prod != null) {
                    batch.update(
                        userDoc(uid).collection("products").document(prod.id),
                        mapOf(
                            "stockQty" to (prod.stockQty + line.deliveredQty),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                val movRef = userDoc(uid).collection("stockMovements").document()
                batch.set(
                    movRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to line.productId,
                        "productName" to line.productName.take(100),
                        "type" to "RETOUR",
                        "qtyDelta" to line.deliveredQty,
                        "reference" to delivery.reference,
                        "note" to "Annulation livraison ${delivery.storeName}".take(200),
                        "dateStr" to today,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteDoc(collectionName: String, docId: String): Result<Unit> {
        var path = "users/unauthenticated/$collectionName/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank())
            val docRef = userDoc(uid).collection(collectionName).document(docId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
