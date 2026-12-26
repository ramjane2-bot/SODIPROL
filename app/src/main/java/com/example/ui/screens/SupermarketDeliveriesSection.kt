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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.StoreMallDirectory
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.Product
import com.example.data.RecoveryLineRequest
import com.example.data.SupermarketDelivery
import com.example.data.SupermarketDeliveryItem
import com.example.data.Supplier
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoLine
import com.example.ui.components.QuantityStepper
import com.example.ui.components.StatusPill
import com.example.util.PdfReportPrinter

@Composable
fun SupermarketDeliveriesSection(
    deliveries: List<SupermarketDelivery>,
    suppliers: List<Supplier>,
    products: List<Product>,
    isBusy: Boolean,
    showNewDialog: Boolean,
    onDismissNewDialog: () -> Unit,
    onRequestNewDelivery: () -> Unit,
    onCreateDelivery: (String, Supplier, String, List<SupermarketDeliveryItem>, String) -> Unit,
    onRecoverFromSupplier: (SupermarketDelivery, List<RecoveryLineRequest>, String) -> Unit,
    onCancelDelivery: (SupermarketDelivery) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var statusFilter by remember { mutableStateOf("TOUTES") }
    var recoveringTarget by remember { mutableStateOf<SupermarketDelivery?>(null) }
    var cancellingTarget by remember { mutableStateOf<SupermarketDelivery?>(null) }

    val pendingDeliveries = remember(deliveries) { deliveries.filter { !it.isRecovered } }
    val pendingUnitsTotal = remember(pendingDeliveries) { pendingDeliveries.sumOf { it.totalRemainingUnits } }
    val owedBySupplier = remember(pendingDeliveries) {
        pendingDeliveries
            .groupBy { it.supplierName }
            .mapValues { (_, list) -> list.sumOf { it.totalRemainingUnits } }
            .entries
            .sortedByDescending { it.value }
    }

    val filtered = remember(deliveries, statusFilter) {
        when (statusFilter) {
            "EN_ATTENTE" -> deliveries.filter { it.status == "EN_ATTENTE" }
            "PARTIEL" -> deliveries.filter { it.status == "PARTIEL" }
            "RECUPERE" -> deliveries.filter { it.status == "RECUPERE" }
            else -> deliveries
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Summary Banner
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "En attente de récupération fournisseur",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                            )
                            Text(
                                text = "$pendingUnitsTotal unité(s) dues",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = "Sorties sans valeur • compensées en marchandise",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                            )
                        }
                        StatusPill(
                            text = "${pendingDeliveries.size} ouvert(s)",
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    if (owedBySupplier.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            owedBySupplier.forEach { (supName, units) ->
                                StatusPill(
                                    text = "$supName : $units u.",
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                    contentColor = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onRequestNewDelivery,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("new_gms_delivery_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Livraison Grande Surface (sans valeur)")
                    }
                }
            }
        }

        // Status filter chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = statusFilter == "TOUTES",
                    onClick = { statusFilter = "TOUTES" },
                    label = { Text("Toutes (${deliveries.size})") },
                )
                FilterChip(
                    selected = statusFilter == "EN_ATTENTE",
                    onClick = { statusFilter = "EN_ATTENTE" },
                    label = { Text("En attente (${deliveries.count { it.status == "EN_ATTENTE" }})") },
                )
                FilterChip(
                    selected = statusFilter == "PARTIEL",
                    onClick = { statusFilter = "PARTIEL" },
                    label = { Text("Partiel (${deliveries.count { it.status == "PARTIEL" }})") },
                )
                FilterChip(
                    selected = statusFilter == "RECUPERE",
                    onClick = { statusFilter = "RECUPERE" },
                    label = { Text("Récupéré (${deliveries.count { it.status == "RECUPERE" }})") },
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (deliveries.isEmpty()) "Aucune livraison GMS" else "Aucun bon pour ce filtre",
                    description = "Livrez les grandes surfaces sans valeur depuis votre stock, puis récupérez la marchandise équivalente chez le fournisseur.",
                    actionLabel = if (deliveries.isEmpty()) "Créer une livraison GMS" else null,
                    onAction = if (deliveries.isEmpty()) onRequestNewDelivery else null,
                    icon = Icons.Rounded.StoreMallDirectory,
                )
            }
        } else {
            items(filtered, key = { it.id }) { delivery ->
                SupermarketDeliveryCard(
                    delivery = delivery,
                    onRecover = { recoveringTarget = delivery },
                    onPrintPdf = { PdfReportPrinter.printSupermarketDelivery(context, delivery) },
                    onCancel = { cancellingTarget = delivery },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (showNewDialog) {
        NewSupermarketDeliveryDialog(
            suppliers = suppliers,
            products = products,
            isBusy = isBusy,
            onDismiss = onDismissNewDialog,
            onConfirm = { storeName, supplier, dateStr, items, notes ->
                onDismissNewDialog()
                onCreateDelivery(storeName, supplier, dateStr, items, notes)
            },
        )
    }

    recoveringTarget?.let { target ->
        RecoverFromSupplierDialog(
            delivery = target,
            products = products,
            isBusy = isBusy,
            onDismiss = { recoveringTarget = null },
            onConfirm = { requests, notes ->
                recoveringTarget = null
                onRecoverFromSupplier(target, requests, notes)
            },
        )
    }

    cancellingTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { cancellingTarget = null },
            title = { Text("Annuler ${target.reference} ?") },
            text = {
                Text("Les ${target.totalDeliveredUnits} unité(s) livrées à ${target.storeName} seront restituées au stock entrepôt.")
            },
            confirmButton = {
                Button(
                    enabled = !isBusy,
                    onClick = {
                        cancellingTarget = null
                        onCancelDelivery(target)
                    },
                ) { Text("Annuler le bon") }
            },
            dismissButton = {
                TextButton(onClick = { cancellingTarget = null }) { Text("Retour") }
            },
        )
    }
}

@Composable
private fun SupermarketDeliveryCard(
    delivery: SupermarketDelivery,
    onRecover: () -> Unit,
    onPrintPdf: () -> Unit,
    onCancel: () -> Unit,
) {
    val (pillLabel, pillBg, pillFg) = when (delivery.status) {
        "RECUPERE" -> Triple(
            "RÉCUPÉRÉ",
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        "PARTIEL" -> Triple(
            "PARTIEL",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        else -> Triple(
            "EN ATTENTE",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }

    val progress = if (delivery.totalDeliveredUnits > 0L) {
        (delivery.totalRecoveredUnits.toFloat() / delivery.totalDeliveredUnits.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (delivery.isRecovered) MaterialTheme.colorScheme.outlineVariant
            else MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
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
                        text = delivery.storeName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${delivery.reference} • ${delivery.dateStr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(pillLabel, pillBg, pillFg)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Fournisseur : ${delivery.supplierName}",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(
                    text = "Sans valeur",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                color = if (delivery.isRecovered) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
            )

            delivery.items.forEach { line ->
                val stateLabel = if (line.remainingQty == 0L) {
                    "${line.recoveredQty}/${line.deliveredQty} ${line.unit} ✓"
                } else {
                    "${line.recoveredQty}/${line.deliveredQty} (reste ${line.remainingQty})"
                }
                InfoLine(
                    label = line.productName,
                    value = stateLabel,
                    valueColor = if (line.remainingQty == 0L) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                    bold = line.remainingQty > 0L,
                )
            }

            if (delivery.deliveryNotes.isNotBlank()) {
                Text(
                    text = "Livraison : ${delivery.deliveryNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (delivery.recoveryNotes.isNotBlank()) {
                Text(
                    text = "Récupération : ${delivery.recoveryNotes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!delivery.isRecovered) {
                    Button(
                        onClick = onRecover,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("recover_gms_button"),
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Récupérer")
                    }
                } else {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Compensé en stock",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onPrintPdf,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("gms_print_pdf_button"),
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = "Imprimer bon GMS PDF", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF")
                }
                if (delivery.status == "EN_ATTENTE" && delivery.totalRecoveredUnits == 0L) {
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Annuler livraison GMS",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NewSupermarketDeliveryDialog(
    suppliers: List<Supplier>,
    products: List<Product>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Supplier, String, List<SupermarketDeliveryItem>, String) -> Unit,
) {
    var storeName by remember { mutableStateOf("") }
    var selectedSupplier by remember { mutableStateOf(suppliers.firstOrNull()) }
    var dateStr by remember { mutableStateOf(Formatters.todayIso()) }
    var notes by remember { mutableStateOf("") }
    val quantities = remember { mutableStateMapOf<String, Long>() }

    val selectedItems = products.mapNotNull { prod ->
        val qty = quantities[prod.id] ?: 0L
        if (qty > 0L) {
            SupermarketDeliveryItem(
                productId = prod.id,
                productName = prod.name,
                unit = prod.unit,
                deliveredQty = qty,
                recoveredQty = 0L,
            )
        } else null
    }
    val totalUnits = selectedItems.sumOf { it.deliveredQty }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Livraison Grande Surface") },
        text = {
            if (suppliers.isEmpty() || products.isEmpty()) {
                Text(
                    if (suppliers.isEmpty()) {
                        "Ajoutez d'abord un fournisseur dans l'onglet Achats pour suivre la récupération."
                    } else {
                        "Ajoutez d'abord des produits dans votre stock."
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Sortie sans valeur : le stock est débité immédiatement et sera compensé en marchandise équivalente par le fournisseur.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }

                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text("Grande surface / Enseigne *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("gms_store_input"),
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Formatters.supermarketSuggestions.forEach { suggestion ->
                            FilterChip(
                                selected = storeName.equals(suggestion, ignoreCase = true),
                                onClick = { storeName = suggestion },
                                label = { Text(suggestion) },
                            )
                        }
                    }

                    Text("Fournisseur chargé de compenser *", style = MaterialTheme.typography.labelMedium)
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

                    OutlinedTextField(
                        value = dateStr,
                        onValueChange = { dateStr = it },
                        label = { Text("Date de livraison") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Articles livrés (débités du stock)", style = MaterialTheme.typography.labelMedium)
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
                                    "Dispo : ${prod.stockQty} ${prod.unit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (prod.stockQty == 0L) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            QuantityStepper(
                                value = qty,
                                onValueChange = { quantities[prod.id] = it },
                                minValue = 0L,
                                maxValue = prod.stockQty,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("N° BL / Notes (optionnel)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    HorizontalDivider()
                    InfoLine("Total unités débitées", "$totalUnits u.", MaterialTheme.colorScheme.primary, bold = true)
                    InfoLine("Valeur facturée", "0 (Sans valeur)", MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = storeName.isNotBlank() && selectedSupplier != null && selectedItems.isNotEmpty() && !isBusy,
                onClick = {
                    onConfirm(storeName, selectedSupplier!!, dateStr, selectedItems, notes)
                },
                modifier = Modifier.testTag("confirm_gms_delivery_button"),
            ) { Text("Valider sortie") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}

@Composable
private fun RecoverFromSupplierDialog(
    delivery: SupermarketDelivery,
    products: List<Product>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<RecoveryLineRequest>, String) -> Unit,
) {
    val recoverQtys = remember(delivery.id) {
        mutableStateMapOf<String, Long>().apply {
            delivery.items.forEach { put(it.productId, it.remainingQty) }
        }
    }
    val targetProducts = remember(delivery.id) {
        mutableStateMapOf<String, String>().apply {
            delivery.items.forEach { put(it.productId, it.productId) }
        }
    }
    var notes by remember { mutableStateOf("") }

    val pendingItems = delivery.items.filter { it.remainingQty > 0L }
    val totalNow = pendingItems.sumOf { recoverQtys[it.productId] ?: 0L }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Récupération fournisseur") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfoLine("Grande surface", delivery.storeName, bold = true)
                InfoLine("Fournisseur", delivery.supplierName, MaterialTheme.colorScheme.primary, bold = true)
                HorizontalDivider()

                Text(
                    "Indiquez la quantité récupérée maintenant (et choisissez un produit équivalent si différent) :",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                pendingItems.forEach { line ->
                    val qtyNow = recoverQtys[line.productId] ?: 0L
                    val selectedTargetId = targetProducts[line.productId] ?: line.productId
                    val selectedTargetName = products.firstOrNull { it.id == selectedTargetId }?.name ?: line.productName
                    var menuExpanded by remember { mutableStateOf(false) }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(line.productName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Livré: ${line.deliveredQty} • Reste: ${line.remainingQty} ${line.unit}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                QuantityStepper(
                                    value = qtyNow,
                                    onValueChange = { recoverQtys[line.productId] = it },
                                    minValue = 0L,
                                    maxValue = line.remainingQty,
                                )
                            }

                            if (products.size > 1) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Crédité sur :",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    TextButton(
                                        onClick = { menuExpanded = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(
                                            text = if (selectedTargetId == line.productId) {
                                                "Même article"
                                            } else {
                                                "Équiv. : $selectedTargetName"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false },
                                    ) {
                                        products.forEach { prod ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (prod.id == line.productId) "${prod.name} (même article)"
                                                        else prod.name
                                                    )
                                                },
                                                onClick = {
                                                    targetProducts[line.productId] = prod.id
                                                    menuExpanded = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("N° BL fournisseur / Note (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider()
                InfoLine("Total réintégré au stock", "+$totalNow u.", MaterialTheme.colorScheme.tertiary, bold = true)
            }
        },
        confirmButton = {
            Button(
                enabled = totalNow > 0L && !isBusy,
                onClick = {
                    val reqs = pendingItems.map { line ->
                        RecoveryLineRequest(
                            originalProductId = line.productId,
                            recoverNowQty = recoverQtys[line.productId] ?: 0L,
                            targetProductId = targetProducts[line.productId] ?: line.productId,
                        )
                    }
                    onConfirm(reqs, notes)
                },
                modifier = Modifier.testTag("confirm_recover_gms_button"),
            ) { Text("Valider récupération") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}
