package com.example.data

import android.content.Context
import com.example.R
import com.example.util.generateOrderCode
import com.example.util.todayDateKey
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class RestoDeksRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    // --- SERVER-SIDE ADMIN VERIFICATION ---

    suspend fun verifyIsAdmin(
        uid: String,
        email: String?,
        emailVerified: Boolean
    ): Boolean {
        if (emailVerified && email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            return true
        }
        return try {
            val doc = db.collection("admins").document(uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            false
        }
    }

    // --- ADMIN STOREFRONT INITIALIZATION (ADMIN-ONLY) ---

    suspend fun ensureOfficialStoreAsAdmin(uid: String): Result<Store> {
        val path = "stores/$FLAGSHIP_STORE_ID"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val storeRef = db.collection("stores").document(FLAGSHIP_STORE_ID)
            val existing = storeRef.get().await()
                .toObject(Store::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (existing != null) {
                Result.success(existing)
            } else {
                val payload = mapOf(
                    "ownerId" to uid,
                    "name" to "RestoDeks Nusantara",
                    "tagline" to "Cita Rasa Autentik & Dapur Real-Time",
                    "open" to true,
                    "publicListing" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                storeRef.set(payload).await()
                Result.success(
                    Store(
                        id = FLAGSHIP_STORE_ID,
                        ownerId = uid,
                        name = "RestoDeks Nusantara",
                        tagline = "Cita Rasa Autentik & Dapur Real-Time",
                        open = true,
                        publicListing = true
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- CUSTOMER REGISTRATION & PROFILE ---

    suspend fun ensureCustomerProfile(
        uid: String,
        fallbackName: String,
        email: String,
        pendingRegistration: PendingRegistration?
    ): Result<UserProfile> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val resolvedName = (pendingRegistration?.fullName?.takeIf { it.isNotBlank() }
                ?: existing?.displayName?.takeIf { it.isNotBlank() }
                ?: fallbackName).trim().ifBlank { "Pelanggan RestoDeks" }.take(80)
            val resolvedPhone = (pendingRegistration?.phone?.trim()
                ?: existing?.phone.orEmpty()).take(32)
            val resolvedOrderType = (pendingRegistration?.defaultOrderType
                ?: existing?.defaultOrderTypeEnum
                ?: OrderType.DINE_IN)
            val cleanEmail = email.trim().take(160)

            if (existing == null) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to resolvedName,
                    "email" to cleanEmail.ifBlank { null },
                    "phone" to resolvedPhone,
                    "defaultOrderType" to resolvedOrderType.name,
                    "registered" to (pendingRegistration != null),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(payload).await()
                Result.success(
                    UserProfile(
                        id = uid,
                        userId = uid,
                        displayName = resolvedName,
                        email = cleanEmail,
                        phone = resolvedPhone,
                        defaultOrderType = resolvedOrderType.name,
                        registered = (pendingRegistration != null)
                    )
                )
            } else if (pendingRegistration != null) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to resolvedName,
                    "phone" to resolvedPhone,
                    "defaultOrderType" to resolvedOrderType.name,
                    "registered" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanEmail.isNotBlank()) updates["email"] = cleanEmail
                userRef.update(updates).await()
                Result.success(
                    existing.copy(
                        displayName = resolvedName,
                        phone = resolvedPhone,
                        defaultOrderType = resolvedOrderType.name,
                        registered = true
                    )
                )
            } else {
                Result.success(existing)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomerProfile(
        uid: String,
        displayName: String,
        phone: String,
        defaultOrderType: OrderType
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val cleanName = displayName.trim()
            require(cleanName.length in 1..80) { "Nama lengkap harus antara 1 sampai 80 karakter." }
            val cleanPhone = phone.trim().take(32)
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "phone" to cleanPhone,
                    "defaultOrderType" to defaultOrderType.name,
                    "registered" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleStoreOpen(open: Boolean): Result<Unit> {
        val path = "stores/$FLAGSHIP_STORE_ID"
        return try {
            requireUserId()
            db.collection("stores").document(FLAGSHIP_STORE_ID).update(
                mapOf(
                    "open" to open,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REAL-TIME STREAMS (1:1 ALIGNED WITH STRICT RBAC FIRESTORE.RULES) ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> logFlowErrorAndRethrow(error, activeUid, path) }
        )
    }

    fun observeOfficialStore(): Flow<Store?> = flow {
        val uid = requireUserId()
        val path = "stores"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicListing", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Store::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .firstOrNull { it.id == FLAGSHIP_STORE_ID }
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, path) }
        )
    }

    fun observeAdminMenuItems(): Flow<List<MenuItem>> = flow {
        val uid = requireUserId()
        val path = "menu_items"
        emitAll(
            db.collection(path)
                .whereEqualTo("storeId", FLAGSHIP_STORE_ID)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MenuItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, path) }
        )
    }

    fun observeCustomerMenuItems(): Flow<List<MenuItem>> = flow {
        val uid = requireUserId()
        val path = "menu_items"
        emitAll(
            db.collection(path)
                .whereEqualTo("storeId", FLAGSHIP_STORE_ID)
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MenuItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<MenuItem> { !it.available }.thenBy { it.category }.thenBy { it.name })
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, path) }
        )
    }

    fun observeAdminOrders(): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("storeId", FLAGSHIP_STORE_ID)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, path) }
        )
    }

    fun observeCustomerOrders(customerId: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("customerId", customerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, path) }
        )
    }

    fun observeNotifications(recipientId: String): Flow<List<OrderNotification>> = flow {
        val uid = requireUserId()
        val path = "notifications"
        emitAll(
            db.collection(path)
                .whereEqualTo("recipientId", recipientId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        OrderNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error -> logFlowErrorAndRethrow(error, uid, path) }
        )
    }

    private fun logFlowErrorAndRethrow(error: Throwable, uid: String, path: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- ADMIN-ONLY MENU MANAGEMENT CRUD ---

    suspend fun createMenuItem(
        name: String,
        description: String,
        category: MenuCategory,
        price: Long,
        available: Boolean,
        photoBase64: String?
    ): Result<Unit> {
        var docPath = "menu_items"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 1..80) { "Nama menu harus antara 1 sampai 80 karakter." }
            require(price in 100L..100_000_000L) { "Harga jual minimal Rp 100." }
            val cleanDesc = description.trim().take(300)
            val cleanPhoto = photoBase64?.takeIf { it.isNotBlank() && it.length <= 180_000 }

            val docRef = db.collection("menu_items").document()
            docPath = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "storeId" to FLAGSHIP_STORE_ID,
                "name" to cleanName,
                "description" to cleanDesc,
                "category" to category.name,
                "price" to price,
                "available" to available,
                "published" to true,
                "photoPreset" to category.presetKey,
                "photoBase64" to cleanPhoto,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMenuItem(
        itemId: String,
        name: String,
        description: String,
        category: MenuCategory,
        price: Long,
        available: Boolean,
        photoBase64: String?,
        removePhoto: Boolean = false
    ): Result<Unit> {
        val docPath = "menu_items/$itemId"
        return try {
            requireUserId()
            require(itemId.isNotBlank())
            val cleanName = name.trim()
            require(cleanName.length in 1..80) { "Nama menu harus antara 1 sampai 80 karakter." }
            require(price in 100L..100_000_000L) { "Harga jual minimal Rp 100." }
            val cleanDesc = description.trim().take(300)

            val updates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "description" to cleanDesc,
                "category" to category.name,
                "price" to price,
                "available" to available,
                "photoPreset" to category.presetKey,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (removePhoto) {
                updates["photoBase64"] = FieldValue.delete()
            } else if (!photoBase64.isNullOrBlank() && photoBase64.length <= 180_000) {
                updates["photoBase64"] = photoBase64
            }

            db.collection("menu_items").document(itemId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMenuAvailability(itemId: String, available: Boolean): Result<Unit> {
        val docPath = "menu_items/$itemId"
        return try {
            requireUserId()
            require(itemId.isNotBlank())
            db.collection("menu_items").document(itemId).update(
                mapOf(
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMenuItem(itemId: String): Result<Unit> {
        val docPath = "menu_items/$itemId"
        return try {
            requireUserId()
            require(itemId.isNotBlank())
            db.collection("menu_items").document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun loadStarterNusantaraMenu(): Result<Int> {
        return try {
            val uid = requireUserId()
            val presets = listOf(
                Triple("Nasi Goreng Kampung Spesial", MenuCategory.MAKANAN, 36000L) to "Nasi goreng bumbu terasi rumahan dengan telur mata sapi, sate ayam, dan kerupuk udang.",
                Triple("Ayam Bakar Madu Sambal Matah", MenuCategory.MAKANAN, 42000L) to "Ayam kampung bakar oles madu hutan disajikan dengan nasi hangat dan sambal matah segar.",
                Triple("Mie Tek-Tek Kuah Rempah", MenuCategory.MAKANAN, 32000L) to "Mie kuning dimasak kuah kaldu gurih, suwiran ayam, sawi hijau, dan bawang goreng.",
                Triple("Es Kopi Susu Gula Aren", MenuCategory.MINUMAN, 24000L) to "Espresso arabika Nusantara dipadukan susu segar dan sirup gula aren organik.",
                Triple("Es Teh Melati Leci Segar", MenuCategory.MINUMAN, 18000L) to "Seduhan teh melati wangi dengan buah leci utuh dan perasan jeruk nipis.",
                Triple("Pisang Goreng Keju Karamel", MenuCategory.CEMILAN, 22000L) to "Pisang kepok goreng renyah dengan parutan keju cheddar dan saus karamel gula merah.",
                Triple("Tahu Crispy Cabai Garam", MenuCategory.CEMILAN, 20000L) to "Potongan tahu sutra goreng garing ditumis bawang putih renyah dan cabai rawit.",
                Triple("Paket Komplit Nusantara", MenuCategory.PAKET, 54000L) to "Nasi Goreng Kampung Spesial + Es Teh Melati Leci + Tahu Crispy porsi personal."
            )
            val batch = db.batch()
            presets.forEach { (meta, desc) ->
                val docRef = db.collection("menu_items").document()
                batch.set(
                    docRef,
                    mapOf(
                        "ownerId" to uid,
                        "storeId" to FLAGSHIP_STORE_ID,
                        "name" to meta.first,
                        "description" to desc,
                        "category" to meta.second.name,
                        "price" to meta.third,
                        "available" to true,
                        "published" to true,
                        "photoPreset" to meta.second.presetKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(presets.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "menu_items")
            Result.failure(e)
        }
    }

    // --- ORDERS & REAL-TIME KITCHEN (ADMIN_INBOX) <-> CUSTOMER SYNC ---

    suspend fun placeOrder(
        storeOwnerId: String,
        customerName: String,
        customerPhone: String,
        orderType: OrderType,
        tableNumber: String,
        notes: String,
        cartItems: List<CartItem>
    ): Result<Order> {
        var docPath = "orders"
        return try {
            val uid = requireUserId()
            require(cartItems.isNotEmpty() && cartItems.size <= 50) {
                "Keranjang pesanan harus berisi 1 hingga 50 item."
            }
            val cleanCustomerName = customerName.trim().ifBlank { "Pelanggan" }.take(80)
            val cleanPhone = customerPhone.trim().take(32)
            val cleanTable = if (orderType == OrderType.DINE_IN) tableNumber.trim().take(24) else ""
            val cleanNotes = notes.trim().take(300)
            val orderCode = generateOrderCode()
            val dateKey = todayDateKey()
            val resolvedStoreOwner = storeOwnerId.ifBlank { ADMIN_INBOX_ID }

            val orderItems = cartItems.map { ci ->
                OrderItem(
                    menuItemId = ci.menuItem.id,
                    name = ci.menuItem.name.take(80),
                    price = ci.menuItem.price,
                    quantity = ci.quantity.toLong(),
                    subtotal = ci.subtotal,
                    itemNote = ci.itemNote.trim().take(160)
                )
            }
            val itemMaps = orderItems.map { item ->
                mapOf(
                    "menuItemId" to item.menuItemId,
                    "name" to item.name,
                    "price" to item.price,
                    "quantity" to item.quantity,
                    "subtotal" to item.subtotal,
                    "itemNote" to item.itemNote
                )
            }
            val totalItemCount = orderItems.sumOf { it.quantity }
            val totalAmount = orderItems.sumOf { it.subtotal }

            val orderRef = db.collection("orders").document()
            docPath = orderRef.path
            val orderPayload = mapOf(
                "orderCode" to orderCode,
                "storeId" to FLAGSHIP_STORE_ID,
                "storeOwnerId" to resolvedStoreOwner,
                "customerId" to uid,
                "customerName" to cleanCustomerName,
                "customerPhone" to cleanPhone,
                "orderType" to orderType.name,
                "tableNumber" to cleanTable,
                "notes" to cleanNotes,
                "paymentMethod" to "CASH",
                "paymentStatus" to PaymentStatus.UNPAID.name,
                "status" to OrderStatus.PENDING.name,
                "items" to itemMaps,
                "itemCount" to totalItemCount,
                "totalAmount" to totalAmount,
                "dateKey" to dateKey,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            orderRef.set(orderPayload).await()

            // Dispatch real-time kitchen notification to ADMIN_INBOX
            val locationSuffix = if (orderType == OrderType.DINE_IN && cleanTable.isNotBlank()) {
                "Dine-in ($cleanTable)"
            } else {
                orderType.label
            }
            createNotificationDocument(
                recipientId = ADMIN_INBOX_ID,
                senderId = uid,
                storeId = FLAGSHIP_STORE_ID,
                orderId = orderRef.id,
                orderCode = orderCode,
                title = "Pesanan Baru #$orderCode",
                message = "$cleanCustomerName memesan $totalItemCount item • $locationSuffix (Tunai)",
                eventType = NotificationEventType.NEW_ORDER
            )

            Result.success(
                Order(
                    id = orderRef.id,
                    orderCode = orderCode,
                    storeId = FLAGSHIP_STORE_ID,
                    storeOwnerId = resolvedStoreOwner,
                    customerId = uid,
                    customerName = cleanCustomerName,
                    customerPhone = cleanPhone,
                    orderType = orderType.name,
                    tableNumber = cleanTable,
                    notes = cleanNotes,
                    paymentMethod = "CASH",
                    paymentStatus = PaymentStatus.UNPAID.name,
                    status = OrderStatus.PENDING.name,
                    items = orderItems,
                    itemCount = totalItemCount,
                    totalAmount = totalAmount,
                    dateKey = dateKey
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun advanceOrderStatus(
        order: Order,
        nextStatus: OrderStatus,
        markCashPaid: Boolean = nextStatus == OrderStatus.COMPLETED
    ): Result<Unit> {
        val docPath = "orders/${order.id}"
        return try {
            val uid = requireUserId()
            require(order.id.isNotBlank())

            val updates = mutableMapOf<String, Any>(
                "status" to nextStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (markCashPaid) {
                updates["paymentStatus"] = PaymentStatus.PAID.name
            }
            db.collection("orders").document(order.id).update(updates).await()

            val (title, body, eventType) = when (nextStatus) {
                OrderStatus.PROCESSING -> Triple(
                    "Pesanan #${order.orderCode} Sedang Dimasak",
                    "Dapur sedang menyiapkan ${order.itemCount} item pesanan Anda.",
                    NotificationEventType.STATUS_PROCESSING
                )
                OrderStatus.COMPLETED -> Triple(
                    "Pesanan #${order.orderCode} Selesai!",
                    if (order.orderTypeEnum == OrderType.DINE_IN) {
                        "Hidangan Anda siap disajikan ke meja. Terima kasih!"
                    } else {
                        "Pesanan takeaway Anda siap diambil di konter kasir."
                    },
                    NotificationEventType.STATUS_COMPLETED
                )
                OrderStatus.CANCELLED -> Triple(
                    "Pesanan #${order.orderCode} Dibatalkan",
                    "Pesanan dibatalkan oleh pihak dapur.",
                    NotificationEventType.STATUS_CANCELLED
                )
                OrderStatus.PENDING -> Triple(
                    "Status Pesanan #${order.orderCode}",
                    "Pesanan menunggu konfirmasi dapur.",
                    NotificationEventType.NEW_ORDER
                )
            }
            createNotificationDocument(
                recipientId = order.customerId,
                senderId = uid,
                storeId = order.storeId,
                orderId = order.id,
                orderCode = order.orderCode,
                title = title,
                message = body,
                eventType = eventType
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelOrderByCustomer(order: Order): Result<Unit> {
        val docPath = "orders/${order.id}"
        return try {
            val uid = requireUserId()
            require(order.id.isNotBlank())
            db.collection("orders").document(order.id).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            createNotificationDocument(
                recipientId = ADMIN_INBOX_ID,
                senderId = uid,
                storeId = order.storeId,
                orderId = order.id,
                orderCode = order.orderCode,
                title = "Pesanan #${order.orderCode} Dibatalkan Pembeli",
                message = "${order.customerName} membatalkan pesanan sebelum dimasak.",
                eventType = NotificationEventType.STATUS_CANCELLED
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun createNotificationDocument(
        recipientId: String,
        senderId: String,
        storeId: String,
        orderId: String,
        orderCode: String,
        title: String,
        message: String,
        eventType: NotificationEventType
    ) {
        val notifRef = db.collection("notifications").document()
        try {
            notifRef.set(
                mapOf(
                    "recipientId" to recipientId,
                    "senderId" to senderId,
                    "storeId" to storeId,
                    "orderId" to orderId,
                    "orderCode" to orderCode.take(24),
                    "title" to title.take(100),
                    "message" to message.take(300),
                    "eventType" to eventType.name,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, notifRef.path)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val docPath = "notifications/$notificationId"
        return try {
            requireUserId()
            require(notificationId.isNotBlank())
            db.collection("notifications").document(notificationId).update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notifications: List<OrderNotification>): Result<Unit> {
        val unread = notifications.filter { !it.read && it.id.isNotBlank() }
        if (unread.isEmpty()) return Result.success(Unit)
        return try {
            requireUserId()
            val batch = db.batch()
            unread.take(40).forEach { notif ->
                batch.update(
                    db.collection("notifications").document(notif.id),
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }
    }
}
