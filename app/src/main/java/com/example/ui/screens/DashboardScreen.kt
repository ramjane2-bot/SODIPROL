package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StoreMallDirectory
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Formatters
import com.example.ui.DashboardData
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill

@Composable
fun DashboardScreen(
    data: DashboardData,
    currency: String,
    userDisplayName: String,
    onNavigateTab: (Int) -> Unit,
    onOpenGms: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Banner Card with generated architectural logistics backdrop
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_dashboard_banner_1798161366908)
                } else {
                    null
                }
                AsyncImage(
                    model = R.drawable.img_dashboard_banner_1798161366908,
                    contentDescription = null,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xD9082E38),
                                    Color(0x990F4C5C),
                                    Color(0x550F4C5C),
                                ),
                            ),
                        ),
                )
                Column(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bonjour, $userDisplayName",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "DistriFlux",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Paramètres et compte",
                                tint = Color.White,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text(
                                text = "Ventes aujourd'hui",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                            Text(
                                text = Formatters.money(data.todaySalesTotal, currency),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                        StatusPill(
                            text = "${data.activeSlips.size} en tournée",
                            containerColor = Color(0xFFF59E0B),
                            contentColor = Color(0xFF3E1C02),
                        )
                    }
                }
            }
        }

        // KPI Grid 2x2
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        label = "Stock entrepôt",
                        value = Formatters.money(data.totalStockValue, currency),
                        helper = "${data.products.size} réf. • ${data.lowStockProducts.size} alerte(s)",
                        icon = Icons.Rounded.Inventory2,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { onNavigateTab(1) },
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        label = "Crédit clients",
                        value = Formatters.money(data.totalClientCredit, currency),
                        helper = "${data.clients.count { it.creditBalance > 0 }} débiteur(s)",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        onClick = { onNavigateTab(4) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    KpiCard(
                        label = "CA cumulé",
                        value = Formatters.money(data.allTimeSalesTotal, currency),
                        helper = "${data.sales.size} ventes • ${data.closedSlips.size} clôturées",
                        icon = Icons.Rounded.TrendingUp,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        onClick = { onNavigateTab(4) },
                        modifier = Modifier.weight(1f),
                    )
                    KpiCard(
                        label = "Achats fourn.",
                        value = Formatters.money(data.totalPurchasesAmount, currency),
                        helper = "Reste : ${Formatters.money(data.unpaidPurchasesAmount, currency)}",
                        icon = Icons.Rounded.AddShoppingCart,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = { onNavigateTab(2) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Quick Actions
        item {
            SectionHeader(title = "Accès rapides")
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.AddShoppingCart,
                    label = "Achat\nfourn.",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { onNavigateTab(2) },
                    modifier = Modifier.weight(1f).testTag("quick_purchase_btn"),
                )
                QuickActionTile(
                    icon = Icons.Rounded.LocalShipping,
                    label = "Bon de\ncharg.",
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = { onNavigateTab(3) },
                    modifier = Modifier.weight(1f).testTag("quick_loading_btn"),
                )
                QuickActionTile(
                    icon = Icons.Rounded.AssignmentReturn,
                    label = "Retour\ntournée",
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = { onNavigateTab(3) },
                    modifier = Modifier.weight(1f).testTag("quick_return_btn"),
                )
                QuickActionTile(
                    icon = Icons.Rounded.PointOfSale,
                    label = "Vente &\ncrédit",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = { onNavigateTab(4) },
                    modifier = Modifier.weight(1f).testTag("quick_sale_btn"),
                )
            }
        }

        // Grandes Surfaces (GMS sans valeur -> récupération fournisseur) Banner
        item {
            val hasPending = data.pendingGmsDeliveries.isNotEmpty()
            Surface(
                onClick = onOpenGms,
                shape = RoundedCornerShape(18.dp),
                color = if (hasPending) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (hasPending) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier.fillMaxWidth().testTag("dashboard_gms_card"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (hasPending) MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.primaryContainer
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StoreMallDirectory,
                            contentDescription = "Grandes surfaces",
                            tint = if (hasPending) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Grandes surfaces (sans valeur)",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (hasPending) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (hasPending) {
                                "${data.pendingGmsUnits} unité(s) à récupérer chez les fournisseurs"
                            } else {
                                "Livrer depuis le stock et récupérer en équivalent"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasPending) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusPill(
                        text = if (hasPending) "${data.pendingGmsDeliveries.size} ouvert(s)" else "Ouvrir",
                        containerColor = if (hasPending) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (hasPending) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        // Active Routes Summary
        item {
            SectionHeader(
                title = "Tournées en cours",
                subtitle = "${data.activeSlips.size} bon(s) ouvert(s)",
            )
        }
        if (data.activeSlips.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Aucune tournée active",
                    description = "Créez un bon de chargement journalier pour envoyer un vendeur en tournée.",
                    actionLabel = "Aller aux tournées",
                    onAction = { onNavigateTab(3) },
                    showVanIllustration = true,
                )
            }
        } else {
            items(data.activeSlips.take(3), key = { it.id }) { slip ->
                Surface(
                    onClick = { onNavigateTab(3) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalShipping,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slip.sellerName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${slip.reference} • ${slip.routeZone.ifBlank { slip.vehicle.ifBlank { slip.dateStr } }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.money(slip.totalLoadedValue, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${slip.totalLoadedUnits} u.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Low stock alerts
        if (data.lowStockProducts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Alertes stock bas",
                    subtitle = "${data.lowStockProducts.size} produit(s) à réapprovisionner",
                )
            }
            items(data.lowStockProducts.take(4), key = { it.id }) { prod ->
                Surface(
                    onClick = { onNavigateTab(1) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Alerte stock",
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prod.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Seuil : ${prod.minStockAlert} ${prod.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusPill(
                            text = "${prod.stockQty} rest.",
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        )
                    }
                }
            }
        }

        // Over-limit credit alerts
        if (data.overLimitClients.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Plafonds crédit dépassés",
                    subtitle = "${data.overLimitClients.size} client(s) à relancer",
                )
            }
            items(data.overLimitClients.take(3), key = { it.id }) { client ->
                Surface(
                    onClick = { onNavigateTab(4) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(client.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Plafond : ${Formatters.money(client.creditLimit, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = Formatters.money(client.creditBalance, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}
