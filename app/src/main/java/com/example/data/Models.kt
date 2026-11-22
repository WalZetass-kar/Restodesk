package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val FLAGSHIP_STORE_ID = "restodeks_main"
const val ADMIN_INBOX_ID = "ADMIN_INBOX"
const val BOOTSTRAPPED_ADMIN_EMAIL = "ihwalmaulana09@gmail.com"

enum class ViewMode(val label: String) {
    ADMIN("Admin & Dapur"),
    CUSTOMER("Pembeli");

    companion object {
        fun fromRaw(raw: String?): ViewMode =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class MenuCategory(val label: String, val presetKey: String) {
    MAKANAN("Makanan", "preset:makanan"),
    MINUMAN("Minuman", "preset:minuman"),
    CEMILAN("Cemilan", "preset:cemilan"),
    PAKET("Paket", "preset:paket");

    companion object {
        fun fromRaw(raw: String?): MenuCategory =
            entries.firstOrNull { it.name == raw } ?: MAKANAN
    }
}

enum class OrderType(val label: String) {
    DINE_IN("Makan di Tempat"),
    TAKEAWAY("Bawa Pulang");

    companion object {
        fun fromRaw(raw: String?): OrderType =
            entries.firstOrNull { it.name == raw } ?: DINE_IN
    }
}

enum class OrderStatus(val label: String) {
    PENDING("Menunggu"),
    PROCESSING("Diproses"),
    COMPLETED("Selesai"),
    CANCELLED("Dibatalkan");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PaymentStatus(val label: String) {
    UNPAID("Bayar Tunai"),
    PAID("Lunas Tunai");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: UNPAID
    }
}

enum class NotificationEventType {
    NEW_ORDER,
    STATUS_PROCESSING,
    STATUS_COMPLETED,
    STATUS_CANCELLED;

    companion object {
        fun fromRaw(raw: String?): NotificationEventType =
            entries.firstOrNull { it.name == raw } ?: NEW_ORDER
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PendingRegistration(
    val fullName: String,
    val phone: String,
    val defaultOrderType: OrderType
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val defaultOrderType: String = OrderType.DINE_IN.name,
    val registered: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val defaultOrderTypeEnum: OrderType get() = OrderType.fromRaw(defaultOrderType)
}

@Keep
@IgnoreExtraProperties
data class Store(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "RestoDeks Nusantara",
    val tagline: String = "Cita Rasa Autentik & Dapur Real-Time",
    val open: Boolean = true,
    val publicListing: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val storeId: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = MenuCategory.MAKANAN.name,
    val price: Long = 0L,
    val available: Boolean = true,
    val published: Boolean = true,
    val photoPreset: String = MenuCategory.MAKANAN.presetKey,
    val photoBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: MenuCategory get() = MenuCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val menuItemId: String = "",
    val name: String = "",
    val price: Long = 0L,
    val quantity: Long = 1L,
    val subtotal: Long = 0L,
    val itemNote: String = ""
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val orderCode: String = "",
    val storeId: String = "",
    val storeOwnerId: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val orderType: String = OrderType.DINE_IN.name,
    val tableNumber: String = "",
    val notes: String = "",
    val paymentMethod: String = "CASH",
    val paymentStatus: String = PaymentStatus.UNPAID.name,
    val status: String = OrderStatus.PENDING.name,
    val items: List<OrderItem> = emptyList(),
    val itemCount: Long = 0L,
    val totalAmount: Long = 0L,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val orderTypeEnum: OrderType get() = OrderType.fromRaw(orderType)
    val statusEnum: OrderStatus get() = OrderStatus.fromRaw(status)
    val paymentStatusEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
}

@Keep
@IgnoreExtraProperties
data class OrderNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val storeId: String = "",
    val orderId: String = "",
    val orderCode: String = "",
    val title: String = "",
    val message: String = "",
    val eventType: String = NotificationEventType.NEW_ORDER.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val eventTypeEnum: NotificationEventType get() = NotificationEventType.fromRaw(eventType)
}

data class CartItem(
    val menuItem: MenuItem,
    val quantity: Int = 1,
    val itemNote: String = ""
) {
    val subtotal: Long get() = menuItem.price * quantity
}

data class DailySalesPoint(
    val dateKey: String,
    val shortDayLabel: String,
    val fullDateLabel: String,
    val revenue: Long,
    val orderCount: Int,
    val dineInCount: Int,
    val takeawayCount: Int
)

data class TopMenuStat(
    val name: String,
    val quantitySold: Long,
    val revenue: Long
)

data class DashboardMetrics(
    val todaySales: Long = 0L,
    val totalRevenue: Long = 0L,
    val incomingOrdersCount: Int = 0,
    val processingOrdersCount: Int = 0,
    val completedOrdersCount: Int = 0,
    val todayOrderCount: Int = 0,
    val avgOrderValue: Long = 0L,
    val dineInCount: Int = 0,
    val takeawayCount: Int = 0,
    val dailySeries: List<DailySalesPoint> = emptyList(),
    val topMenus: List<TopMenuStat> = emptyList()
)
