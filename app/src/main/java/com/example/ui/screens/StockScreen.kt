package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.Product
import com.example.data.RecoveryLineRequest
import com.example.data.StockMovement
import com.example.data.SupermarketDelivery
import com.example.data.SupermarketDeliveryItem
import com.example.data.Supplier
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoLine
import com.example.ui.components.StatusPill
import com.example.util.PdfReportPrinter

@Composable
fun StockScreen(
    products: List<Product>,
    movements: List<StockMovement>,
    supermarketDeliveries: List<SupermarketDelivery>,
    suppliers: List<Supplier>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    currency: String,
    isBusy: Boolean,
    showAddDialog: Boolean,
    onDismissAddDialog: () -> Unit,
    showNewGmsDialog: Boolean,
    onDismissNewGmsDialog: () -> Unit,
    onRequestNewGmsDelivery: () -> Unit,
    onSaveProduct: (
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePrice: Double,
        salePrice: Double,
        stockQty: Long,
        minStockAlert: Long,
    ) -> Unit,
    onAdjustStock: (Product, Long, String) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onRequestAddProduct: () -> Unit,
    onCreateGmsDelivery: (String, Supplier, String, List<SupermarketDeliveryItem>, String) -> Unit,
    onRecoverFromSupplier: (SupermarketDelivery, List<RecoveryLineRequest>, String) -> Unit,
    onCancelGmsDelivery: (SupermarketDelivery) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Toutes") }
    var lowStockOnly by remember { mutableStateOf(false) }

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var adjustingProduct by remember { mutableStateOf<Product?>(null) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }
    val context = LocalContext.current
    val pendingGmsCount = remember(supermarketDeliveries) {
        supermarketDeliveries.count { !it.isRecovered }
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory, lowStockOnly) {
        products.filter { prod ->
            val matchQuery = searchQuery.isBlank() ||
                prod.name.contains(searchQuery, ignoreCase = true) ||
                prod.sku.contains(searchQuery, ignoreCase = true)
            val matchCat = selectedCategory == "Toutes" || prod.category == selectedCategory
            val matchLow = !lowStockOnly || prod.isLowStock
            matchQuery && matchCat && matchLow
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                text = { Text("Produits (${products.size})", maxLines = 1) },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                text = {
                    Text(
                        if (pendingGmsCount > 0) "GMS ($pendingGmsCount)" else "GMS",
                        maxLines = 1,
                    )
                },
                modifier = Modifier.testTag("stock_gms_tab"),
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { onSelectTab(2) },
                text = { Text("Mouv. (${movements.size})", maxLines = 1) },
            )
        }

        when (selectedTab) {
            0 -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Rechercher produit ou SKU…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stock_search_input"),
                        )
                        OutlinedButton(
                            onClick = { PdfReportPrinter.printStockReport(context, filteredProducts, currency) },
                            enabled = filteredProducts.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            modifier = Modifier.testTag("stock_print_pdf_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = "Imprimer le rapport de stock en PDF",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("PDF")
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = lowStockOnly,
                            onClick = { lowStockOnly = !lowStockOnly },
                            label = { Text("Stock bas (${products.count { it.isLowStock }})") },
                        )
                        val cats = listOf("Toutes") + Formatters.productCategories
                        cats.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) },
                            )
                        }
                    }
                }

                if (filteredProducts.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = if (products.isEmpty()) "Votre entrepôt est vide" else "Aucun résultat",
                            description = if (products.isEmpty()) {
                                "Ajoutez vos articles avec prix d'achat, prix de vente et seuil d'alerte."
                            } else {
                                "Modifiez vos filtres ou votre recherche."
                            },
                            actionLabel = if (products.isEmpty()) "Ajouter un produit" else null,
                            onAction = if (products.isEmpty()) onRequestAddProduct else null,
                            icon = Icons.Rounded.Inventory2,
                        )
                    }
                } else {
                    items(filteredProducts, key = { it.id }) { prod ->
                        ProductCard(
                            product = prod,
                            currency = currency,
                            onEdit = { editingProduct = prod },
                            onAdjust = { adjustingProduct = prod },
                            onDelete = { deletingProduct = prod },
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
            }

            1 -> {
                SupermarketDeliveriesSection(
                    deliveries = supermarketDeliveries,
                    suppliers = suppliers,
                    products = products,
                    isBusy = isBusy,
                    showNewDialog = showNewGmsDialog,
                    onDismissNewDialog = onDismissNewGmsDialog,
                    onRequestNewDelivery = onRequestNewGmsDelivery,
                    onCreateDelivery = onCreateGmsDelivery,
                    onRecoverFromSupplier = onRecoverFromSupplier,
                    onCancelDelivery = onCancelGmsDelivery,
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (movements.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucun mouvement de stock",
                                description = "Les achats fournisseurs, chargements, retours, livraisons GMS et ventes s'afficheront ici automatiquement.",
                                icon = Icons.Rounded.SwapVert,
                            )
                        }
                    } else {
                        items(movements, key = { it.id }) { mov ->
                            StockMovementRow(mov = mov)
                        }
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showAddDialog || editingProduct != null) {
        ProductFormDialog(
            initial = editingProduct,
            isBusy = isBusy,
            onDismiss = {
                editingProduct = null
                onDismissAddDialog()
            },
            onSave = { name, sku, category, unit, pPrice, sPrice, qty, minAlert ->
                val id = editingProduct?.id
                editingProduct = null
                onDismissAddDialog()
                onSaveProduct(id, name, sku, category, unit, pPrice, sPrice, qty, minAlert)
            },
        )
    }

    adjustingProduct?.let { prod ->
        AdjustStockDialog(
            product = prod,
            isBusy = isBusy,
            onDismiss = { adjustingProduct = null },
            onConfirm = { delta, note ->
                adjustingProduct = null
                onAdjustStock(prod, delta, note)
            },
        )
    }

    deletingProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text("Supprimer ${prod.name} ?") },
            text = { Text("Cette action retirera l'article du catalogue de stock.") },
            confirmButton = {
                Button(onClick = {
                    val id = prod.id
                    deletingProduct = null
                    onDeleteProduct(id)
                }) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) { Text("Annuler") }
            },
        )
    }
}

@Composable
private fun ProductCard(
    product: Product,
    currency: String,
    onEdit: () -> Unit,
    onAdjust: () -> Unit,
    onDelete: () -> Unit,
) {
    val margin = product.salePrice - product.purchasePrice
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (product.isLowStock) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${product.sku} • ${product.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(
                    text = "${product.stockQty} ${product.unit}",
                    containerColor = if (product.isLowStock) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    },
                    contentColor = if (product.isLowStock) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Achat", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Formatters.money(product.purchasePrice, currency),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Vente", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Formatters.money(product.salePrice, currency),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Marge / u.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Formatters.money(margin, currency),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Valeur : ${Formatters.money(product.stockValue, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row {
                    IconButton(onClick = onAdjust) {
                        Icon(
                            imageVector = Icons.Rounded.SwapVert,
                            contentDescription = "Ajuster le stock",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Modifier le produit",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Supprimer le produit",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StockMovementRow(mov: StockMovement) {
    val isIn = mov.qtyDelta >= 0
    val badgeColor = if (isIn) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val tint = if (isIn) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isIn) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(mov.productName, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${mov.type} • ${mov.reference.ifBlank { mov.dateStr }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (mov.note.isNotBlank()) {
                    Text(
                        text = mov.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = if (isIn) "+${mov.qtyDelta}" else "${mov.qtyDelta}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isIn) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun ProductFormDialog(
    initial: Product?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Double, Double, Long, Long) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var sku by remember { mutableStateOf(initial?.sku ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: Formatters.productCategories.first()) }
    var unit by remember { mutableStateOf(initial?.unit ?: Formatters.productUnits.first()) }
    var purchasePrice by remember { mutableStateOf(initial?.purchasePrice?.takeIf { it > 0 }?.toString() ?: "") }
    var salePrice by remember { mutableStateOf(initial?.salePrice?.takeIf { it > 0 }?.toString() ?: "") }
    var stockQty by remember { mutableStateOf(initial?.stockQty?.toString() ?: "0") }
    var minAlert by remember { mutableStateOf(initial?.minStockAlert?.toString() ?: "5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouveau produit" else "Modifier produit") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom du produit *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input"),
                )
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it },
                    label = { Text("Code SKU (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Catégorie", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Formatters.productCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                        )
                    }
                }
                Text("Unité", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Formatters.productUnits.forEach { u ->
                        FilterChip(
                            selected = unit == u,
                            onClick = { unit = u },
                            label = { Text(u) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchasePrice,
                        onValueChange = { purchasePrice = it },
                        label = { Text("Prix achat") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = salePrice,
                        onValueChange = { salePrice = it },
                        label = { Text("Prix vente") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockQty,
                        onValueChange = { stockQty = it },
                        label = { Text("Stock initial") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = minAlert,
                        onValueChange = { minAlert = it },
                        label = { Text("Seuil alerte") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && !isBusy,
                onClick = {
                    val pp = purchasePrice.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val sp = salePrice.replace(",", ".").toDoubleOrNull() ?: 0.0
                    val qty = stockQty.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    val min = minAlert.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                    onSave(name, sku, category, unit, pp, sp, qty, min)
                },
                modifier = Modifier.testTag("save_product_button"),
            ) { Text("Enregistrer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}

@Composable
private fun AdjustStockDialog(
    product: Product,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit,
) {
    var isAdd by remember { mutableStateOf(true) }
    var qtyText by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }
    val qty = qtyText.toLongOrNull() ?: 0L
    val delta = if (isAdd) qty else -qty

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajuster : ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoLine("Stock actuel", "${product.stockQty} ${product.unit}", bold = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isAdd,
                        onClick = { isAdd = true },
                        label = { Text("+ Entrée") },
                    )
                    FilterChip(
                        selected = !isAdd,
                        onClick = { isAdd = false },
                        label = { Text("- Sortie") },
                    )
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Quantité") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Motif (inventaire, casse…)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                InfoLine(
                    "Nouveau stock",
                    "${(product.stockQty + delta).coerceAtLeast(0)} ${product.unit}",
                    valueColor = MaterialTheme.colorScheme.primary,
                    bold = true,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = qty > 0 && product.stockQty + delta >= 0 && !isBusy,
                onClick = { onConfirm(delta, note) },
            ) { Text("Valider") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}
