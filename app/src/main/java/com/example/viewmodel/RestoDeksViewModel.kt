package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ADMIN_INBOX_ID
import com.example.data.CartItem
import com.example.data.DailySalesPoint
import com.example.data.DashboardMetrics
import com.example.data.MenuCategory
import com.example.data.MenuItem
import com.example.data.Order
import com.example.data.OrderNotification
import com.example.data.OrderStatus
import com.example.data.OrderType
import com.example.data.PendingRegistration
import com.example.data.RestoDeksRepository
import com.example.data.Store
import com.example.data.TopMenuStat
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.ViewMode
import com.example.data.friendlyFirestoreMessage
import com.example.util.lastNDaysKeys
import com.example.util.todayDateKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RestoDeksViewModel(
    private val repository: RestoDeksRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String,
    val sessionRole: ViewMode,
    private val pendingRegistration: PendingRegistration? = null
) : ViewModel() {

    private val _isBootstrapping = MutableStateFlow(true)
    val isBootstrapping: StateFlow<Boolean> = _isBootstrapping.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _liveNotificationBanner = MutableStateFlow<OrderNotification?>(null)
    val liveNotificationBanner: StateFlow<OrderNotification?> = _liveNotificationBanner.asStateFlow()

    // Cart state (Customer role only)
    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _orderType = MutableStateFlow(pendingRegistration?.defaultOrderType ?: OrderType.DINE_IN)
    val orderType: StateFlow<OrderType> = _orderType.asStateFlow()

    private val _tableNumber = MutableStateFlow("Meja 01")
    val tableNumber: StateFlow<String> = _tableNumber.asStateFlow()

    private val _orderNotes = MutableStateFlow("")
    val orderNotes: StateFlow<String> = _orderNotes.asStateFlow()

    private val _confirmedOrder = MutableStateFlow<Order?>(null)
    val confirmedOrder: StateFlow<Order?> = _confirmedOrder.asStateFlow()

    private var seenNotificationIds = mutableSetOf<String>()
    private var initialNotifLoaded = false

    val officialStoreState: StateFlow<UiState<Store?>> =
        repository.observeOfficialStore()
            .asUiState("Gagal memuat status restoran")

    val userProfileState: StateFlow<UserProfile?> = if (sessionRole == ViewMode.CUSTOMER) {
        repository.observeUserProfile(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Gagal memuat profil pembeli", firestoreError ?: error)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )
    } else {
        MutableStateFlow<UserProfile?>(null).asStateFlow()
    }

    val adminMenuState: StateFlow<UiState<List<MenuItem>>> = if (sessionRole == ViewMode.ADMIN) {
        repository.observeAdminMenuItems()
            .asUiState("Gagal memuat katalog menu")
    } else {
        MutableStateFlow<UiState<List<MenuItem>>>(UiState.Success(emptyList())).asStateFlow()
    }

    val customerMenuState: StateFlow<UiState<List<MenuItem>>> = if (sessionRole == ViewMode.CUSTOMER) {
        repository.observeCustomerMenuItems()
            .asUiState("Gagal memuat menu restoran")
    } else {
        MutableStateFlow<UiState<List<MenuItem>>>(UiState.Success(emptyList())).asStateFlow()
    }

    val adminOrdersState: StateFlow<UiState<List<Order>>> = if (sessionRole == ViewMode.ADMIN) {
        repository.observeAdminOrders()
            .asUiState("Gagal memuat antrean pesanan dapur")
    } else {
        MutableStateFlow<UiState<List<Order>>>(UiState.Success(emptyList())).asStateFlow()
    }

    val customerOrdersState: StateFlow<UiState<List<Order>>> = if (sessionRole == ViewMode.CUSTOMER) {
        repository.observeCustomerOrders(currentUserId)
            .asUiState("Gagal memuat riwayat pesanan")
    } else {
        MutableStateFlow<UiState<List<Order>>>(UiState.Success(emptyList())).asStateFlow()
    }

    val notificationsState: StateFlow<UiState<List<OrderNotification>>> =
        repository.observeNotifications(
            recipientId = if (sessionRole == ViewMode.ADMIN) ADMIN_INBOX_ID else currentUserId
        ).asUiState("Gagal memuat notifikasi real-time")

    val dashboardMetrics: StateFlow<DashboardMetrics> = adminOrdersState
        .map { state ->
            when (state) {
                is UiState.Success -> computeDashboardMetrics(state.data)
                else -> DashboardMetrics()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DashboardMetrics()
        )

    init {
        bootstrapSession()
        watchIncomingNotifications()
    }

    private fun bootstrapSession() {
        viewModelScope.launch {
            _isBootstrapping.value = true
            if (sessionRole == ViewMode.ADMIN) {
                val result = repository.ensureOfficialStoreAsAdmin(currentUserId)
                result.onFailure { err ->
                    _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal menyiapkan toko RestoDeks.")
                }
            } else {
                val result = repository.ensureCustomerProfile(
                    uid = currentUserId,
                    fallbackName = currentUserName,
                    email = currentUserEmail,
                    pendingRegistration = pendingRegistration
                )
                result.onSuccess { profile ->
                    _orderType.value = profile.defaultOrderTypeEnum
                    if (pendingRegistration != null) {
                        _snackbarMessage.value = "Selamat datang, ${profile.displayName}! Akun pembeli berhasil terdaftar."
                    }
                }.onFailure { err ->
                    _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal menyiapkan profil pembeli.")
                }
            }
            _isBootstrapping.value = false
        }
    }

    private fun watchIncomingNotifications() {
        viewModelScope.launch {
            notificationsState.collect { state ->
                if (state is UiState.Success) {
                    val items = state.data
                    if (!initialNotifLoaded) {
                        seenNotificationIds.addAll(items.map { it.id })
                        initialNotifLoaded = true
                    } else {
                        val newestUnread = items.firstOrNull { !it.read && it.id !in seenNotificationIds }
                        items.forEach { seenNotificationIds.add(it.id) }
                        if (newestUnread != null) {
                            _liveNotificationBanner.value = newestUnread
                        }
                    }
                }
            }
        }
    }

    // --- ADMIN-ONLY STORE & MENU ACTIONS ---

    fun toggleOwnStoreOpen(open: Boolean) {
        if (sessionRole != ViewMode.ADMIN) return
        viewModelScope.launch {
            val result = repository.toggleStoreOpen(open)
            result.onSuccess {
                _snackbarMessage.value = if (open) "Toko dibuka untuk pesanan baru" else "Toko ditutup sementara"
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal mengubah status toko")
            }
        }
    }

    fun saveMenuItem(
        editingId: String?,
        name: String,
        description: String,
        category: MenuCategory,
        price: Long,
        available: Boolean,
        photoBase64: String?,
        removePhoto: Boolean,
        onComplete: () -> Unit
    ) {
        if (sessionRole != ViewMode.ADMIN) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (editingId == null) {
                repository.createMenuItem(
                    name = name,
                    description = description,
                    category = category,
                    price = price,
                    available = available,
                    photoBase64 = photoBase64
                )
            } else {
                repository.updateMenuItem(
                    itemId = editingId,
                    name = name,
                    description = description,
                    category = category,
                    price = price,
                    available = available,
                    photoBase64 = photoBase64,
                    removePhoto = removePhoto
                )
            }
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = if (editingId == null) {
                    "Menu \"$name\" berhasil ditambahkan"
                } else {
                    "Menu \"$name\" berhasil diperbarui"
                }
                onComplete()
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal menyimpan menu")
            }
        }
    }

    fun toggleMenuAvailability(item: MenuItem) {
        if (sessionRole != ViewMode.ADMIN) return
        val next = !item.available
        viewModelScope.launch {
            val result = repository.toggleMenuAvailability(item.id, next)
            result.onSuccess {
                _snackbarMessage.value = if (next) {
                    "${item.name} ditandai Tersedia"
                } else {
                    "${item.name} ditandai Habis"
                }
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal memperbarui ketersediaan menu")
            }
        }
    }

    fun deleteMenuItem(item: MenuItem) {
        if (sessionRole != ViewMode.ADMIN) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteMenuItem(item.id)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Menu \"${item.name}\" telah dihapus"
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal menghapus menu")
            }
        }
    }

    fun loadStarterMenu() {
        if (sessionRole != ViewMode.ADMIN) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.loadStarterNusantaraMenu()
            _isBusy.value = false
            result.onSuccess { count ->
                _snackbarMessage.value = "$count menu Nusantara berhasil dimuat ke katalog"
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal memuat katalog bawaan")
            }
        }
    }

    // --- ADMIN-ONLY KITCHEN ORDER ACTIONS ---

    fun advanceOrderStatus(order: Order, nextStatus: OrderStatus) {
        if (sessionRole != ViewMode.ADMIN) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.advanceOrderStatus(
                order = order,
                nextStatus = nextStatus,
                markCashPaid = nextStatus == OrderStatus.COMPLETED
            )
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = when (nextStatus) {
                    OrderStatus.PROCESSING -> "Pesanan #${order.orderCode} mulai diproses dapur"
                    OrderStatus.COMPLETED -> "Pesanan #${order.orderCode} selesai & pembayaran tunai dicatat"
                    OrderStatus.CANCELLED -> "Pesanan #${order.orderCode} dibatalkan"
                    OrderStatus.PENDING -> "Status #${order.orderCode} diperbarui"
                }
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal memperbarui status pesanan")
            }
        }
    }

    // --- CUSTOMER-ONLY PROFILE, CART & ORDERING ACTIONS ---

    fun updateCustomerProfile(
        displayName: String,
        phone: String,
        defaultOrderType: OrderType,
        onComplete: () -> Unit
    ) {
        if (sessionRole != ViewMode.CUSTOMER) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateCustomerProfile(
                uid = currentUserId,
                displayName = displayName,
                phone = phone,
                defaultOrderType = defaultOrderType
            )
            _isBusy.value = false
            result.onSuccess {
                _orderType.value = defaultOrderType
                _snackbarMessage.value = "Profil pembeli berhasil diperbarui"
                onComplete()
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal memperbarui profil")
            }
        }
    }

    fun addToCart(menuItem: MenuItem) {
        if (sessionRole != ViewMode.CUSTOMER) return
        if (!menuItem.available) {
            _snackbarMessage.value = "${menuItem.name} sedang habis"
            return
        }
        _cartItems.update { list ->
            val index = list.indexOfFirst { it.menuItem.id == menuItem.id }
            if (index >= 0) {
                list.mapIndexed { i, ci ->
                    if (i == index) ci.copy(quantity = (ci.quantity + 1).coerceAtMost(99)) else ci
                }
            } else {
                list + CartItem(menuItem = menuItem, quantity = 1)
            }
        }
    }

    fun decrementFromCart(menuItemId: String) {
        if (sessionRole != ViewMode.CUSTOMER) return
        _cartItems.update { list ->
            list.mapNotNull { ci ->
                if (ci.menuItem.id == menuItemId) {
                    if (ci.quantity > 1) ci.copy(quantity = ci.quantity - 1) else null
                } else {
                    ci
                }
            }
        }
    }

    fun setOrderType(type: OrderType) {
        _orderType.value = type
    }

    fun setTableNumber(value: String) {
        _tableNumber.value = value.take(24)
    }

    fun setOrderNotes(value: String) {
        _orderNotes.value = value.take(300)
    }

    fun clearCart() {
        _cartItems.value = emptyList()
        _orderNotes.value = ""
    }

    fun reorderFromHistory(order: Order, availableCatalog: List<MenuItem>) {
        if (sessionRole != ViewMode.CUSTOMER) return
        val byId = availableCatalog.associateBy { it.id }
        val restored = order.items.mapNotNull { line ->
            val liveItem = byId[line.menuItemId]
            if (liveItem != null && liveItem.available) {
                CartItem(
                    menuItem = liveItem,
                    quantity = line.quantity.toInt().coerceIn(1, 99),
                    itemNote = line.itemNote
                )
            } else {
                null
            }
        }
        if (restored.isEmpty()) {
            _snackbarMessage.value = "Menu pada pesanan tersebut saat ini tidak tersedia"
        } else {
            _cartItems.value = restored
            _orderType.value = order.orderTypeEnum
            if (order.tableNumber.isNotBlank()) _tableNumber.value = order.tableNumber
            _orderNotes.value = order.notes
            _snackbarMessage.value = "${restored.size} item dimuat ulang ke keranjang"
        }
    }

    fun submitCustomerOrder(onSuccess: () -> Unit) {
        if (sessionRole != ViewMode.CUSTOMER) return
        val items = _cartItems.value
        if (items.isEmpty()) {
            _snackbarMessage.value = "Keranjang pesanan masih kosong"
            return
        }
        val officialStore = (officialStoreState.value as? UiState.Success)?.data
        if (officialStore != null && !officialStore.open) {
            _snackbarMessage.value = "Maaf, ${officialStore.name} sedang tutup sementara."
            return
        }

        val profile = userProfileState.value
        val resolvedName = profile?.displayName?.takeIf { it.isNotBlank() } ?: currentUserName
        val resolvedPhone = profile?.phone.orEmpty()

        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.placeOrder(
                storeOwnerId = officialStore?.ownerId.orEmpty(),
                customerName = resolvedName,
                customerPhone = resolvedPhone,
                orderType = _orderType.value,
                tableNumber = _tableNumber.value,
                notes = _orderNotes.value,
                cartItems = items
            )
            _isBusy.value = false
            result.onSuccess { createdOrder ->
                _confirmedOrder.value = createdOrder
                _cartItems.value = emptyList()
                _orderNotes.value = ""
                onSuccess()
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal mengirim pesanan")
            }
        }
    }

    fun cancelOrderByCustomer(order: Order) {
        if (sessionRole != ViewMode.CUSTOMER) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.cancelOrderByCustomer(order)
            _isBusy.value = false
            result.onSuccess {
                _snackbarMessage.value = "Pesanan #${order.orderCode} berhasil dibatalkan"
            }.onFailure { err ->
                _snackbarMessage.value = friendlyFirestoreMessage(err, "Gagal membatalkan pesanan")
            }
        }
    }

    // --- NOTIFICATIONS & UI DISMISSALS ---

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val current = (notificationsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            repository.markAllNotificationsRead(current)
        }
    }

    fun dismissLiveBanner() {
        _liveNotificationBanner.value = null
    }

    fun dismissConfirmedOrder() {
        _confirmedOrder.value = null
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    // --- TWO-TIER FLOW ERROR UNWRAPPING ---

    private fun <T> Flow<T>.asUiState(fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(friendlyFirestoreMessage(rootError, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private fun computeDashboardMetrics(orders: List<Order>): DashboardMetrics {
        val today = todayDateKey()
        val nonCancelled = orders.filter { it.statusEnum != OrderStatus.CANCELLED }
        val todayOrders = nonCancelled.filter { it.dateKey == today }

        val todaySales = todayOrders.sumOf { it.totalAmount }
        val totalRevenue = nonCancelled.sumOf { it.totalAmount }
        val incomingCount = orders.count { it.statusEnum == OrderStatus.PENDING }
        val processingCount = orders.count { it.statusEnum == OrderStatus.PROCESSING }
        val completedCount = orders.count { it.statusEnum == OrderStatus.COMPLETED }
        val avgOrderValue = if (nonCancelled.isNotEmpty()) totalRevenue / nonCancelled.size else 0L
        val dineInCount = nonCancelled.count { it.orderTypeEnum == OrderType.DINE_IN }
        val takeawayCount = nonCancelled.count { it.orderTypeEnum == OrderType.TAKEAWAY }

        val ordersByDay = nonCancelled.groupBy { it.dateKey }
        val dailySeries = lastNDaysKeys(7).map { (key, shortLabel, fullLabel) ->
            val dayOrders = ordersByDay[key].orEmpty()
            DailySalesPoint(
                dateKey = key,
                shortDayLabel = shortLabel,
                fullDateLabel = fullLabel,
                revenue = dayOrders.sumOf { it.totalAmount },
                orderCount = dayOrders.size,
                dineInCount = dayOrders.count { it.orderTypeEnum == OrderType.DINE_IN },
                takeawayCount = dayOrders.count { it.orderTypeEnum == OrderType.TAKEAWAY }
            )
        }

        val itemTotals = mutableMapOf<String, Pair<Long, Long>>()
        nonCancelled.forEach { order ->
            order.items.forEach { line ->
                val prev = itemTotals[line.name] ?: (0L to 0L)
                itemTotals[line.name] = (prev.first + line.quantity) to (prev.second + line.subtotal)
            }
        }
        val topMenus = itemTotals.entries
            .map { (name, stats) -> TopMenuStat(name, stats.first, stats.second) }
            .sortedByDescending { it.quantitySold }
            .take(5)

        return DashboardMetrics(
            todaySales = todaySales,
            totalRevenue = totalRevenue,
            incomingOrdersCount = incomingCount,
            processingOrdersCount = processingCount,
            completedOrdersCount = completedCount,
            todayOrderCount = todayOrders.size,
            avgOrderValue = avgOrderValue,
            dineInCount = dineInCount,
            takeawayCount = takeawayCount,
            dailySeries = dailySeries,
            topMenus = topMenus
        )
    }

    private companion object {
        const val TAG = "RestoDeksVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
