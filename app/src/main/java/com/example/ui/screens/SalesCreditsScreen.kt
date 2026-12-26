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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Client
import com.example.data.CreditPayment
import com.example.data.Formatters
import com.example.data.LoadingSlip
import com.example.data.Product
import com.example.data.Sale
import com.example.data.Seller
import com.example.data.TransactionLineItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoLine
import com.example.ui.components.QuantityStepper
import com.example.ui.components.StatusPill
import com.example.util.PdfReportPrinter

@Composable
fun SalesCreditsScreen(
    sales: List<Sale>,
    loadingSlips: List<LoadingSlip>,
    clients: List<Client>,
    creditPayments: List<CreditPayment>,
    sellers: List<Seller>,
    products: List<Product>,
    currency: String,
    isBusy: Boolean,
    showNewSaleDialog: Boolean,
    onDismissNewSale: () -> Unit,
    onRequestNewSale: () -> Unit,
    onRecordSale: (Seller, Client?, List<TransactionLineItem>, Double, Boolean) -> Unit,
    onSaveClient: (String?, String, String, String, Double, Double) -> Unit,
    onDeleteClient: (String) -> Unit,
    onRecordCreditEntry: (Client, Seller?, Double, Boolean, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showClientDialog by remember { mutableStateOf(false) }
    var editingClient by remember { mutableStateOf<Client?>(null) }
    var paymentTargetClient by remember { mutableStateOf<Client?>(null) }
    var isPaymentMode by remember { mutableStateOf(true) }
    var showSalesPdfDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Ventes (${sales.size})") },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Crédits (${clients.size})") },
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Journal (${creditPayments.size})") },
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
                        OutlinedButton(
                            onClick = { showSalesPdfDialog = true },
                            enabled = sellers.isNotEmpty() || sales.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("sales_print_pdf_button"),
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Imprimer journal de vente par vendeur (PDF)")
                        }
                    }
                    if (sales.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucune vente enregistrée",
                                description = "Saisissez les ventes de vos vendeurs en espèces, crédit ou paiement mixte.",
                                actionLabel = "Nouvelle vente",
                                onAction = onRequestNewSale,
                                icon = Icons.Rounded.PointOfSale,
                            )
                        }
                    } else {
                        items(sales, key = { it.id }) { sale ->
                            SaleCard(sale = sale, currency = currency)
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
                    item {
                        val totalDebt = clients.sumOf { it.creditBalance }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        "Total créances clients",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                                    )
                                    Text(
                                        Formatters.money(totalDebt, currency),
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                                StatusPill(
                                    text = "${clients.count { it.creditBalance > 0 }} actifs",
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { showClientDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("add_client_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ajouter un client")
                        }
                    }
                    if (clients.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucun client enregistré",
                                description = "Ajoutez vos clients et définissez leurs plafonds de crédit.",
                                icon = Icons.Rounded.AccountBalanceWallet,
                            )
                        }
                    } else {
                        items(clients, key = { it.id }) { client ->
                            ClientCreditCard(
                                client = client,
                                currency = currency,
                                onCollectPayment = {
                                    isPaymentMode = true
                                    paymentTargetClient = client
                                },
                                onAddCredit = {
                                    isPaymentMode = false
                                    paymentTargetClient = client
                                },
                                onEdit = { editingClient = client },
                                onDelete = { onDeleteClient(client.id) },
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (creditPayments.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Aucun mouvement de crédit",
                                description = "Chaque vente à crédit et chaque règlement client sera tracé ici.",
                                icon = Icons.Rounded.Payments,
                            )
                        }
                    } else {
                        items(creditPayments, key = { it.id }) { entry ->
                            CreditLedgerRow(entry = entry, currency = currency)
                        }
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showNewSaleDialog) {
        NewSaleDialog(
            sellers = sellers,
            clients = clients,
            products = products,
            currency = currency,
            isBusy = isBusy,
            onDismiss = onDismissNewSale,
            onConfirm = { seller, client, items, cash, deductStock ->
                onDismissNewSale()
                onRecordSale(seller, client, items, cash, deductStock)
            },
        )
    }

    if (showClientDialog || editingClient != null) {
        ClientFormDialog(
            initial = editingClient,
            isBusy = isBusy,
            onDismiss = {
                showClientDialog = false
                editingClient = null
            },
            onSave = { name, phone, zone, limit, initialBal ->
                val id = editingClient?.id
                showClientDialog = false
                editingClient = null
                onSaveClient(id, name, phone, zone, limit, initialBal)
            },
        )
    }

    paymentTargetClient?.let { client ->
        CreditEntryDialog(
            client = client,
            sellers = sellers,
            isPayment = isPaymentMode,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { paymentTargetClient = null },
            onConfirm = { seller, amount, notes ->
                paymentTargetClient = null
                onRecordCreditEntry(client, seller, amount, isPaymentMode, notes)
            },
        )
    }

    if (showSalesPdfDialog) {
        var pickedSeller by remember { mutableStateOf<Seller?>(null) }
        AlertDialog(
            onDismissRequest = { showSalesPdfDialog = false },
            title = { Text("Journal de vente PDF") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choisissez un vendeur ou imprimez le journal complet (inclut ventes directes et tournées clôturées).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = pickedSeller == null,
                            onClick = { pickedSeller = null },
                            label = { Text("Tous") },
                        )
                        sellers.forEach { s ->
                            FilterChip(
                                selected = pickedSeller?.id == s.id,
                                onClick = { pickedSeller = s },
                                label = { Text(s.name) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSalesPdfDialog = false
                        PdfReportPrinter.printSalesBySellerReport(
                            context = context,
                            selectedSeller = pickedSeller,
                            sellers = sellers,
                            sales = sales,
                            loadingSlips = loadingSlips,
                            currency = currency,
                        )
                    },
                    modifier = Modifier.testTag("confirm_print_sales_pdf"),
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Générer PDF")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSalesPdfDialog = false }) { Text("Annuler") }
            },
        )
    }
}

@Composable
private fun SaleCard(sale: Sale, currency: String) {
    val (bg, fg) = when (sale.paymentType) {
        "ESPECES" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        "MIXTE" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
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
                    Text(sale.clientName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Vendeur : ${sale.sellerName} • ${sale.reference}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusPill(sale.paymentType, bg, fg)
            }
            sale.items.take(3).forEach { line ->
                InfoLine("${line.qty}× ${line.productName}", Formatters.money(line.lineTotal, currency))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            InfoLine("Total", Formatters.money(sale.totalAmount, currency), bold = true)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Espèces : ${Formatters.money(sale.cashAmount, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                if (sale.creditAmount > 0.01) {
                    Text(
                        "Crédit : ${Formatters.money(sale.creditAmount, currency)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClientCreditCard(
    client: Client,
    currency: String,
    onCollectPayment: () -> Unit,
    onAddCredit: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (client.isOverLimit) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant,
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
                    Text(client.name, style = MaterialTheme.typography.titleMedium)
                    val meta = listOf(client.zone, client.phone).filter { it.isNotBlank() }.joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        Formatters.money(client.creditBalance, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (client.creditBalance > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                    )
                    if (client.isOverLimit) {
                        StatusPill("PLAFOND DÉPASSÉ", MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError)
                    }
                }
            }

            if (client.creditLimit > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { client.usageRatio },
                        color = if (client.isOverLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                    Text(
                        "Plafond : ${Formatters.money(client.creditLimit, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = onCollectPayment,
                        enabled = client.creditBalance > 0.0,
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Encaisser") }
                    OutlinedButton(
                        onClick = onAddCredit,
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("+ Crédit") }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Modifier client")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Supprimer client", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditLedgerRow(entry: CreditPayment, currency: String) {
    val isPayment = entry.type == "REGLEMENT"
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
                    .background(
                        if (isPayment) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.errorContainer
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPayment) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = if (isPayment) MaterialTheme.colorScheme.onTertiaryContainer
                    else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.clientName, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${if (isPayment) "Règlement" else "Crédit ajouté"} • ${entry.dateStr}" +
                        if (entry.sellerName.isNotBlank()) " • ${entry.sellerName}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (entry.notes.isNotBlank()) {
                    Text(entry.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                text = (if (isPayment) "-" else "+") + Formatters.money(entry.amount, currency),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isPayment) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun NewSaleDialog(
    sellers: List<Seller>,
    clients: List<Client>,
    products: List<Product>,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Seller, Client?, List<TransactionLineItem>, Double, Boolean) -> Unit,
) {
    var selectedSeller by remember { mutableStateOf(sellers.firstOrNull()) }
    var selectedClient by remember { mutableStateOf<Client?>(null) }
    val quantities = remember { mutableStateMapOf<String, Long>() }
    var cashText by remember { mutableStateOf("") }
    var deductStock by remember { mutableStateOf(true) }

    val lineItems = products.mapNotNull { prod ->
        val qty = quantities[prod.id] ?: 0L
        if (qty > 0L) {
            TransactionLineItem(
                productId = prod.id,
                productName = prod.name,
                qty = qty,
                unitPrice = prod.salePrice,
                lineTotal = qty * prod.salePrice,
            )
        } else null
    }
    val total = lineItems.sumOf { it.lineTotal }
    val cashVal = if (cashText.isBlank()) total else cashText.replace(",", ".").toDoubleOrNull() ?: 0.0
    val creditVal = (total - cashVal).coerceAtLeast(0.0)
    val needsClient = creditVal > 0.01 && selectedClient == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvelle vente vendeur") },
        text = {
            if (sellers.isEmpty() || products.isEmpty()) {
                Text(
                    if (sellers.isEmpty()) "Ajoutez d'abord un vendeur dans l'onglet Tournée."
                    else "Ajoutez d'abord des produits dans l'onglet Stock.",
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Vendeur *", style = MaterialTheme.typography.labelMedium)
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

                    Text("Client (obligatoire si crédit)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedClient == null,
                            onClick = { selectedClient = null },
                            label = { Text("Comptoir") },
                        )
                        clients.forEach { c ->
                            FilterChip(
                                selected = selectedClient?.id == c.id,
                                onClick = { selectedClient = c },
                                label = { Text(c.name) },
                            )
                        }
                    }

                    Text("Produits vendus", style = MaterialTheme.typography.labelMedium)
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
                                    "${Formatters.money(prod.salePrice, currency)} • Stock: ${prod.stockQty}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            QuantityStepper(
                                value = qty,
                                onValueChange = { quantities[prod.id] = it },
                                minValue = 0L,
                                maxValue = if (deductStock) prod.stockQty else Long.MAX_VALUE,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = deductStock, onCheckedChange = { deductStock = it })
                        Text("Déduire du stock entrepôt", style = MaterialTheme.typography.bodySmall)
                    }

                    HorizontalDivider()
                    InfoLine("Total vente", Formatters.money(total, currency), MaterialTheme.colorScheme.primary, bold = true)
                    OutlinedTextField(
                        value = cashText,
                        onValueChange = { cashText = it },
                        label = { Text("Espèces reçues (vide = comptant)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (creditVal > 0.01) {
                        InfoLine("Part à crédit", Formatters.money(creditVal, currency), MaterialTheme.colorScheme.error, bold = true)
                        if (needsClient) {
                            Text(
                                "Sélectionnez un client ci-dessus pour attribuer ce crédit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedSeller != null && lineItems.isNotEmpty() && !needsClient && !isBusy,
                onClick = { onConfirm(selectedSeller!!, selectedClient, lineItems, cashVal.coerceIn(0.0, total), deductStock) },
                modifier = Modifier.testTag("confirm_sale_button"),
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun ClientFormDialog(
    initial: Client?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, Double) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var zone by remember { mutableStateOf(initial?.zone ?: "") }
    var limitText by remember { mutableStateOf(initial?.creditLimit?.takeIf { it > 0 }?.toString() ?: "") }
    var initialBalText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nouveau client" else "Modifier client") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom / Boutique *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("client_name_input"),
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
                    value = zone,
                    onValueChange = { zone = it },
                    label = { Text("Zone / Quartier") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("Plafond crédit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (initial == null) {
                    OutlinedTextField(
                        value = initialBalText,
                        onValueChange = { initialBalText = it },
                        label = { Text("Solde initial dû (optionnel)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && !isBusy,
                onClick = {
                    val limit = limitText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val bal = initialBalText.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    onSave(name, phone, zone, limit, bal)
                },
                modifier = Modifier.testTag("save_client_button"),
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun CreditEntryDialog(
    client: Client,
    sellers: List<Seller>,
    isPayment: Boolean,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Seller?, Double, String) -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedSeller by remember { mutableStateOf<Seller?>(null) }
    val amount = amountText.replace(",", ".").toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isPayment) "Encaisser règlement" else "Ajouter crédit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoLine("Client", client.name, bold = true)
                InfoLine("Solde actuel", Formatters.money(client.creditBalance, currency), MaterialTheme.colorScheme.error, bold = true)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Montant ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (sellers.isNotEmpty()) {
                    Text("Vendeur (optionnel)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedSeller == null,
                            onClick = { selectedSeller = null },
                            label = { Text("Dépôt") },
                        )
                        sellers.forEach { s ->
                            FilterChip(
                                selected = selectedSeller?.id == s.id,
                                onClick = { selectedSeller = s },
                                label = { Text(s.name) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note / Référence") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = amount > 0.0 && !isBusy,
                onClick = { onConfirm(selectedSeller, amount, notes) },
            ) { Text(if (isPayment) "Encaisser" else "Ajouter") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
