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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Print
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Formatters
import com.example.data.LoadingSlip
import com.example.data.LoadingSlipItem
import com.example.data.Product
import com.example.data.Seller
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoLine
import com.example.ui.components.QuantityStepper
import com.example.ui.components.StatusPill
import com.example.util.PdfReportPrinter
import kotlin.math.abs

@Composable
fun RoutesScreen(
    loadingSlips: List<LoadingSlip>,
    sellers: List<Seller>,
    products: List<Product>,
    currency: String,
    isBusy: Boolean,
    showNewSlipDialog: Boolean,
    onDismissNewSlip: () -> Unit,
    onRequestNewSlip: () -> Unit,
    onCreateLoadingSlip: (Seller, String, String, String, List<LoadingSlipItem>) -> Unit,
    onUpdateLoadingSlip: (LoadingSlip, List<LoadingSlipItem>, String) -> Unit,
    onCloseLoadingSlip: (LoadingSlip, List<LoadingSlipItem>, Double, Double, String) -> Unit,
    onSaveSeller: (String?, String, String, String, String) -> Unit,
    onDeleteSeller: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingSlip by remember { mutableStateOf<LoadingSlip?>(null) }
    var returningSlip by remember { mutableStateOf<LoadingSlip?>(null) }
    var showSellerDialog by remember { mutableStateOf(false) }
    var editingSeller by remember { mutableStateOf<Seller?>(null) }

    val activeSlips = remember(loadingSlips) { loadingSlips.filter { !it.isClosed } }
    val closedSlips = remember(loadingSlips) { loadingSlips.filter { it.isClosed } }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("En cours (${activeSlips.size})") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Clôturés (${closedSlips.size})") },
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Vendeurs (${sellers.size})") },
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (activeSlips.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucun bon de chargement actif",
                                description = if (sellers.isEmpty()) {
                                    "Ajoutez un vendeur / livreur pour préparer son bon de chargement journalier."
                                } else {
                                    "Préparez la tournée du jour : les quantités chargées seront déduites du stock entrepôt."
                                },
                                actionLabel = if (sellers.isEmpty()) "Ajouter un vendeur" else "Nouveau bon",
                                onAction = {
                                    if (sellers.isEmpty()) {
                                        selectedTab = 2
                                        showSellerDialog = true
                                    } else {
                                        onRequestNewSlip()
                                    }
                                },
                                showVanIllustration = true,
                            )
                        }
                    } else {
                        items(activeSlips, key = { it.id }) { slip ->
                            LoadingSlipCard(
                                slip = slip,
                                currency = currency,
                                onEditSlip = { editingSlip = slip },
                                onPrintPdf = { PdfReportPrinter.printLoadingSlip(context, slip, currency) },
                                onProcessReturn = { returningSlip = slip },
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (closedSlips.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucun retour clôturé",
                                description = "Les tournées clôturées avec leur décompte des retours et écart de caisse apparaîtront ici.",
                                icon = Icons.Rounded.CheckCircle,
                            )
                        }
                    } else {
                        items(closedSlips, key = { it.id }) { slip ->
                            LoadingSlipCard(
                                slip = slip,
                                currency = currency,
                                onEditSlip = {},
                                onPrintPdf = { PdfReportPrinter.printLoadingSlip(context, slip, currency) },
                                onProcessReturn = {},
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        OutlinedButton(
                            onClick = { showSellerDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("add_seller_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ajouter un vendeur / livreur")
                        }
                    }
                    if (sellers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucun vendeur enregistré",
                                description = "Créez votre équipe de vente avec véhicule et secteur de tournée.",
                                icon = Icons.Rounded.Person,
                            )
                        }
                    } else {
                        items(sellers, key = { it.id }) { seller ->
                            SellerCard(
                                seller = seller,
                                currency = currency,
                                onEdit = { editingSeller = seller },
                                onDelete = { onDeleteSeller(seller.id) },
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showNewSlipDialog) {
        NewLoadingSlipDialog(
            sellers = sellers,
            products = products,
            currency = currency,
            isBusy = isBusy,
            onDismiss = onDismissNewSlip,
            onAddSellerShortcut = {
                onDismissNewSlip()
                selectedTab = 2
                showSellerDialog = true
            },
            onConfirm = { seller, vehicle, zone, dateStr, items ->
                onDismissNewSlip()
                onCreateLoadingSlip(seller, vehicle, zone, dateStr, items)
            },
        )
    }

    editingSlip?.let { slip ->
        EditLoadingSlipDialog(
            slip = slip,
            products = products,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { editingSlip = null },
            onConfirm = { newItems, notes ->
                editingSlip = null
                onUpdateLoadingSlip(slip, newItems, notes)
            },
        )
    }

    returningSlip?.let { slip ->
        ReturnAfterRouteDialog(
            slip = slip,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { returningSlip = null },
            onConfirm = { items, cash, credit, notes ->
                returningSlip = null
                onCloseLoadingSlip(slip, items, cash, credit, notes)
            },
        )
    }

    if (showSellerDialog || editingSeller != null) {
        SellerFormDialog(
            initial = editingSeller,
            isBusy = isBusy,
            onDismiss = {
                showSellerDialog = false
                editingSeller = null
            },
            onSave = { name, phone, vehicle, zone ->
                val id = editingSeller?.id
                showSellerDialog = false
                editingSeller = null
                onSaveSeller(id, name, phone, vehicle, zone)
            },
        )
    }
}

@Composable
private fun LoadingSlipCard(
    slip: LoadingSlip,
    currency: String,
    onEditSlip: () -> Unit,
    onPrintPdf: () -> Unit,
    onProcessReturn: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (slip.isClosed) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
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
                    Text(slip.sellerName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${slip.reference} • ${slip.dateStr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val meta = listOf(slip.vehicle, slip.routeZone).filter { it.isNotBlank() }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StatusPill(
                    text = if (slip.isClosed) "CLÔTURÉ" else "EN COURS",
                    containerColor = if (slip.isClosed) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = if (slip.isClosed) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            slip.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        item.productName,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (slip.isClosed) {
                        Text(
                            "Ch:${item.loadedQty} • R:${item.returnedQty} • V:${item.soldQty}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            "${item.loadedQty} ${item.unit}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            InfoLine(
                "Valeur chargée",
                Formatters.money(slip.totalLoadedValue, currency),
                bold = !slip.isClosed,
            )

            if (slip.isClosed) {
                InfoLine("Vendu net", Formatters.money(slip.totalSoldValue, currency), MaterialTheme.colorScheme.primary, bold = true)
                InfoLine("Espèces encaissées", Formatters.money(slip.cashCollected, currency), MaterialTheme.colorScheme.tertiary)
                InfoLine("Ventes à crédit", Formatters.money(slip.creditSalesTotal, currency), MaterialTheme.colorScheme.secondary)
                val varianceColor = when {
                    abs(slip.varianceAmount) < 0.01 -> MaterialTheme.colorScheme.tertiary
                    slip.varianceAmount < 0 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }
                val varianceLabel = when {
                    abs(slip.varianceAmount) < 0.01 -> "0 (Équilibré)"
                    slip.varianceAmount > 0 -> "+${Formatters.money(slip.varianceAmount, currency)}"
                    else -> Formatters.money(slip.varianceAmount, currency)
                }
                InfoLine("Écart de caisse", varianceLabel, varianceColor, bold = true)
                if (slip.returnNotes.isNotBlank()) {
                    Text(
                        "Note : ${slip.returnNotes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onPrintPdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("print_return_pdf_button"),
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Imprimer bon de retour (PDF)")
                }
            } else {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onEditSlip,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("edit_loading_slip_button"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Modifier")
                    }
                    OutlinedButton(
                        onClick = onPrintPdf,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("print_loading_pdf_button"),
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF")
                    }
                }
                Button(
                    onClick = onProcessReturn,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("process_return_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AssignmentReturn,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Saisir retour après tournée")
                }
            }
        }
    }
}

@Composable
private fun SellerCard(
    seller: Seller,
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
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(seller.name, style = MaterialTheme.typography.titleMedium)
                    val meta = listOf(seller.vehicle, seller.routeZone, seller.phone).filter { it.isNotBlank() }.joinToString(" • ")
                    Text(
                        meta.ifBlank { "Aucune tournée assignée" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Modifier vendeur")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Supprimer vendeur", tint = MaterialTheme.colorScheme.error)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Ventes : ${Formatters.money(seller.totalSales, currency)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "Encaissé : ${Formatters.money(seller.totalCollected, currency)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

@Composable
private fun NewLoadingSlipDialog(
    sellers: List<Seller>,
    products: List<Product>,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAddSellerShortcut: () -> Unit,
    onConfirm: (Seller, String, String, String, List<LoadingSlipItem>) -> Unit,
) {
    var selectedSeller by remember { mutableStateOf(sellers.firstOrNull()) }
    var vehicle by remember(selectedSeller) { mutableStateOf(selectedSeller?.vehicle ?: "") }
    var routeZone by remember(selectedSeller) { mutableStateOf(selectedSeller?.routeZone ?: "") }
    var dateStr by remember { mutableStateOf(Formatters.todayIso()) }
    val quantities = remember { mutableStateMapOf<String, Long>() }

    val availableProducts = remember(products) { products.filter { it.stockQty > 0L } }
    val slipItems = availableProducts.mapNotNull { prod ->
        val qty = quantities[prod.id] ?: 0L
        if (qty > 0L) {
            LoadingSlipItem(
                productId = prod.id,
                productName = prod.name,
                unit = prod.unit,
                unitPrice = prod.salePrice,
                loadedQty = qty,
                returnedQty = 0L,
                damagedQty = 0L,
                soldQty = 0L,
            )
        } else null
    }
    val totalValue = slipItems.sumOf { it.loadedQty * it.unitPrice }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bon de chargement journalier") },
        text = {
            if (sellers.isEmpty() || availableProducts.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (sellers.isEmpty()) "Ajoutez d'abord un vendeur / livreur."
                        else "Aucun produit en stock disponible pour le chargement.",
                    )
                    if (sellers.isEmpty()) {
                        TextButton(onClick = onAddSellerShortcut) { Text("Ajouter un vendeur") }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Vendeur / Livreur", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        sellers.forEach { s ->
                            FilterChip(
                                selected = selectedSeller?.id == s.id,
                                onClick = { selectedSeller = s },
                                label = { Text(s.name) },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = vehicle,
                            onValueChange = { vehicle = it },
                            label = { Text("Véhicule") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = dateStr,
                            onValueChange = { dateStr = it },
                            label = { Text("Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = routeZone,
                        onValueChange = { routeZone = it },
                        label = { Text("Secteur / Tournée") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Produits à charger (stock -)", style = MaterialTheme.typography.labelMedium)
                    availableProducts.forEach { prod ->
                        val qty = quantities[prod.id] ?: 0L
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    "Dispo: ${prod.stockQty} ${prod.unit} • ${Formatters.money(prod.salePrice, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    HorizontalDivider()
                    InfoLine(
                        "Valeur totale chargée",
                        Formatters.money(totalValue, currency),
                        MaterialTheme.colorScheme.primary,
                        bold = true,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedSeller != null && slipItems.isNotEmpty() && !isBusy,
                onClick = { onConfirm(selectedSeller!!, vehicle, routeZone, dateStr, slipItems) },
                modifier = Modifier.testTag("confirm_loading_slip_button"),
            ) {
                Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Valider départ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun ReturnAfterRouteDialog(
    slip: LoadingSlip,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<LoadingSlipItem>, Double, Double, String) -> Unit,
) {
    val returnedMap = remember { mutableStateMapOf<String, Long>() }
    val damagedMap = remember { mutableStateMapOf<String, Long>() }
    var cashText by remember { mutableStateOf("") }
    var creditText by remember { mutableStateOf("0") }
    var returnNotes by remember { mutableStateOf("") }

    val reconciled = slip.items.map { item ->
        val ret = returnedMap[item.productId] ?: 0L
        val dmg = damagedMap[item.productId] ?: 0L
        item.copy(
            returnedQty = ret,
            damagedQty = dmg,
            soldQty = (item.loadedQty - ret - dmg).coerceAtLeast(0L),
        )
    }
    val totalSoldValue = reconciled.sumOf { it.soldQty * it.unitPrice }
    val cashVal = if (cashText.isBlank()) totalSoldValue - (creditText.replace(",", ".").toDoubleOrNull() ?: 0.0)
    else cashText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val creditVal = creditText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val variance = (cashVal.coerceAtLeast(0.0) + creditVal.coerceAtLeast(0.0)) - totalSoldValue

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Retour tournée • ${slip.sellerName}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Saisissez les invendus (réintégrés au stock) et avaries pour calculer la vente nette.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                reconciled.forEach { line ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(line.productName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Vendu : ${line.soldQty} / ${line.loadedQty}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Retour bon état (+stock)", style = MaterialTheme.typography.bodySmall)
                                QuantityStepper(
                                    value = line.returnedQty,
                                    onValueChange = { returnedMap[line.productId] = it },
                                    minValue = 0L,
                                    maxValue = (line.loadedQty - line.damagedQty).coerceAtLeast(0L),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Avarie / Perte", style = MaterialTheme.typography.bodySmall)
                                QuantityStepper(
                                    value = line.damagedQty,
                                    onValueChange = { damagedMap[line.productId] = it },
                                    minValue = 0L,
                                    maxValue = (line.loadedQty - line.returnedQty).coerceAtLeast(0L),
                                )
                            }
                        }
                    }
                }
                HorizontalDivider()
                InfoLine("Chiffre attendu (vendu)", Formatters.money(totalSoldValue, currency), MaterialTheme.colorScheme.primary, bold = true)
                OutlinedTextField(
                    value = cashText,
                    onValueChange = { cashText = it },
                    label = { Text("Espèces versées (vide = solde)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = creditText,
                    onValueChange = { creditText = it },
                    label = { Text("Total ventes à crédit ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val varianceColor = when {
                    abs(variance) < 0.01 -> MaterialTheme.colorScheme.tertiary
                    variance < 0 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }
                InfoLine(
                    "Écart de caisse",
                    if (abs(variance) < 0.01) "0 (Équilibré)" else Formatters.money(variance, currency),
                    varianceColor,
                    bold = true,
                )
                OutlinedTextField(
                    value = returnNotes,
                    onValueChange = { returnNotes = it },
                    label = { Text("Observations de clôture") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy && cashVal >= 0.0 && creditVal >= 0.0,
                onClick = { onConfirm(reconciled, cashVal.coerceAtLeast(0.0), creditVal.coerceAtLeast(0.0), returnNotes) },
                modifier = Modifier.testTag("confirm_close_route_button"),
            ) { Text("Clôturer tournée") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun SellerFormDialog(
    initial: Seller?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var vehicle by remember { mutableStateOf(initial?.vehicle ?: "") }
    var zone by remember { mutableStateOf(initial?.routeZone ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouveau vendeur" else "Modifier vendeur") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom complet *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("seller_name_input"),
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
                    value = vehicle,
                    onValueChange = { vehicle = it },
                    label = { Text("Véhicule / Matricule") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = zone,
                    onValueChange = { zone = it },
                    label = { Text("Secteur / Tournée") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && !isBusy,
                onClick = { onSave(name, phone, vehicle, zone) },
                modifier = Modifier.testTag("save_seller_button"),
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun EditLoadingSlipDialog(
    slip: LoadingSlip,
    products: List<Product>,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<LoadingSlipItem>, String) -> Unit,
) {
    val existingQtyMap = remember(slip) { slip.items.associate { it.productId to it.loadedQty } }
    val quantities = remember(slip) {
        mutableStateMapOf<String, Long>().apply {
            slip.items.forEach { put(it.productId, it.loadedQty) }
        }
    }
    var notes by remember(slip) { mutableStateOf(slip.returnNotes) }

    // Include products currently on slip AND any product with stock > 0
    val editableProducts = remember(products, slip) {
        val byId = products.associateBy { it.id }.toMutableMap()
        val list = mutableListOf<Product>()
        val seen = mutableSetOf<String>()
        slip.items.forEach { item ->
            val p = byId[item.productId]
            if (p != null) {
                list.add(p)
                seen.add(p.id)
            } else {
                list.add(
                    Product(
                        id = item.productId,
                        name = item.productName,
                        unit = item.unit,
                        salePrice = item.unitPrice,
                        stockQty = 0L,
                    )
                )
                seen.add(item.productId)
            }
        }
        products.filter { it.id !in seen && it.stockQty > 0L }.forEach { list.add(it) }
        list
    }

    val updatedItems = editableProducts.mapNotNull { prod ->
        val qty = quantities[prod.id] ?: 0L
        if (qty > 0L) {
            val prev = slip.items.firstOrNull { it.productId == prod.id }
            LoadingSlipItem(
                productId = prod.id,
                productName = prod.name,
                unit = prev?.unit ?: prod.unit,
                unitPrice = prev?.unitPrice ?: prod.salePrice,
                loadedQty = qty,
                returnedQty = 0L,
                damagedQty = 0L,
                soldQty = 0L,
            )
        } else null
    }
    val totalValue = updatedItems.sumOf { it.loadedQty * it.unitPrice }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier ${slip.reference}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Saisissez les quantités manuellement. Le stock entrepôt est ajusté automatiquement selon la différence.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                editableProducts.forEach { prod ->
                    val oldQty = existingQtyMap[prod.id] ?: 0L
                    val maxAllowed = oldQty + prod.stockQty
                    val qty = quantities[prod.id] ?: 0L
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prod.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "Max: $maxAllowed (déjà: $oldQty, dépôt: ${prod.stockQty})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        QuantityStepper(
                            value = qty,
                            onValueChange = { quantities[prod.id] = it },
                            minValue = 0L,
                            maxValue = maxAllowed,
                        )
                    }
                }
                HorizontalDivider()
                InfoLine("Nouvelle valeur chargée", Formatters.money(totalValue, currency), MaterialTheme.colorScheme.primary, bold = true)
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = updatedItems.isNotEmpty() && !isBusy,
                onClick = { onConfirm(updatedItems, notes) },
                modifier = Modifier.testTag("confirm_edit_loading_slip_button"),
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
