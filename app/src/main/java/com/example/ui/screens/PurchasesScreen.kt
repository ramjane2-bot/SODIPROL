package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.Supplier
import com.example.data.TransactionLineItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoLine
import com.example.ui.components.QuantityStepper
import com.example.ui.components.StatusPill

@Composable
fun PurchasesScreen(
    suppliers: List<Supplier>,
    purchases: List<Purchase>,
    products: List<Product>,
    currency: String,
    isBusy: Boolean,
    showNewPurchaseDialog: Boolean,
    onDismissNewPurchase: () -> Unit,
    onRequestNewPurchase: () -> Unit,
    onSaveSupplier: (String?, String, String, String, String) -> Unit,
    onDeleteSupplier: (String) -> Unit,
    onRecordPurchase: (Supplier, List<TransactionLineItem>, Double, String) -> Unit,
    onSettlePurchase: (Purchase, Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var settlingPurchase by remember { mutableStateOf<Purchase?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Achats (${purchases.size})") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Fournisseurs (${suppliers.size})") },
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (purchases.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Aucun achat fournisseur",
                            description = if (suppliers.isEmpty() || products.isEmpty()) {
                                "Créez d'abord au moins un fournisseur et un produit pour enregistrer une entrée en stock."
                            } else {
                                "Enregistrez vos commandes fournisseurs pour alimenter automatiquement le stock."
                            },
                            actionLabel = if (suppliers.isEmpty()) "Ajouter un fournisseur" else "Nouvel achat",
                            onAction = {
                                if (suppliers.isEmpty()) {
                                    selectedTab = 1
                                    showSupplierDialog = true
                                } else {
                                    onRequestNewPurchase()
                                }
                            },
                            icon = Icons.Rounded.AddShoppingCart,
                        )
                    }
                } else {
                    items(purchases, key = { it.id }) { pur ->
                        PurchaseCard(
                            purchase = pur,
                            currency = currency,
                            onSettle = { settlingPurchase = pur },
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    OutlinedButton(
                        onClick = { showSupplierDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("add_supplier_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text("Ajouter un fournisseur")
                    }
                }
                if (suppliers.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Aucun fournisseur",
                            description = "Ajoutez vos grossistes et distributeurs avec leur contact et ville.",
                            icon = Icons.Rounded.Storefront,
                        )
                    }
                } else {
                    items(suppliers, key = { it.id }) { sup ->
                        SupplierCard(
                            supplier = sup,
                            currency = currency,
                            onEdit = { editingSupplier = sup },
                            onDelete = { onDeleteSupplier(sup.id) },
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showSupplierDialog || editingSupplier != null) {
        SupplierFormDialog(
            initial = editingSupplier,
            isBusy = isBusy,
            onDismiss = {
                showSupplierDialog = false
                editingSupplier = null
            },
            onSave = { name, phone, city, notes ->
                val id = editingSupplier?.id
                showSupplierDialog = false
                editingSupplier = null
                onSaveSupplier(id, name, phone, city, notes)
            },
        )
    }

    if (showNewPurchaseDialog) {
        NewPurchaseDialog(
            suppliers = suppliers,
            products = products,
            currency = currency,
            isBusy = isBusy,
            onDismiss = onDismissNewPurchase,
            onAddSupplierShortcut = {
                onDismissNewPurchase()
                selectedTab = 1
                showSupplierDialog = true
            },
            onConfirm = { supplier, items, paid, notes ->
                onDismissNewPurchase()
                onRecordPurchase(supplier, items, paid, notes)
            },
        )
    }

    settlingPurchase?.let { pur ->
        SettlePurchaseDialog(
            purchase = pur,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { settlingPurchase = null },
            onConfirm = { amount ->
                settlingPurchase = null
                onSettlePurchase(pur, amount)
            },
        )
    }
}

@Composable
private fun PurchaseCard(
    purchase: Purchase,
    currency: String,
    onSettle: () -> Unit,
) {
    val (pillBg, pillFg) = when (purchase.paymentStatus) {
        "PAYE" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        "PARTIEL" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    Text(purchase.supplierName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${purchase.reference} • ${purchase.dateStr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(purchase.paymentStatus, pillBg, pillFg)
            }
            purchase.items.take(3).forEach { line ->
                InfoLine("${line.qty}× ${line.productName}", Formatters.money(line.lineTotal, currency))
            }
            if (purchase.items.size > 3) {
                Text(
                    "+ ${purchase.items.size - 3} autre(s) ligne(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            InfoLine("Total achat", Formatters.money(purchase.totalAmount, currency), bold = true)
            InfoLine("Payé", Formatters.money(purchase.amountPaid, currency), MaterialTheme.colorScheme.tertiary)
            if (purchase.remainingAmount > 0.01) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Reste : ${Formatters.money(purchase.remainingAmount, currency)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = onSettle) {
                        Text("Régler")
                    }
                }
            }
        }
    }
}

@Composable
private fun SupplierCard(
    supplier: Supplier,
    currency: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(supplier.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOf(supplier.city, supplier.phone).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Aucun contact" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Achats cumulés : ${Formatters.money(supplier.totalPurchased, currency)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Modifier fournisseur")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Supprimer fournisseur", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SupplierFormDialog(
    initial: Supplier?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var city by remember { mutableStateOf(initial?.city ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouveau fournisseur" else "Modifier fournisseur") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom / Raison sociale *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("supplier_name_input"),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Téléphone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("Ville") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && !isBusy,
                onClick = { onSave(name, phone, city, notes) },
                modifier = Modifier.testTag("save_supplier_button"),
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun NewPurchaseDialog(
    suppliers: List<Supplier>,
    products: List<Product>,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAddSupplierShortcut: () -> Unit,
    onConfirm: (Supplier, List<TransactionLineItem>, Double, String) -> Unit,
) {
    var selectedSupplier by remember { mutableStateOf(suppliers.firstOrNull()) }
    val quantities = remember { mutableStateMapOf<String, Long>() }
    var paidText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val lineItems = products.mapNotNull { prod ->
        val qty = quantities[prod.id] ?: 0L
        if (qty > 0L) {
            TransactionLineItem(
                productId = prod.id,
                productName = prod.name,
                qty = qty,
                unitPrice = prod.purchasePrice,
                lineTotal = qty * prod.purchasePrice,
            )
        } else null
    }
    val total = lineItems.sumOf { it.lineTotal }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvel achat fournisseur") },
        text = {
            if (suppliers.isEmpty() || products.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (suppliers.isEmpty()) "Ajoutez d'abord un fournisseur."
                        else "Ajoutez d'abord des produits dans le stock.",
                    )
                    if (suppliers.isEmpty()) {
                        TextButton(onClick = onAddSupplierShortcut) { Text("Ajouter un fournisseur") }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Fournisseur", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        suppliers.forEach { sup ->
                            FilterChip(
                                selected = selectedSupplier?.id == sup.id,
                                onClick = { selectedSupplier = sup },
                                label = { Text(sup.name) },
                            )
                        }
                    }

                    Text("Articles reçus (stock +)", style = MaterialTheme.typography.labelMedium)
                    products.forEach { prod ->
                        val qty = quantities[prod.id] ?: 0L
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "${Formatters.money(prod.purchasePrice, currency)} / ${prod.unit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            QuantityStepper(
                                value = qty,
                                onValueChange = { quantities[prod.id] = it },
                                minValue = 0L,
                            )
                        }
                    }

                    HorizontalDivider()
                    InfoLine("Total commande", Formatters.money(total, currency), MaterialTheme.colorScheme.primary, bold = true)
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it },
                        label = { Text("Montant payé (vide = tout payé)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes de livraison") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedSupplier != null && lineItems.isNotEmpty() && !isBusy,
                onClick = {
                    val paid = if (paidText.isBlank()) total else paidText.replace(",", ".").toDoubleOrNull() ?: 0.0
                    onConfirm(selectedSupplier!!, lineItems, paid, notes)
                },
                modifier = Modifier.testTag("confirm_purchase_button"),
            ) { Text("Valider entrée") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun SettlePurchaseDialog(
    purchase: Purchase,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    var amountText by remember { mutableStateOf(purchase.remainingAmount.toString()) }
    val amount = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Régler ${purchase.reference}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoLine("Fournisseur", purchase.supplierName)
                InfoLine("Reste à payer", Formatters.money(purchase.remainingAmount, currency), MaterialTheme.colorScheme.error, bold = true)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Montant versé ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = amount > 0.0 && !isBusy,
                onClick = { onConfirm(amount) },
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
