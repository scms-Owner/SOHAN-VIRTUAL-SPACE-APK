package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AccountStatus
import com.example.data.AppSettings
import com.example.data.DiamondOrder
import com.example.data.DiamondOrderStatus
import com.example.data.LoginSessionRecord
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.UiState
import com.example.data.UserRecord
import com.example.ui.AdminViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.InfoRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

private enum class AdminTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    OVERVIEW("Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "admin_nav_overview"),
    USERS("Users", Icons.Rounded.Group, Icons.Outlined.Group, "admin_nav_users"),
    ORDERS("Orders", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "admin_nav_orders"),
    LIVE("Live", Icons.Rounded.MonitorHeart, Icons.Outlined.MonitorHeart, "admin_nav_live"),
    MANAGE("Manage", Icons.Rounded.Tune, Icons.Outlined.Tune, "admin_nav_manage")
}

@Composable
fun AdminPanelScreen(
    ownerEmail: String,
    viewModel: AdminViewModel,
    onSignOut: () -> Unit
) {
    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val plansState by viewModel.plansState.collectAsStateWithLifecycle()
    val methodsState by viewModel.methodsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val diamondPackagesState by viewModel.diamondPackagesState.collectAsStateWithLifecycle()
    val diamondOrdersState by viewModel.diamondOrdersState.collectAsStateWithLifecycle()
    val isSyncingPrices by viewModel.isSyncingPrices.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val plans = (plansState as? UiState.Success)?.data.orEmpty()
    val methods = (methodsState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val settings = (settingsState as? UiState.Success)?.data
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val diamondPackages = (diamondPackagesState as? UiState.Success)?.data.orEmpty()
    val diamondOrders = (diamondOrdersState as? UiState.Success)?.data.orEmpty()

    var activeTab by rememberSaveable { mutableStateOf(AdminTab.OVERVIEW) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    if (activeTab != AdminTab.OVERVIEW) {
        BackHandler { activeTab = AdminTab.OVERVIEW }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = MidnightSurface, tonalElevation = 8.dp) {
                AdminTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { activeTab = tab },
                        modifier = Modifier.testTag(tab.testTag),
                        icon = {
                            Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label)
                        },
                        label = { Text(tab.label) },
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(MidnightSurface, ObsidianBlack)))
                .padding(innerPadding)
        ) {
            // Admin Header Bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElectricViolet.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = "Admin", tint = AzureGlow, modifier = Modifier.size(22.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("DIAMOND STORE ADMIN", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(ownerEmail, style = MaterialTheme.typography.labelSmall, color = AzureGlow)
                }
                IconButton(onClick = onSignOut, modifier = Modifier.testTag("admin_sign_out_button")) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign Out", tint = StatusRejected)
                }
            }

            Crossfade(targetState = activeTab, label = "admin_tab_transition") { tab ->
                when (tab) {
                    AdminTab.OVERVIEW -> AdminOverviewTab(
                        users = users,
                        diamondOrders = diamondOrders,
                        settings = settings,
                        heartbeatWindow = settings?.heartbeatWindowSeconds ?: 120L,
                        hasPackages = diamondPackages.isNotEmpty(),
                        isBusy = isBusy,
                        isSyncingPrices = isSyncingPrices,
                        onInitDefaults = viewModel::initializeDefaults,
                        onSyncPrices = viewModel::syncBotxPrices,
                        onMarkProcessing = { ord ->
                            viewModel.updateDiamondOrderStatus(ord.id, DiamondOrderStatus.PROCESSING, "Payment verified. Delivering manually.", "")
                        },
                        onCompleteOrder = { ord ->
                            viewModel.updateDiamondOrderStatus(ord.id, DiamondOrderStatus.COMPLETED, "Diamonds delivered to BIGO ID ${ord.bigoId}.", "")
                        },
                        onOpenOrders = { activeTab = AdminTab.ORDERS }
                    )
                    AdminTab.USERS -> AdminUsersTab(users = users, payments = payments, viewModel = viewModel)
                    AdminTab.ORDERS -> AdminOrdersTab(
                        orders = diamondOrders,
                        legacyPayments = payments,
                        isBusy = isBusy,
                        viewModel = viewModel
                    )
                    AdminTab.LIVE -> AdminLiveTab(
                        users = users,
                        sessions = sessions,
                        windowSeconds = settings?.heartbeatWindowSeconds ?: 120L
                    )
                    AdminTab.MANAGE -> AdminManageTab(
                        viewModel = viewModel,
                        users = users,
                        diamondPackages = diamondPackages,
                        plans = plans,
                        methods = methods,
                        announcements = announcements,
                        settings = settings,
                        logs = logs,
                        isBusy = isBusy,
                        isSyncingPrices = isSyncingPrices
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    users: List<UserRecord>,
    diamondOrders: List<DiamondOrder>,
    settings: AppSettings?,
    heartbeatWindow: Long,
    hasPackages: Boolean,
    isBusy: Boolean,
    isSyncingPrices: Boolean,
    onInitDefaults: () -> Unit,
    onSyncPrices: () -> Unit,
    onMarkProcessing: (DiamondOrder) -> Unit,
    onCompleteOrder: (DiamondOrder) -> Unit,
    onOpenOrders: () -> Unit
) {
    val onlineUsers = users.count { AdminViewModel.isUserOnline(it, heartbeatWindow) }
    val submittedOrders = diamondOrders.filter { it.statusEnum() == DiamondOrderStatus.PAYMENT_SUBMITTED }
    val processingOrders = diamondOrders.filter { it.statusEnum() == DiamondOrderStatus.PROCESSING }
    val completedOrders = diamondOrders.filter { it.statusEnum() == DiamondOrderStatus.COMPLETED }
    val totalRevenue = completedOrders.sumOf { it.finalPriceBdt }
    val totalMargin = completedOrders.sumOf { it.marginBdt }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!hasPackages || settings == null) {
            item {
                GlassCard(borderColor = ElectricViolet.copy(alpha = 0.65f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Store Setup", "Initialize default bKash/Nagad/Rocket, notices & settings", Icons.Rounded.RocketLaunch)
                        GradientPrimaryButton(
                            text = "Initialize Store Defaults",
                            loading = isBusy,
                            onClick = onInitDefaults,
                            modifier = Modifier.testTag("admin_init_defaults_button")
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiMiniCard("Total Orders", diamondOrders.size.toString(), TextPrimary, Modifier.weight(1f))
                KpiMiniCard("Pending Pay", submittedOrders.size.toString(), StatusPending, Modifier.weight(1f))
                KpiMiniCard("Processing", processingOrders.size.toString(), AzureGlow, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiMiniCard("Completed", completedOrders.size.toString(), StatusApproved, Modifier.weight(1f))
                KpiMiniCard("Sales", "৳$totalRevenue", StatusApproved, Modifier.weight(1f))
                KpiMiniCard("Margin", "৳$totalMargin", AzureGlow, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiMiniCard("Total Users", users.size.toString(), TextPrimary, Modifier.weight(1f))
                KpiMiniCard("Online Now", onlineUsers.toString(), StatusApproved, Modifier.weight(1f))
                KpiMiniCard("Global +৳", "${settings?.globalMarginBdt ?: 0L}", ElectricViolet, Modifier.weight(1f))
            }
        }

        // VertexBazaar Price Sync Status Card
        item {
            GlassCard(borderColor = AzureGlow.copy(alpha = 0.45f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader("VertexBazaar Price Sync", "Customer 'price' field only", Icons.Rounded.Diamond)
                        StatusPill(
                            if (settings?.botxApiConfigured == true) "CONNECTED" else "SETUP PENDING",
                            if (settings?.botxApiConfigured == true) "ACTIVE" else "WARNING"
                        )
                    }
                    InfoRow("Last Sync", settings?.botxLastSyncAt?.toDate()?.let { dateFmt.format(it) } ?: "Never")
                    Text(
                        settings?.botxLastSyncStatus ?: "Set VERTEXBAZAAR_API_KEY in Secret Manager & deploy Cloud Functions",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = onSyncPrices,
                        enabled = !isSyncingPrices,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_overview_sync_botx_button"),
                        border = BorderStroke(1.dp, AzureGlow.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = AzureGlow, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSyncingPrices) "Syncing..." else "Sync Prices from VertexBazaar", color = AzureGlow)
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionHeader("Orders Awaiting Verification", "${submittedOrders.size} payment submitted", Icons.Rounded.ReceiptLong)
                TextButton(onClick = onOpenOrders) { Text("See All") }
            }
        }

        if (submittedOrders.isEmpty()) {
            item {
                EmptyStateCard(Icons.Rounded.ReceiptLong, "All Caught Up", "No submitted diamond orders awaiting verification right now.")
            }
        } else {
            items(submittedOrders.take(5), key = { it.id }) { ord ->
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${ord.packageName} • ${ord.bigoId}", style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                            Text("৳${ord.finalPriceBdt}", style = MaterialTheme.typography.titleSmall, color = StatusApproved)
                        }
                        Text("${ord.userName.ifBlank { ord.userEmail }} • ${ord.paymentMethod} • TrxID: ${ord.transactionId}", style = MaterialTheme.typography.labelSmall, color = AzureGlow)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onMarkProcessing(ord) },
                                border = BorderStroke(1.dp, AzureGlow),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Process", color = AzureGlow) }
                            Button(
                                onClick = { onCompleteOrder(ord) },
                                colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Complete") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiMiniCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall, color = valueColor)
    }
}

@Composable
private fun AdminUsersTab(users: List<UserRecord>, payments: List<PaymentRecord>, viewModel: AdminViewModel) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var selectedUser by remember { mutableStateOf<UserRecord?>(null) }

    val filtered = users.filter { u ->
        (filter == "ALL" || u.status == filter) &&
            (search.isBlank() || "${u.fullName} ${u.email} ${u.mobileNumber}".contains(search, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search name, Gmail, or mobile...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("ALL", "PENDING", "PAYMENT_PENDING", "APPROVED", "SUSPENDED", "REJECTED", "EXPIRED")) { st ->
                    FilterChip(selected = filter == st, onClick = { filter = st }, label = { Text(st) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.Group, "No Matching Users", "Try changing your search or status filter.") }
        } else {
            items(filtered, key = { it.id }) { u ->
                GlassCard(onClick = { selectedUser = u }) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(u.fullName.ifBlank { "Member" }, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                            StatusPill(u.status, u.status)
                        }
                        Text(u.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        if (u.mobileNumber.isNotBlank()) Text("Mobile: ${u.mobileNumber}", style = MaterialTheme.typography.bodySmall, color = AzureGlow)
                        Text("Plan: ${u.activePlanName.ifBlank { "None" }}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }
        }
    }

    selectedUser?.let { u ->
        val uid = u.uid.ifBlank { u.id }
        val userPays = payments.filter { it.userId == uid }
        AlertDialog(
            onDismissRequest = { selectedUser = null },
            containerColor = MidnightSurface,
            title = { Text(u.fullName.ifBlank { u.email }, color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow("Gmail", u.email)
                    InfoRow("Mobile", u.mobileNumber.ifBlank { "—" })
                    InfoRow("Status", u.status)
                    InfoRow("Plan", u.activePlanName.ifBlank { "None" })
                    InfoRow("Device", u.lastDeviceModel.ifBlank { "—" })
                    InfoRow("Payments", "${userPays.size} total")
                    HorizontalDivider(color = SubtleBorder)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { viewModel.setUserStatus(uid, AccountStatus.APPROVED, ""); selectedUser = null }) { Text("Approve", color = StatusApproved) }
                        TextButton(onClick = { viewModel.setUserStatus(uid, AccountStatus.SUSPENDED, "Suspended by owner"); selectedUser = null }) { Text("Suspend", color = StatusPending) }
                        TextButton(onClick = { viewModel.setUserStatus(uid, AccountStatus.REJECTED, "Rejected by owner"); selectedUser = null }) { Text("Reject", color = StatusRejected) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = { viewModel.extendUser(u, 30L); selectedUser = null }) { Text("+30 Days") }
                        TextButton(onClick = { viewModel.extendUser(u, 90L); selectedUser = null }) { Text("+90 Days") }
                        TextButton(onClick = { viewModel.deleteUser(uid) { selectedUser = null } }) { Text("Delete", color = StatusRejected) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedUser = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun AdminPaymentsTab(payments: List<PaymentRecord>, users: List<UserRecord>, viewModel: AdminViewModel) {
    var filter by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    var rejecting by remember { mutableStateOf<PaymentRecord?>(null) }
    var rejectReason by remember { mutableStateOf("Transaction ID not found / amount mismatch") }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val filtered = payments.filter { p ->
        (filter == "ALL" || p.status == filter) &&
            (search.isBlank() || "${p.transactionId} ${p.senderNumber} ${p.userEmail} ${p.userName}".contains(search, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search TrxID, sender, email...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("ALL", "PENDING", "APPROVED", "REJECTED")) { st ->
                    FilterChip(selected = filter == st, onClick = { filter = st }, label = { Text(st) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.Payments, "No Payments", "No payment requests match this filter.") }
        } else {
            items(filtered, key = { it.id }) { p ->
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(p.userName.ifBlank { p.userEmail }, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            StatusPill(p.status, p.status)
                        }
                        InfoRow("Plan", "${p.planName} (${p.durationDays}d)")
                        InfoRow("Method", "${p.method} • ${p.senderNumber}")
                        InfoRow("TrxID", p.transactionId, AzureGlow)
                        InfoRow("Amount", "৳${p.amountBdt}", StatusApproved)
                        InfoRow("Time", p.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "—")
                        if (p.adminNote.isNotBlank()) InfoRow("Note", p.adminNote, TextSecondary)
                        if (p.statusEnum() == PaymentStatus.PENDING) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                Button(
                                    onClick = { viewModel.approvePayment(p, users.find { it.id == p.userId || it.uid == p.userId }, "Verified via mobile banking") },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Approve")
                                }
                                OutlinedButton(
                                    onClick = { rejecting = p },
                                    border = BorderStroke(1.dp, StatusRejected),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = StatusRejected, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reject", color = StatusRejected)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    rejecting?.let { p ->
        AlertDialog(
            onDismissRequest = { rejecting = null },
            containerColor = MidnightSurface,
            title = { Text("Reject Payment", color = TextPrimary) },
            text = {
                OutlinedTextField(rejectReason, { rejectReason = it }, label = { Text("Reason shown to user") })
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rejectPayment(p, users.find { it.id == p.userId || it.uid == p.userId }, rejectReason)
                    rejecting = null
                }) { Text("Reject", color = StatusRejected) }
            },
            dismissButton = { TextButton(onClick = { rejecting = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminLiveTab(users: List<UserRecord>, sessions: List<LoginSessionRecord>, windowSeconds: Long) {
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault()) }
    val onlineCount = users.count { AdminViewModel.isUserOnline(it, windowSeconds) }
    val activeSessions = sessions.filter { s ->
        s.active && (s.lastHeartbeatAt?.toDate()?.time ?: 0L) >= System.currentTimeMillis() - windowSeconds * 1000L
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                KpiMiniCard("Online", onlineCount.toString(), StatusApproved, Modifier.weight(1f))
                KpiMiniCard("Offline", (users.size - onlineCount).coerceAtLeast(0).toString(), StatusRejected, Modifier.weight(1f))
                KpiMiniCard("Sessions", activeSessions.size.toString(), AzureGlow, Modifier.weight(1f))
            }
        }
        item {
            Text("Online window: heartbeat within last ${windowSeconds}s", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
        items(users.sortedByDescending { it.lastHeartbeatAt?.toDate()?.time ?: 0L }, key = { it.id }) { u ->
            val online = AdminViewModel.isUserOnline(u, windowSeconds)
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(u.fullName.ifBlank { u.email }, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        StatusPill(if (online) "ONLINE" else "OFFLINE", if (online) "ONLINE" else "OFFLINE")
                    }
                    InfoRow("Device", u.lastDeviceModel.ifBlank { "—" })
                    InfoRow("App Version", u.lastAppVersion.ifBlank { "—" })
                    InfoRow("Last Heartbeat", u.lastHeartbeatAt?.toDate()?.let { dateFmt.format(it) } ?: "—")
                    InfoRow("Subscription", u.subscriptionStatus)
                }
            }
        }
    }
}
