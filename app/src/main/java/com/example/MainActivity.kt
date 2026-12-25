package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccountStatus
import com.example.data.AdminRepository
import com.example.data.DeviceCompatHelper
import com.example.data.DiamondOrderStatus
import com.example.data.LocalNotificationHelper
import com.example.data.OWNER_EMAIL
import com.example.data.SohanRepository
import com.example.data.UiState
import com.example.ui.AdminViewModel
import com.example.ui.GuestShell
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LocalArtworkImage
import com.example.ui.screens.AccountStatusGateCard
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DiamondOrdersScreen
import com.example.ui.screens.DiamondStoreScreen
import com.example.ui.screens.ForceUpdateScreen
import com.example.ui.screens.MaintenanceScreen
import com.example.ui.screens.NotificationsSheet
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OptionalUpdateBanner
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StorePaymentsScreen
import com.example.ui.signOutUser
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SohanVirtualSpaceTheme
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SohanVirtualSpaceTheme {
                AppContent()
            }
        }
    }
}

internal enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    STORE(R.string.nav_store, Icons.Rounded.Diamond, Icons.Outlined.Diamond, "nav_store"),
    ORDERS(R.string.nav_orders, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_orders"),
    PAYMENTS(R.string.nav_payments, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_payments"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showSignIn by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                showSignIn = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        if (showSignIn) {
            BackHandler { showSignIn = false }
            AuthScreen(
                onAuthSuccess = {
                    showSignIn = false
                    currentUser = Firebase.auth.currentUser
                },
                onBack = { showSignIn = false }
            )
        } else {
            GuestShell(onRequestSignIn = { showSignIn = true })
        }
    } else {
        val isVerifiedOwner = user.email.equals(OWNER_EMAIL, ignoreCase = true) && user.isEmailVerified
        key(user.uid) {
            if (isVerifiedOwner) {
                AdminShell(
                    uid = user.uid,
                    email = user.email.orEmpty(),
                    onSignedOut = { currentUser = null }
                )
            } else {
                AuthenticatedShell(
                    uid = user.uid,
                    email = user.email.orEmpty(),
                    displayName = user.displayName.orEmpty(),
                    onSignedOut = { currentUser = null }
                )
            }
        }
    }
}

@Composable
private fun AdminShell(
    uid: String,
    email: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val adminViewModel: AdminViewModel = viewModel(
        key = "admin_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AdminViewModel(AdminRepository(db))
            }
        }
    )

    AdminPanelScreen(
        ownerEmail = email,
        viewModel = adminViewModel,
        onSignOut = {
            signOutUser(
                credentialManager = credentialManager,
                scope = scope,
                onComplete = onSignedOut
            )
        }
    )
}

@Composable
private fun AuthenticatedShell(
    uid: String,
    email: String,
    displayName: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val deviceInfo = DeviceCompatHelper.inspect(app)
                MainViewModel(
                    repository = SohanRepository(db),
                    currentUserId = uid,
                    userEmail = email,
                    userDisplayName = displayName,
                    deviceInfo = deviceInfo
                )
            }
        }
    )

    val userState by viewModel.userState.collectAsStateWithLifecycle()
    val plansState by viewModel.plansState.collectAsStateWithLifecycle()
    val methodsState by viewModel.paymentMethodsState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val diamondPackagesState by viewModel.diamondPackagesState.collectAsStateWithLifecycle()
    val diamondOrdersState by viewModel.diamondOrdersState.collectAsStateWithLifecycle()
    val bigoLookupResult by viewModel.bigoLookupResult.collectAsStateWithLifecycle()
    val isVerifyingBigo by viewModel.isVerifyingBigo.collectAsStateWithLifecycle()
    val deviceInfo by viewModel.deviceCompat.collectAsStateWithLifecycle()
    val heartbeatActive by viewModel.heartbeatActive.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by rememberSaveable { mutableStateOf(AppTab.STORE) }
    var showNotificationsSheet by rememberSaveable { mutableStateOf(false) }
    var readAnnouncementIds by remember(uid) {
        mutableStateOf(LocalNotificationHelper.getReadAnnouncementIds(context, uid))
    }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    if (activeTab != AppTab.STORE) {
        BackHandler { activeTab = AppTab.STORE }
    }

    val performSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            beforeSignOut = { viewModel.endActiveSessionBeforeSignOut() },
            onComplete = onSignedOut
        )
    }

    val settings = (settingsState as? UiState.Success)?.data
    if (settings != null) {
        if (settings.maintenanceMode) {
            MaintenanceScreen(settings = settings, onSignOut = performSignOut)
            return
        }
        if (BuildConfig.VERSION_CODE < settings.minAppVersionCode) {
            ForceUpdateScreen(settings = settings, currentVersion = BuildConfig.VERSION_NAME)
            return
        }
    }

    when (val state = userState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize().background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = ElectricViolet)
                    Text("Syncing your account...", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier.fillMaxSize().background(ObsidianBlack).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    icon = Icons.Rounded.Diamond,
                    title = "Connection Issue",
                    message = state.message
                )
            }
        }
        is UiState.Success -> {
            val userRecord = state.data
            if (userRecord == null) {
                Box(
                    modifier = Modifier.fillMaxSize().background(ObsidianBlack),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ElectricViolet)
                }
            } else if (!userRecord.profileComplete) {
                OnboardingScreen(
                    user = userRecord,
                    isBusy = isBusy,
                    onSubmit = { name, mobile -> viewModel.completeRegistration(name, mobile) },
                    onSignOut = performSignOut
                )
            } else {
                val plans = (plansState as? UiState.Success)?.data.orEmpty()
                val methods = (methodsState as? UiState.Success)?.data.orEmpty()
                val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
                val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
                val personalNotifications = (notificationsState as? UiState.Success)?.data.orEmpty()
                val diamondPackages = (diamondPackagesState as? UiState.Success)?.data.orEmpty()
                val diamondOrders = (diamondOrdersState as? UiState.Success)?.data.orEmpty()
                val isSuspended = userRecord.accountStatusEnum() == AccountStatus.SUSPENDED

                val unreadPersonalIds = personalNotifications.filter { !it.read }.map { it.id }
                val unreadAnnouncementIds = announcements.filter { it.id !in readAnnouncementIds }.map { it.id }
                val unreadCount = unreadPersonalIds.size + unreadAnnouncementIds.size

                // Deliver new unread notifications to Android tray when OS permission is enabled
                LaunchedEffect(personalNotifications, announcements) {
                    val delivered = LocalNotificationHelper.getDeliveredAlertIds(context, uid)
                    val newlyDelivered = mutableListOf<String>()

                    personalNotifications.filter { !it.read }.forEach { n ->
                        val alertKey = "p_${n.id}"
                        if (alertKey !in delivered) {
                            LocalNotificationHelper.showSystemNotification(context, alertKey, n.title, n.message)
                            newlyDelivered.add(alertKey)
                        }
                    }
                    announcements.forEach { a ->
                        val alertKey = "a_${a.id}"
                        if (alertKey !in delivered && a.id !in readAnnouncementIds) {
                            LocalNotificationHelper.showSystemNotification(context, alertKey, a.title, a.message)
                            newlyDelivered.add(alertKey)
                        }
                    }
                    if (newlyDelivered.isNotEmpty()) {
                        LocalNotificationHelper.markAlertDelivered(context, uid, newlyDelivered)
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(MidnightSurface, ObsidianBlack)))
                ) {
                    val useRail = maxWidth >= 680.dp

                    Scaffold(
                        containerColor = ObsidianBlack.copy(alpha = 0f),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MidnightSurface,
                                    tonalElevation = 8.dp
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { activeTab = tab },
                                            modifier = Modifier.testTag(tab.testTag),
                                            icon = {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(tab.labelRes)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = AzureGlow,
                                                selectedTextColor = TextPrimary,
                                                indicatorColor = ElectricViolet.copy(alpha = 0.28f),
                                                unselectedIconColor = TextSecondary,
                                                unselectedTextColor = TextSecondary
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MidnightSurface,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    AppTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { activeTab = tab },
                                            modifier = Modifier.testTag(tab.testTag),
                                            icon = {
                                                Icon(
                                                    if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(tab.labelRes)) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = AzureGlow,
                                                selectedTextColor = TextPrimary,
                                                indicatorColor = ElectricViolet.copy(alpha = 0.28f),
                                                unselectedIconColor = TextSecondary,
                                                unselectedTextColor = TextSecondary
                                            )
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .widthIn(max = 720.dp)
                            ) {
                                // Compact brand header
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    LocalArtworkImage(
                                        resId = R.drawable.img_launcher_icon_1798189404435,
                                        contentDescription = "Sohan Diamond Store",
                                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            settings?.appName ?: stringResource(R.string.brand_full_name),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                        Text(
                                            stringResource(tabTitleRes(activeTab)),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AzureGlow
                                        )
                                    }
                                    IconButton(
                                        onClick = { showNotificationsSheet = true },
                                        modifier = Modifier.testTag("notifications_bell_button")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (unreadCount > 0) {
                                                    Badge(
                                                        containerColor = ElectricViolet,
                                                        contentColor = TextPrimary
                                                    ) {
                                                        Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (unreadCount > 0) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                                                contentDescription = stringResource(R.string.notifications_title),
                                                tint = if (unreadCount > 0) AzureGlow else TextSecondary
                                            )
                                        }
                                    }
                                }

                                if (settings != null && BuildConfig.VERSION_CODE < settings.latestAppVersionCode) {
                                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                        OptionalUpdateBanner(settings)
                                    }
                                }

                                Crossfade(targetState = activeTab, label = "tab_transition") { tab ->
                                    when (tab) {
                                        AppTab.STORE -> {
                                            if (isSuspended) {
                                                AccountStatusGateCard(
                                                    user = userRecord,
                                                    supportContact = settings?.supportContact.orEmpty(),
                                                    onFeedback = viewModel::showMessage,
                                                    onOpenPlans = { activeTab = AppTab.PAYMENTS }
                                                )
                                            } else {
                                                DiamondStoreScreen(
                                                    user = userRecord,
                                                    packages = diamondPackages,
                                                    paymentMethods = methods,
                                                    announcements = announcements,
                                                    settings = settings,
                                                    bigoLookupResult = bigoLookupResult,
                                                    isVerifyingBigo = isVerifyingBigo,
                                                    isBusy = isBusy,
                                                    onVerifyBigoId = viewModel::verifyBigoId,
                                                    onClearBigoLookup = viewModel::clearBigoLookup,
                                                    onPlaceOrder = { pkg, bigoId, method, trx, sender, amt, submitNow, done ->
                                                        viewModel.createDiamondOrder(
                                                            user = userRecord,
                                                            pkg = pkg,
                                                            globalMarginBdt = settings?.globalMarginBdt ?: 0L,
                                                            bigoId = bigoId,
                                                            paymentMethod = method,
                                                            transactionId = trx,
                                                            senderNumber = sender,
                                                            paidAmountBdt = amt,
                                                            submitPaymentNow = submitNow,
                                                            onSuccess = {
                                                                done()
                                                                activeTab = AppTab.ORDERS
                                                            }
                                                        )
                                                    },
                                                    onFeedback = viewModel::showMessage
                                                )
                                            }
                                        }
                                        AppTab.ORDERS -> DiamondOrdersScreen(
                                            orders = diamondOrders,
                                            paymentMethods = methods,
                                            defaultMobile = userRecord.mobileNumber,
                                            isBusy = isBusy,
                                            onSubmitPaymentProof = { orderId, provider, trx, sender, amt, done ->
                                                viewModel.submitOrderPaymentProof(
                                                    orderId = orderId,
                                                    paymentMethod = provider,
                                                    transactionId = trx,
                                                    senderNumber = sender,
                                                    paidAmountBdt = amt,
                                                    onSuccess = done
                                                )
                                            },
                                            onFeedback = viewModel::showMessage
                                        )
                                        AppTab.PAYMENTS -> StorePaymentsScreen(
                                            paymentMethods = methods,
                                            diamondOrders = diamondOrders,
                                            legacyPayments = payments,
                                            settings = settings,
                                            onFeedback = viewModel::showMessage
                                        )
                                        AppTab.PROFILE -> ProfileScreen(
                                            user = userRecord,
                                            deviceInfo = deviceInfo,
                                            heartbeatActive = heartbeatActive,
                                            settings = settings,
                                            onSignOut = performSignOut,
                                            onFeedback = viewModel::showMessage,
                                            totalOrders = diamondOrders.size,
                                            completedOrders = diamondOrders.count { it.statusEnum() == DiamondOrderStatus.COMPLETED }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showNotificationsSheet) {
                        NotificationsSheet(
                            personalNotifications = personalNotifications,
                            announcements = announcements,
                            readAnnouncementIds = readAnnouncementIds,
                            onDismiss = { showNotificationsSheet = false },
                            onMarkPersonalRead = viewModel::markNotificationRead,
                            onMarkAnnouncementRead = { id ->
                                LocalNotificationHelper.markAnnouncementsRead(context, uid, listOf(id))
                                readAnnouncementIds = readAnnouncementIds + id
                            },
                            onMarkAllRead = {
                                viewModel.markAllNotificationsRead(unreadPersonalIds)
                                if (unreadAnnouncementIds.isNotEmpty()) {
                                    LocalNotificationHelper.markAnnouncementsRead(context, uid, unreadAnnouncementIds)
                                    readAnnouncementIds = readAnnouncementIds + unreadAnnouncementIds
                                }
                            },
                            onDeletePersonal = viewModel::deleteNotification,
                            onFeedback = viewModel::showMessage
                        )
                    }
                }
            }
        }
    }
}

internal fun tabTitleRes(tab: AppTab): Int = when (tab) {
    AppTab.STORE -> R.string.nav_store
    AppTab.ORDERS -> R.string.nav_orders
    AppTab.PAYMENTS -> R.string.nav_payments
    AppTab.PROFILE -> R.string.nav_profile
}
