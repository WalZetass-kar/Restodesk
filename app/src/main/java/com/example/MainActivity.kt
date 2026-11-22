package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.SoupKitchen
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.PendingRegistration
import com.example.data.RestoDeksRepository
import com.example.data.UiState
import com.example.data.ViewMode
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.AdminMenuScreen
import com.example.ui.admin.AdminOrdersScreen
import com.example.ui.components.CustomerProfileDialog
import com.example.ui.components.LiveNotificationBanner
import com.example.ui.components.NotificationCenterSheet
import com.example.ui.components.TopRoleHeader
import com.example.ui.customer.CartCheckoutSheet
import com.example.ui.customer.CustomerMenuScreen
import com.example.ui.customer.CustomerOrdersScreen
import com.example.ui.customer.OrderConfirmationDialog
import com.example.ui.theme.RestoDeksTheme
import com.example.util.LocalNotificationHelper
import com.example.viewmodel.RestoDeksViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LocalNotificationHelper.ensureChannel(this)
        setContent {
            RestoDeksTheme {
                AppContent()
            }
        }
    }
}

private enum class AdminTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    DASHBOARD("Dasbor", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_admin_dashboard"),
    KITCHEN("Dapur", Icons.Rounded.SoupKitchen, Icons.Outlined.SoupKitchen, "nav_admin_kitchen"),
    MENU("Menu", Icons.Rounded.RestaurantMenu, Icons.Outlined.RestaurantMenu, "nav_admin_menu")
}

private enum class CustomerTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    ORDER("Pesan", Icons.Rounded.RestaurantMenu, Icons.Outlined.RestaurantMenu, "nav_customer_menu"),
    ORDERS("Pesanan", Icons.AutoMirrored.Rounded.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_customer_orders")
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var activeSessionRole by remember { mutableStateOf<ViewMode?>(null) }
    var pendingRegistration by remember { mutableStateOf<PendingRegistration?>(null) }
    var isVerifyingAccount by remember { mutableStateOf(false) }
    var authGateError by remember { mutableStateOf<String?>(null) }
    var isRestoringColdSession by remember { mutableStateOf(Firebase.auth.currentUser != null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            currentUser = user
            if (user == null) {
                activeSessionRole = null
                pendingRegistration = null
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Resolve persisted session cleanly on cold launch without racing interactive login
    LaunchedEffect(Unit) {
        val persistedUser = Firebase.auth.currentUser
        if (persistedUser != null && activeSessionRole == null) {
            isRestoringColdSession = true
            val repo = RestoDeksRepository(context)
            val isAdmin = repo.verifyIsAdmin(
                uid = persistedUser.uid,
                email = persistedUser.email,
                emailVerified = persistedUser.isEmailVerified
            )
            activeSessionRole = if (isAdmin) ViewMode.ADMIN else ViewMode.CUSTOMER
            isRestoringColdSession = false
        } else {
            isRestoringColdSession = false
        }
    }

    val user = currentUser
    val resolvedRole = activeSessionRole

    when {
        isRestoringColdSession -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Memuat RestoDeks…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        user == null || resolvedRole == null -> {
            AuthScreen(
                externalError = authGateError,
                isVerifyingAccount = isVerifyingAccount,
                onClearExternalError = { authGateError = null },
                onAuthenticated = { registration ->
                    val signedIn = Firebase.auth.currentUser
                    if (signedIn == null) {
                        authGateError = "Autentikasi belum selesai. Silakan coba lagi."
                        return@AuthScreen
                    }
                    isVerifyingAccount = true
                    authGateError = null
                    scope.launch {
                        val repo = RestoDeksRepository(context)
                        val isAdmin = repo.verifyIsAdmin(
                            uid = signedIn.uid,
                            email = signedIn.email,
                            emailVerified = signedIn.isEmailVerified
                        )
                        isVerifyingAccount = false
                        currentUser = signedIn
                        if (isAdmin && registration == null) {
                            pendingRegistration = null
                            activeSessionRole = ViewMode.ADMIN
                        } else {
                            pendingRegistration = registration
                            activeSessionRole = ViewMode.CUSTOMER
                        }
                    }
                }
            )
        }

        else -> {
            val uid = user.uid
            val displayName = user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Pengguna RestoDeks"
            val email = user.email.orEmpty()

            key(uid, resolvedRole) {
                RestoDeksAuthenticatedShell(
                    currentUserId = uid,
                    currentUserName = displayName,
                    currentUserEmail = email,
                    sessionRole = resolvedRole,
                    pendingRegistration = pendingRegistration,
                    onSignedOut = {
                        currentUser = null
                        activeSessionRole = null
                        pendingRegistration = null
                        authGateError = null
                    }
                )
            }
        }
    }
}

@Composable
private fun RestoDeksAuthenticatedShell(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String,
    sessionRole: ViewMode,
    pendingRegistration: PendingRegistration?,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RestoDeksViewModel = viewModel(
        key = "${currentUserId}_${sessionRole.name}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RestoDeksViewModel(
                    repository = RestoDeksRepository(db),
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    currentUserEmail = currentUserEmail,
                    sessionRole = sessionRole,
                    pendingRegistration = pendingRegistration
                )
            }
        }
    )

    // Request Android 13+ POST_NOTIFICATIONS runtime permission gracefully
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Granted or denied; in-app live banner always works */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val officialStoreState by viewModel.officialStoreState.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfileState.collectAsStateWithLifecycle()
    val adminMenuState by viewModel.adminMenuState.collectAsStateWithLifecycle()
    val customerMenuState by viewModel.customerMenuState.collectAsStateWithLifecycle()
    val adminOrdersState by viewModel.adminOrdersState.collectAsStateWithLifecycle()
    val customerOrdersState by viewModel.customerOrdersState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val orderType by viewModel.orderType.collectAsStateWithLifecycle()
    val tableNumber by viewModel.tableNumber.collectAsStateWithLifecycle()
    val orderNotes by viewModel.orderNotes.collectAsStateWithLifecycle()
    val confirmedOrder by viewModel.confirmedOrder.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val liveBanner by viewModel.liveNotificationBanner.collectAsStateWithLifecycle()

    var adminTab by remember { mutableStateOf(AdminTab.DASHBOARD) }
    var customerTab by remember { mutableStateOf(CustomerTab.ORDER) }
    var notificationsSheetOpen by remember { mutableStateOf(false) }
    var cartSheetOpen by remember { mutableStateOf(false) }
    var profileDialogOpen by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Fire system notification + auto-dismiss in-app banner on new real-time notification
    LaunchedEffect(liveBanner?.id) {
        liveBanner?.let { notif ->
            LocalNotificationHelper.showRealtimeNotification(
                context = context,
                notificationId = notif.id.hashCode(),
                title = notif.title,
                body = notif.message
            )
            delay(5000L)
            viewModel.dismissLiveBanner()
        }
    }

    // BackHandler on secondary tabs returns cleanly to the primary tab of the active role
    BackHandler(
        enabled = (sessionRole == ViewMode.ADMIN && adminTab != AdminTab.DASHBOARD) ||
            (sessionRole == ViewMode.CUSTOMER && customerTab != CustomerTab.ORDER)
    ) {
        if (sessionRole == ViewMode.ADMIN) adminTab = AdminTab.DASHBOARD
        else customerTab = CustomerTab.ORDER
    }

    val officialStore = (officialStoreState as? UiState.Success)?.data
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val unreadCount = remember(notifications) { notifications.count { !it.read } }
    val pendingKitchenCount = metrics.incomingOrdersCount
    val resolvedDisplayName = if (sessionRole == ViewMode.CUSTOMER) {
        userProfile?.displayName?.takeIf { it.isNotBlank() } ?: currentUserName
    } else {
        currentUserName
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopRoleHeader(
                    role = sessionRole,
                    userName = resolvedDisplayName,
                    userEmail = currentUserEmail,
                    unreadCount = unreadCount,
                    onOpenNotifications = { notificationsSheetOpen = true },
                    onEditCustomerProfile = if (sessionRole == ViewMode.CUSTOMER) {
                        { profileDialogOpen = true }
                    } else null,
                    onSignOut = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = onSignedOut
                        )
                    }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        if (sessionRole == ViewMode.ADMIN) {
                            AdminTab.entries.forEach { tab ->
                                val selected = adminTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { adminTab = tab },
                                    icon = {
                                        if (tab == AdminTab.KITCHEN && pendingKitchenCount > 0) {
                                            BadgedBox(badge = { Badge { Text(pendingKitchenCount.toString()) } }) {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            }
                                        } else {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        } else {
                            CustomerTab.entries.forEach { tab ->
                                val selected = customerTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { customerTab = tab },
                                    icon = {
                                        Icon(
                                            if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            if (sessionRole == ViewMode.ADMIN) {
                                AdminTab.entries.forEach { tab ->
                                    val selected = adminTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { adminTab = tab },
                                        icon = {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            } else {
                                CustomerTab.entries.forEach { tab ->
                                    val selected = customerTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { customerTab = tab },
                                        icon = {
                                            Icon(
                                                if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        if (sessionRole == ViewMode.ADMIN) {
                            when (adminTab) {
                                AdminTab.DASHBOARD -> AdminDashboardScreen(
                                    ordersState = adminOrdersState,
                                    metrics = metrics,
                                    ownStore = officialStore,
                                    onToggleStoreOpen = { viewModel.toggleOwnStoreOpen(it) },
                                    onOpenKitchenQueue = { adminTab = AdminTab.KITCHEN },
                                    onOpenMenuManager = { adminTab = AdminTab.MENU }
                                )
                                AdminTab.KITCHEN -> AdminOrdersScreen(
                                    ordersState = adminOrdersState,
                                    isBusy = isBusy,
                                    onAdvanceStatus = { order, next -> viewModel.advanceOrderStatus(order, next) }
                                )
                                AdminTab.MENU -> AdminMenuScreen(
                                    menuState = adminMenuState,
                                    isBusy = isBusy,
                                    onSaveMenu = { id, name, desc, cat, price, avail, photo, remove, done ->
                                        viewModel.saveMenuItem(id, name, desc, cat, price, avail, photo, remove, done)
                                    },
                                    onToggleAvailability = { viewModel.toggleMenuAvailability(it) },
                                    onDeleteMenu = { viewModel.deleteMenuItem(it) },
                                    onLoadStarterMenu = { viewModel.loadStarterMenu() }
                                )
                            }
                        } else {
                            when (customerTab) {
                                CustomerTab.ORDER -> CustomerMenuScreen(
                                    store = officialStore,
                                    menuState = customerMenuState,
                                    cartItems = cartItems,
                                    onAddToCart = { viewModel.addToCart(it) },
                                    onDecrementCart = { viewModel.decrementFromCart(it) },
                                    onOpenCart = { cartSheetOpen = true }
                                )
                                CustomerTab.ORDERS -> CustomerOrdersScreen(
                                    ordersState = customerOrdersState,
                                    isBusy = isBusy,
                                    onCancelOrder = { viewModel.cancelOrderByCustomer(it) },
                                    onReorder = { order ->
                                        val catalog = (customerMenuState as? UiState.Success)?.data.orEmpty()
                                        viewModel.reorderFromHistory(order, catalog)
                                        customerTab = CustomerTab.ORDER
                                        cartSheetOpen = true
                                    },
                                    onBrowseMenu = { customerTab = CustomerTab.ORDER }
                                )
                            }
                        }
                    }
                }

                // Live Real-Time Notification Floating Banner (strictly stays within active role)
                LiveNotificationBanner(
                    notification = liveBanner,
                    onTap = { notif ->
                        viewModel.markNotificationRead(notif.id)
                        viewModel.dismissLiveBanner()
                        if (sessionRole == ViewMode.ADMIN) {
                            adminTab = AdminTab.KITCHEN
                        } else {
                            customerTab = CustomerTab.ORDERS
                        }
                    },
                    onDismiss = { viewModel.dismissLiveBanner() },
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }

    if (notificationsSheetOpen) {
        NotificationCenterSheet(
            notifications = notifications,
            onMarkRead = { viewModel.markNotificationRead(it) },
            onMarkAllRead = { viewModel.markAllNotificationsRead() },
            onDismiss = { notificationsSheetOpen = false }
        )
    }

    if (sessionRole == ViewMode.CUSTOMER && profileDialogOpen) {
        CustomerProfileDialog(
            profile = userProfile,
            fallbackName = currentUserName,
            isBusy = isBusy,
            onSave = { name, phone, defaultType ->
                viewModel.updateCustomerProfile(name, phone, defaultType) {
                    profileDialogOpen = false
                }
            },
            onDismiss = { profileDialogOpen = false }
        )
    }

    if (sessionRole == ViewMode.CUSTOMER && cartSheetOpen) {
        CartCheckoutSheet(
            cartItems = cartItems,
            orderType = orderType,
            tableNumber = tableNumber,
            orderNotes = orderNotes,
            isBusy = isBusy,
            onSelectOrderType = { viewModel.setOrderType(it) },
            onTableNumberChange = { viewModel.setTableNumber(it) },
            onNotesChange = { viewModel.setOrderNotes(it) },
            onIncrement = { viewModel.addToCart(it) },
            onDecrement = { viewModel.decrementFromCart(it) },
            onClearCart = {
                viewModel.clearCart()
                cartSheetOpen = false
            },
            onConfirmOrder = {
                viewModel.submitCustomerOrder {
                    cartSheetOpen = false
                }
            },
            onDismiss = { cartSheetOpen = false }
        )
    }

    if (sessionRole == ViewMode.CUSTOMER) {
        confirmedOrder?.let { order ->
            OrderConfirmationDialog(
                order = order,
                onTrackOrder = {
                    viewModel.dismissConfirmedOrder()
                    customerTab = CustomerTab.ORDERS
                },
                onDismiss = { viewModel.dismissConfirmedOrder() }
            )
        }
    }
}
