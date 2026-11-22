package com.example.ui.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TableRestaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CartItem
import com.example.data.MenuItem
import com.example.data.Order
import com.example.data.OrderType
import com.example.ui.components.OrderStatusPill
import com.example.ui.components.OrderTypePill
import com.example.ui.theme.LocalRestoColors
import com.example.ui.theme.MonoFontFamily
import com.example.util.formatRupiah

private val QuickNoteChips = listOf(
    "Tidak pedas",
    "Pedas sedang",
    "Kuah dipisah",
    "Es sedikit",
    "Tanpa MSG"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CartCheckoutSheet(
    cartItems: List<CartItem>,
    orderType: OrderType,
    tableNumber: String,
    orderNotes: String,
    isBusy: Boolean,
    onSelectOrderType: (OrderType) -> Unit,
    onTableNumberChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onIncrement: (MenuItem) -> Unit,
    onDecrement: (String) -> Unit,
    onClearCart: () -> Unit,
    onConfirmOrder: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val restoColors = LocalRestoColors.current
    val totalAmount = cartItems.sumOf { it.subtotal }
    val totalQty = cartItems.sumOf { it.quantity }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Keranjang Pesanan", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "$totalQty item siap dikirim ke dapur",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (cartItems.isNotEmpty()) {
                    TextButton(onClick = onClearCart) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kosongkan")
                    }
                }
            }

            // 1. Pilihan Dine-in / Takeaway
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pilih Tipe Pesanan", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OrderTypeOptionCard(
                        selected = orderType == OrderType.DINE_IN,
                        title = "Makan di Tempat",
                        subtitle = "Dine-in",
                        icon = Icons.Rounded.TableRestaurant,
                        onClick = { onSelectOrderType(OrderType.DINE_IN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_dine_in")
                    )
                    OrderTypeOptionCard(
                        selected = orderType == OrderType.TAKEAWAY,
                        title = "Bawa Pulang",
                        subtitle = "Takeaway",
                        icon = Icons.Rounded.ShoppingBag,
                        onClick = { onSelectOrderType(OrderType.TAKEAWAY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_takeaway")
                    )
                }

                if (orderType == OrderType.DINE_IN) {
                    OutlinedTextField(
                        value = tableNumber,
                        onValueChange = onTableNumberChange,
                        label = { Text("Nomor Meja") },
                        placeholder = { Text("Contoh: Meja 04") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("table_number_input")
                    )
                }
            }

            // 2. Daftar Item di Keranjang
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, restoColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    cartItems.forEachIndexed { idx, cartItem ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cartItem.menuItem.name,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${formatRupiah(cartItem.menuItem.price)} × ${cartItem.quantity}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = MonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { onDecrement(cartItem.menuItem.id) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "Kurangi",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = cartItem.quantity.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = { onIncrement(cartItem.menuItem) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Tambah",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        if (idx < cartItems.lastIndex) {
                            HorizontalDivider(color = restoColors.cardBorder)
                        }
                    }
                }
            }

            // 3. Catatan Khusus Pesanan
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Catatan Khusus Dapur", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = orderNotes,
                    onValueChange = onNotesChange,
                    placeholder = { Text("Misalnya: tidak pedas, sambal dipisah, nasi setengah…") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_notes_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QuickNoteChips.forEach { preset ->
                        AssistChip(
                            onClick = {
                                val next = if (orderNotes.isBlank()) {
                                    preset
                                } else if (orderNotes.contains(preset, ignoreCase = true)) {
                                    orderNotes
                                } else {
                                    "$orderNotes, $preset"
                                }
                                onNotesChange(next)
                            },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // 4. Pembayaran Tunai Summary Card
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Pembayaran Tunai",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Bayar langsung di kasir atau saat hidangan tiba",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // 5. Total & Konfirmasi Pesanan CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Total Bayar (Tunai)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = formatRupiah(totalAmount),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = onConfirmOrder,
                enabled = cartItems.isNotEmpty() && !isBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_order_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Konfirmasi Pesanan • ${formatRupiah(totalAmount)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun OrderTypeOptionCard(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val restoColors = LocalRestoColors.current
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else restoColors.cardBorder
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun OrderConfirmationDialog(
    order: Order,
    onTrackOrder: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(40.dp)
            )
        },
        title = {
            Text(
                text = "Pesanan Terkirim ke Dapur!",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#${order.orderCode}",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                    OrderStatusPill(status = order.statusEnum)
                }
                OrderTypePill(orderType = order.orderTypeEnum, tableNumber = order.tableNumber)
                if (order.notes.isNotBlank()) {
                    Text(
                        text = "Catatan: ${order.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Pembayaran Tunai", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = formatRupiah(order.totalAmount),
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "Anda akan menerima notifikasi real-time saat dapur mulai memasak dan saat pesanan selesai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onTrackOrder) {
                Text("Pantau Status")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
