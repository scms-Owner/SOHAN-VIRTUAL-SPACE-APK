package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.AppTab
import com.example.BuildConfig
import com.example.R
import com.example.data.Announcement
import com.example.data.AppSettings
import com.example.data.DiamondPackage
import com.example.data.PaymentMethod
import com.example.data.SohanRepository
import com.example.data.UserRecord
import com.example.tabTitleRes
import com.example.ui.components.DiamondTopUpNoticeCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalArtworkImage
import com.example.ui.screens.DiamondStoreScreen
import com.example.ui.screens.OptionalUpdateBanner
import com.example.ui.screens.StorePaymentsScreen
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@Composable
internal fun GuestShell(
    onRequestSignIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by rememberSaveable { mutableStateOf(AppTab.STORE) }

    val repository = remember(context) {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        SohanRepository(FirebaseFirestore.getInstance(databaseId))
    }

    val packages by produceState<List<DiamondPackage>>(initialValue = emptyList(), repository) {
        repository.observeDiamondPackages()
            .catch { /* Keep guest UI resilient if catalog is temporarily unreachable */ }
            .collect { value = it }
    }
    val paymentMethods by produceState<List<PaymentMethod>>(initialValue = emptyList(), repository) {
        repository.observePaymentMethods()
            .catch { }
            .collect { value = it }
    }
    val announcements by produceState<List<Announcement>>(initialValue = emptyList(), repository) {
        repository.observeAnnouncements()
            .catch { }
            .collect { value = it }
    }
    val settings by produceState<AppSettings?>(initialValue = null, repository) {
        repository.observeAppSettings()
            .catch { }
            .collect { value = it }
    }

    val showFeedback: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    if (activeTab != AppTab.STORE) {
        BackHandler { activeTab = AppTab.STORE }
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
                        Surface(
                            onClick = onRequestSignIn,
                            shape = RoundedCornerShape(14.dp),
                            color = ElectricViolet.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("header_sign_in_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = "Sign In",
                                    tint = AzureGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Sign In",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }

                    val currentSettings = settings
                    if (currentSettings != null && BuildConfig.VERSION_CODE < currentSettings.latestAppVersionCode) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            OptionalUpdateBanner(currentSettings)
                        }
                    }

                    Crossfade(targetState = activeTab, label = "guest_tab_transition") { tab ->
                        when (tab) {
                            AppTab.STORE -> DiamondStoreScreen(
                                user = UserRecord(),
                                packages = packages,
                                paymentMethods = paymentMethods,
                                announcements = announcements,
                                settings = currentSettings,
                                bigoLookupResult = null,
                                isVerifyingBigo = false,
                                isBusy = false,
                                onVerifyBigoId = { _, _ -> onRequestSignIn() },
                                onClearBigoLookup = {},
                                onPlaceOrder = { _, _, _, _, _, _, _, _ -> onRequestSignIn() },
                                onFeedback = showFeedback,
                                isGuest = true,
                                onRequireSignIn = onRequestSignIn
                            )
                            AppTab.ORDERS -> GuestSignInTab(
                                icon = Icons.Rounded.ReceiptLong,
                                title = "অর্ডার করতে সাইন-ইন করুন",
                                message = "ডায়মন্ড প্যাকেজ দেখা একদম ফ্রি। অর্ডার সাবমিট করতে ও অর্ডার হিস্টোরি দেখতে Google অ্যাকাউন্ট দিয়ে সাইন-ইন করুন। কোনো অ্যাডমিন অ্যাপ্রুভালের অপেক্ষা নেই।",
                                buttonTestTag = "guest_orders_sign_in_button",
                                onSignInClick = onRequestSignIn,
                                showHelpCard = false,
                                onFeedback = showFeedback
                            )
                            AppTab.PAYMENTS -> StorePaymentsScreen(
                                paymentMethods = paymentMethods,
                                diamondOrders = emptyList(),
                                legacyPayments = emptyList(),
                                settings = currentSettings,
                                onFeedback = showFeedback
                            )
                            AppTab.PROFILE -> GuestSignInTab(
                                icon = Icons.Rounded.Person,
                                title = "আপনার অ্যাকাউন্টে প্রবেশ করুন",
                                message = "Google দিয়ে সাইন-ইন করে আপনার অর্ডার ট্র্যাক করুন, নোটিফিকেশন পান এবং দ্রুত ডায়মন্ড টপ-আপ অর্ডার করুন।",
                                buttonTestTag = "guest_profile_sign_in_button",
                                onSignInClick = onRequestSignIn,
                                showHelpCard = true,
                                onFeedback = showFeedback
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuestSignInTab(
    icon: ImageVector,
    title: String,
    message: String,
    buttonTestTag: String,
    onSignInClick: () -> Unit,
    showHelpCard: Boolean,
    onFeedback: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            GlassCard(borderColor = ElectricViolet.copy(alpha = 0.45f)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(ElectricViolet.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = AzureGlow,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    GradientPrimaryButton(
                        text = "Sign In with Google to Order",
                        icon = Icons.Rounded.AccountCircle,
                        onClick = onSignInClick,
                        modifier = Modifier.testTag(buttonTestTag)
                    )
                    Text(
                        text = "কোনো মেম্বারশিপ ফি নেই • অ্যাকাউন্ট করলেই সাথে সাথে অর্ডার চালু হবে",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        if (showHelpCard) {
            item {
                DiamondTopUpNoticeCard(onFeedback = onFeedback, compact = true)
            }
        }
    }
}
