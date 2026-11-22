package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TableRestaurant
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DailySalesPoint
import com.example.data.DashboardMetrics
import com.example.data.Order
import com.example.data.Store
import com.example.data.UiState
import com.example.ui.theme.LocalRestoColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.formatCompactRupiah
import com.example.util.formatRupiah

@Composable
fun AdminDashboardScreen(
    ordersState: UiState<List<Order>>,
    metrics: DashboardMetrics,
    ownStore: Store?,
    onToggleStoreOpen: (Boolean) -> Unit,
    onOpenKitchenQueue: () -> Unit,
    onOpenMenuManager: () -> Unit
) {
    val restoColors = LocalRestoColors.current

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Store Open Status Strip
            if (ownStore != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, restoColors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (ownStore.open) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.error
                                        )
                                )
                                Column {
                                    Text(
                                        text = ownStore.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (ownStore.open) "Buka • Menerima pesanan real-time" else "Tutup sementara",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = ownStore.open,
                                onCheckedChange = onToggleStoreOpen,
                                modifier = Modifier.testTag("store_open_switch")
                            )
                        }
                    }
                }
            }

            // 2. Hero Revenue Card: Total Penjualan Hari Ini + Total Pendapatan
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(restoColors.heroDarkStart, restoColors.heroDarkEnd)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = Color(0xFFF8C56B),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "RINGKASAN KINERJA",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFF4E6),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "${metrics.todayOrderCount} transaksi hari ini",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFEBD9C8)
                            )
                        }

                        Column {
                            Text(
                                text = "Total Penjualan Hari Ini",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFEBD9C8)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatRupiah(metrics.todaySales),
                                style = MaterialTheme.typography.displaySmall,
                                fontFamily = MonoFontFamily,
                                color = Color.White,
                                modifier = Modifier.testTag("kpi_today_sales")
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = Color(0xFF8BE2B9),
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Total Pendapatan",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFEBD9C8)
                                    )
                                    Text(
                                        text = formatRupiah(metrics.totalRevenue),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = MonoFontFamily,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("kpi_total_revenue")
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Rata-rata",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFEBD9C8)
                                )
                                Text(
                                    text = formatCompactRupiah(metrics.avgOrderValue),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = MonoFontFamily,
                                    color = Color(0xFFF8C56B)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Loading or Error Banner if needed
            if (ordersState is UiState.Loading) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Menyinkronkan data penjualan real-time…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (ordersState is UiState.Error) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = ordersState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // 4. Kitchen Operations KPI Grid (Pesanan Masuk, Diproses, Selesai)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KitchenKpiTile(
                        title = "Pesanan Masuk",
                        count = metrics.incomingOrdersCount,
                        icon = Icons.Rounded.NotificationsActive,
                        tintBg = restoColors.pendingBg,
                        tintInk = restoColors.pendingInk,
                        onClick = onOpenKitchenQueue,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_incoming_orders")
                    )
                    KitchenKpiTile(
                        title = "Diproses",
                        count = metrics.processingOrdersCount,
                        icon = Icons.Rounded.LocalFireDepartment,
                        tintBg = restoColors.processingBg,
                        tintInk = restoColors.processingInk,
                        onClick = onOpenKitchenQueue,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_processing_orders")
                    )
                    KitchenKpiTile(
                        title = "Selesai",
                        count = metrics.completedOrdersCount,
                        icon = Icons.Rounded.CheckCircle,
                        tintBg = restoColors.completedBg,
                        tintInk = restoColors.completedInk,
                        onClick = onOpenKitchenQueue,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("kpi_completed_orders")
                    )
                }
            }

            // 5. Daily Sales Analytics 7-Day Interactive Chart
            item {
                DailySalesAnalyticsCard(series = metrics.dailySeries)
            }

            // 6. Dine-In vs Takeaway Split
            item {
                OrderChannelBreakdownCard(
                    dineInCount = metrics.dineInCount,
                    takeawayCount = metrics.takeawayCount
                )
            }

            // 7. Top Selling Menu Items
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, restoColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Menu Terlaris",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Berdasarkan porsi terjual dari seluruh transaksi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = onOpenMenuManager) {
                                Text("Kelola Menu")
                            }
                        }

                        if (metrics.topMenus.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Belum ada transaksi tercatat. Pesanan pelanggan akan otomatis mengisi peringkat menu terlaris.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            metrics.topMenus.forEachIndexed { idx, stat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (idx == 0) MaterialTheme.colorScheme.primaryContainer
                                                    else MaterialTheme.colorScheme.surfaceVariant
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "#${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontFamily = MonoFontFamily,
                                                color = if (idx == 0) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = stat.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${stat.quantitySold} porsi terjual",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatRupiah(stat.revenue),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontFamily = MonoFontFamily,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun KitchenKpiTile(
    title: String,
    count: Int,
    icon: ImageVector,
    tintBg: Color,
    tintInk: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val restoColors = LocalRestoColors.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, restoColors.cardBorder),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tintBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tintInk,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = MonoFontFamily,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailySalesAnalyticsCard(series: List<DailySalesPoint>) {
    val restoColors = LocalRestoColors.current
    var selectedIdx by remember(series.size) { mutableIntStateOf((series.size - 1).coerceAtLeast(0)) }
    val selectedPoint = series.getOrNull(selectedIdx)
    val maxRevenue = (series.maxOfOrNull { it.revenue } ?: 0L).coerceAtLeast(1L)

    val primaryColor = MaterialTheme.colorScheme.primary
    val mutedBarColor = MaterialTheme.colorScheme.primaryContainer
    val gridColor = restoColors.cardBorder

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, restoColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "Analitik Penjualan Harian",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "7 hari terakhir • Ketuk batang untuk detail",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (selectedPoint != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formatRupiah(selectedPoint.revenue),
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${selectedPoint.fullDateLabel} • ${selectedPoint.orderCount} order",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (series.isNotEmpty()) {
                // Native Compose Canvas Bar Chart
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val horizontalLines = 3
                    for (i in 0..horizontalLines) {
                        val y = size.height * (i.toFloat() / horizontalLines)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    val slotWidth = size.width / series.size
                    val barWidth = (slotWidth * 0.48f).coerceAtLeast(12.dp.toPx())
                    series.forEachIndexed { idx, point ->
                        val ratio = (point.revenue.toFloat() / maxRevenue.toFloat()).coerceIn(0f, 1f)
                        val barHeight = if (point.revenue > 0L) {
                            (size.height * 0.85f * ratio).coerceAtLeast(10.dp.toPx())
                        } else {
                            4.dp.toPx()
                        }
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        val top = size.height - barHeight
                        drawRoundRect(
                            color = if (idx == selectedIdx) primaryColor else mutedBarColor,
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    series.forEachIndexed { idx, point ->
                        val isSelected = idx == selectedIdx
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedIdx = idx }
                        ) {
                            Text(
                                text = point.shortDayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 6.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderChannelBreakdownCard(
    dineInCount: Int,
    takeawayCount: Int
) {
    val restoColors = LocalRestoColors.current
    val total = (dineInCount + takeawayCount).coerceAtLeast(1)
    val dineInRatio = dineInCount.toFloat() / total.toFloat()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, restoColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Distribusi Dine-in vs Takeaway", style = MaterialTheme.typography.titleSmall)
                Icon(
                    imageVector = Icons.Rounded.Storefront,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (dineInCount + takeawayCount > 0) {
                    if (dineInRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(dineInRatio)
                                .height(10.dp)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    if (1f - dineInRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(1f - dineInRatio)
                                .height(10.dp)
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TableRestaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Dine-in: $dineInCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = MonoFontFamily
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingBag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Takeaway: $takeawayCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = MonoFontFamily
                    )
                }
            }
        }
    }
}
