package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "",
    val unit: String = "",
    val purchasePrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val stockQty: Long = 0L,
    val minStockAlert: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isLowStock: Boolean get() = stockQty <= minStockAlert
    val stockValue: Double get() = stockQty * purchasePrice
}

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val city: String = "",
    val notes: String = "",
    val totalPurchased: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TransactionLineItem(
    val productId: String = "",
    val productName: String = "",
    val qty: Long = 0L,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "qty" to qty,
        "unitPrice" to unitPrice,
        "lineTotal" to lineTotal,
    )
}

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reference: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val dateStr: String = "",
    val items: List<TransactionLineItem> = emptyList(),
    val totalAmount: Double = 0.0,
    val amountPaid: Double = 0.0,
    val paymentStatus: String = "PAYE",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val remainingAmount: Double get() = (totalAmount - amountPaid).coerceAtLeast(0.0)
}

@Keep
@IgnoreExtraProperties
data class Seller(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val vehicle: String = "",
    val routeZone: String = "",
    val totalSales: Double = 0.0,
    val totalCollected: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Client(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val zone: String = "",
    val creditLimit: Double = 0.0,
    val creditBalance: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isOverLimit: Boolean get() = creditLimit > 0.0 && creditBalance > creditLimit
    val usageRatio: Float
        get() = if (creditLimit > 0.0) (creditBalance / creditLimit).toFloat().coerceIn(0f, 1f) else 0f
}

@Keep
@IgnoreExtraProperties
data class Sale(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reference: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val dateStr: String = "",
    val items: List<TransactionLineItem> = emptyList(),
    val totalAmount: Double = 0.0,
    val cashAmount: Double = 0.0,
    val creditAmount: Double = 0.0,
    val paymentType: String = "ESPECES",
    val loadingSlipId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CreditPayment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val amount: Double = 0.0,
    val type: String = "REGLEMENT",
    val dateStr: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LoadingSlipItem(
    val productId: String = "",
    val productName: String = "",
    val unit: String = "",
    val unitPrice: Double = 0.0,
    val loadedQty: Long = 0L,
    val returnedQty: Long = 0L,
    val damagedQty: Long = 0L,
    val soldQty: Long = 0L,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "unit" to unit,
        "unitPrice" to unitPrice,
        "loadedQty" to loadedQty,
        "returnedQty" to returnedQty,
        "damagedQty" to damagedQty,
        "soldQty" to soldQty,
    )
}

@Keep
@IgnoreExtraProperties
data class LoadingSlip(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reference: String = "",
    val dateStr: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val vehicle: String = "",
    val routeZone: String = "",
    val status: String = "EN_COURS",
    val items: List<LoadingSlipItem> = emptyList(),
    val totalLoadedValue: Double = 0.0,
    val totalSoldValue: Double = 0.0,
    val cashCollected: Double = 0.0,
    val creditSalesTotal: Double = 0.0,
    val varianceAmount: Double = 0.0,
    val returnNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val closedAt: Timestamp? = null,
) {
    val isClosed: Boolean get() = status == "CLOTURE"
    val totalLoadedUnits: Long get() = items.sumOf { it.loadedQty }
    val totalReturnedUnits: Long get() = items.sumOf { it.returnedQty }
    val totalDamagedUnits: Long get() = items.sumOf { it.damagedQty }
    val totalSoldUnits: Long get() = items.sumOf { it.soldQty }
}

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val type: String = "AJUSTEMENT",
    val qtyDelta: Long = 0L,
    val reference: String = "",
    val note: String = "",
    val dateStr: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SupermarketDeliveryItem(
    val productId: String = "",
    val productName: String = "",
    val unit: String = "",
    val deliveredQty: Long = 0L,
    val recoveredQty: Long = 0L,
) {
    val remainingQty: Long get() = (deliveredQty - recoveredQty).coerceAtLeast(0L)

    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "productName" to productName,
        "unit" to unit,
        "deliveredQty" to deliveredQty,
        "recoveredQty" to recoveredQty,
    )
}

@Keep
@IgnoreExtraProperties
data class SupermarketDelivery(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reference: String = "",
    val dateStr: String = "",
    val storeName: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val status: String = "EN_ATTENTE",
    val items: List<SupermarketDeliveryItem> = emptyList(),
    val deliveryNotes: String = "",
    val recoveryNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val recoveredAt: Timestamp? = null,
) {
    val isRecovered: Boolean get() = status == "RECUPERE"
    val isPartial: Boolean get() = status == "PARTIEL"
    val totalDeliveredUnits: Long get() = items.sumOf { it.deliveredQty }
    val totalRecoveredUnits: Long get() = items.sumOf { it.recoveredQty }
    val totalRemainingUnits: Long get() = (totalDeliveredUnits - totalRecoveredUnits).coerceAtLeast(0L)
}

data class RecoveryLineRequest(
    val originalProductId: String,
    val recoverNowQty: Long,
    val targetProductId: String,
)

object Formatters {
    private val symbols = DecimalFormatSymbols(Locale.FRANCE).apply {
        groupingSeparator = ' '
        decimalSeparator = ','
    }
    private val moneyDf = DecimalFormat("#,##0.##", symbols)
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val refDateFmt = SimpleDateFormat("yyMMdd-HHmm", Locale.US)

    fun money(amount: Double, currency: String = "DH"): String {
        val clean = if (kotlin.math.abs(amount) < 0.005) 0.0 else amount
        return "${moneyDf.format(clean)} $currency"
    }

    fun todayIso(): String = dateFmt.format(Date())

    fun makeRef(prefix: String): String = "$prefix-${refDateFmt.format(Date())}"

    val productCategories = listOf(
        "Boissons",
        "Épicerie",
        "Produits laitiers",
        "Hygiène",
        "Biscuits & Snacks",
        "Divers",
    )

    val productUnits = listOf("Carton", "Pack", "Unité", "Sac", "Bidon", "Kg")
    val currencies = listOf("DH", "€", "FCFA", "$")
    val supermarketSuggestions = listOf("Marjane", "Carrefour", "Acima", "Aswak Assalam", "BIM", "Label'Vie")
}
