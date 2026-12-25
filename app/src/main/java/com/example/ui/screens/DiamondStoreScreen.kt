package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Announcement
import com.example.data.AppSettings
import com.example.data.BigoLookupResult
import com.example.data.DiamondPackage
import com.example.data.PaymentMethod
import com.example.data.PaymentProvider
import com.example.data.UserRecord
import com.example.ui.components.AnnouncementBanner
import com.example.ui.components.DiamondTopUpNoticeCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalArtworkImage
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.BkashPink
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RocketPurple
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiamondStoreScreen(
    user: UserRecord,
    packages: List<DiamondPackage>,
    paymentMethods: List<PaymentMethod>,
    announcements: List<Announcement>,
    settings: AppSettings?,
    bigoLookupResult: BigoLookupResult?,
    isVerifyingBigo: Boolean,
    isBusy: Boolean,
    onVerifyBigoId: (String, String) -> Unit,
    onClearBigoLookup: () -> Unit,
    onPlaceOrder: (
        pkg: DiamondPackage,
        bigoId: String,
        paymentMethod: PaymentProvider,
        transactionId: String,
        senderNumber: String,
        paidAmountBdt: Long,
        submitPaymentNow: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onFeedback: (String) -> Unit,
    isGuest: Boolean = false,
    onRequireSignIn: () -> Unit = {}
) {
    val globalMarginBdt = settings?.globalMarginBdt ?: 0L
    var selectedPkg by remember { mutableStateOf<DiamondPackage?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner
        item(key = "store_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 8.2f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MidnightSurface)
            ) {
                LocalArtworkImage(
                    resId = R.drawable.diamond_store_hero_1798201280926,
                    contentDescription = "Sohan Diamond Store hero banner",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    ObsidianBlack.copy(alpha = 0.9f),
                                    ObsidianBlack.copy(alpha = 0.55f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill("Manual Verified Delivery", "ACTIVE")
                    Text(
                        text = stringResource(R.string.brand_full_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary
                    )
                    Text(
                        text = "BIGO LIVE Diamond Top-Up • bKash, Nagad & Rocket",
                        style = MaterialTheme.typography.bodySmall,
                        color = AzureGlow
                    )
                }
            }
        }

        // Pinned Bengali Diamond Top-Up Notice + WhatsApp 01410590555
        item(key = "diamond_topup_notice") {
            DiamondTopUpNoticeCard(onFeedback = onFeedback)
        }

        // Other active announcements
        val otherAnnouncements = announcements.filterNot { it.id == "notice_diamond_topup" }
        if (otherAnnouncements.isNotEmpty()) {
            items(otherAnnouncements.take(2), key = { it.id }) { ann ->
                AnnouncementBanner(ann)
            }
        }

        // Packages Section Header
        item(key = "packages_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "BIGO Diamond Packages",
                    subtitle = "Final selling prices in BDT • Manual delivery after verification",
                    icon = Icons.Rounded.Diamond
                )
                if (isGuest) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ElectricViolet.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.45f)),
                        onClick = onRequireSignIn,
                        modifier = Modifier.fillMaxWidth().testTag("guest_sign_in_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Sign in to order",
                                tint = AzureGlow,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "ফ্রি ব্রাউজিং • অর্ডার করতে Google দিয়ে সাইন-ইন করুন",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Sign In",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = AzureGlow
                            )
                        }
                    }
                }
            }
        }

        if (packages.isEmpty()) {
            item(key = "empty_packages") {
                EmptyStateCard(
                    icon = Icons.Rounded.Diamond,
                    title = "No Packages Available Yet",
                    message = "Diamond packages are managed by the store owner in the Admin Panel. You can also tap WhatsApp Live Chat above to order directly."
                )
            }
        } else {
            items(packages, key = { it.id }) { pkg ->
                DiamondPackageCard(
                    pkg = pkg,
                    finalPriceBdt = pkg.computedFinalPriceBdt(globalMarginBdt),
                    onBuyNow = {
                        if (isGuest) {
                            onRequireSignIn()
                        } else {
                            onClearBigoLookup()
                            selectedPkg = pkg
                        }
                    }
                )
            }
        }
    }

    val activePkg = selectedPkg
    if (activePkg != null && !isGuest) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                if (!isBusy) {
                    onClearBigoLookup()
                    selectedPkg = null
                }
            },
            sheetState = sheetState,
            containerColor = MidnightSurface,
            contentColor = TextPrimary
        ) {
            DiamondCheckoutSheetContent(
                pkg = activePkg,
                finalPriceBdt = activePkg.computedFinalPriceBdt(globalMarginBdt),
                defaultMobile = user.mobileNumber,
                paymentMethods = paymentMethods,
                bigoLookupResult = bigoLookupResult,
                isVerifyingBigo = isVerifyingBigo,
                isBusy = isBusy,
                onVerifyBigoId = onVerifyBigoId,
                onClearBigoLookup = onClearBigoLookup,
                onFeedback = onFeedback,
                onSubmit = { bigoId, provider, trxId, sender, amount, submitNow ->
                    onPlaceOrder(activePkg, bigoId, provider, trxId, sender, amount, submitNow) {
                        selectedPkg = null
                    }
                }
            )
        }
    }
}

@Composable
private fun DiamondPackageCard(
    pkg: DiamondPackage,
    finalPriceBdt: Long,
    onBuyNow: () -> Unit
) {
    GlassCard(borderColor = ElectricViolet.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(ElectricViolet.copy(alpha = 0.35f), AzureGlow.copy(alpha = 0.25f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Diamond,
                    contentDescription = "BIGO Diamonds",
                    tint = AzureGlow,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = pkg.name.ifBlank { "${pkg.diamondQuantity} Diamonds" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = "${pkg.diamondQuantity} Diamonds",
                    style = MaterialTheme.typography.bodySmall,
                    color = AzureGlow
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "৳$finalPriceBdt",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = StatusApproved
                )
                if (pkg.inStock) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ElectricViolet,
                        onClick = onBuyNow,
                        modifier = Modifier.testTag("buy_pkg_${pkg.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.ShoppingBag, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.buy_now),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                } else {
                    StatusPill("Out of Stock", "REJECTED")
                }
            }
        }
    }
}

@Composable
private fun DiamondCheckoutSheetContent(
    pkg: DiamondPackage,
    finalPriceBdt: Long,
    defaultMobile: String,
    paymentMethods: List<PaymentMethod>,
    bigoLookupResult: BigoLookupResult?,
    isVerifyingBigo: Boolean,
    isBusy: Boolean,
    onVerifyBigoId: (String, String) -> Unit,
    onClearBigoLookup: () -> Unit,
    onFeedback: (String) -> Unit,
    onSubmit: (
        bigoId: String,
        provider: PaymentProvider,
        trxId: String,
        sender: String,
        amount: Long,
        submitNow: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    var bigoId by remember { mutableStateOf("") }
    var selectedProvider by remember {
        mutableStateOf(paymentMethods.firstOrNull()?.providerEnum() ?: PaymentProvider.BKASH)
    }
    var submitPaymentNow by remember { mutableStateOf(true) }
    var senderNumber by remember { mutableStateOf(defaultMobile) }
    var transactionId by remember { mutableStateOf("") }
    var amountText by remember(finalPriceBdt) { mutableStateOf(finalPriceBdt.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    val activeMethod = paymentMethods.firstOrNull { it.providerEnum() == selectedProvider }
    val verifiedForCurrentId = bigoLookupResult?.let {
        it.verified && it.accountName.isNotBlank() && it.bigoId.equals(bigoId.trim(), ignoreCase = true)
    } == true

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Checkout — Diamond Top-Up", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)

        // Package Summary Snapshot
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ElectricViolet.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(pkg.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("${pkg.diamondQuantity} Diamonds • Manual Delivery", style = MaterialTheme.typography.bodySmall, color = AzureGlow)
                }
                Text("৳$finalPriceBdt", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = StatusApproved)
            }
        }

        // Step 1: BIGO ID Input & Verification
        Text("1. BIGO LIVE ID Verification", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = bigoId,
                onValueChange = {
                    bigoId = it.trim().take(48)
                    error = null
                    if (bigoLookupResult != null && !bigoLookupResult.bigoId.equals(bigoId, ignoreCase = true)) {
                        onClearBigoLookup()
                    }
                },
                label = { Text(stringResource(R.string.bigo_id_hint)) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("checkout_bigo_id_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = SubtleBorder
                )
            )
            OutlinedButton(
                onClick = { onVerifyBigoId(bigoId, pkg.vertexProductId) },
                enabled = !isVerifyingBigo && bigoId.trim().length >= 2,
                modifier = Modifier.height(52.dp).testTag("verify_bigo_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AzureGlow.copy(alpha = 0.7f))
            ) {
                if (isVerifyingBigo) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AzureGlow)
                } else {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = "Verify BIGO ID", tint = AzureGlow, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Verify", color = AzureGlow)
                }
            }
        }

        if (bigoLookupResult != null) {
            val isVerified = bigoLookupResult.verified
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isVerified) StatusApproved.copy(alpha = 0.14f) else StatusPendingBg.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, (if (isVerified) StatusApproved else StatusPending).copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (isVerified) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                        contentDescription = null,
                        tint = if (isVerified) StatusApproved else StatusPending,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (isVerified && bigoLookupResult.accountName.isNotBlank()) {
                            Text(
                                "Verified Name: ${bigoLookupResult.accountName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = StatusApproved
                            )
                        }
                        Text(
                            bigoLookupResult.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        if (!verifiedForCurrentId) {
            Text(
                "Ordering unlocks only after your BIGO ID is verified and your real profile nickname is returned by VertexBazaar API.",
                style = MaterialTheme.typography.bodySmall,
                color = StatusPending
            )
        }

        HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))

        // Step 2: Payment Method & TrxID
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("2. Submit Payment Now (TrxID)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("Turn off to save as Pending Payment and pay later", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            Switch(
                checked = submitPaymentNow,
                onCheckedChange = { submitPaymentNow = it; error = null },
                modifier = Modifier.testTag("submit_payment_now_switch")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentProvider.entries.forEach { provider ->
                val accent = when (provider) {
                    PaymentProvider.BKASH -> BkashPink
                    PaymentProvider.NAGAD -> NagadOrange
                    PaymentProvider.ROCKET -> RocketPurple
                }
                FilterChip(
                    selected = selectedProvider == provider,
                    onClick = { selectedProvider = provider; error = null },
                    label = { Text(provider.name, style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.weight(1f).testTag("order_method_${provider.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.25f),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (activeMethod != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ElectricViolet.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Send Money to (${activeMethod.accountType})", style = MaterialTheme.typography.labelSmall, color = AzureGlow)
                        Text(activeMethod.accountNumber, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                        if (activeMethod.instructions.isNotBlank()) {
                            Text(activeMethod.instructions, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(activeMethod.provider, activeMethod.accountNumber))
                        onFeedback("${activeMethod.provider} number copied: ${activeMethod.accountNumber}")
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy payment number", tint = TextPrimary)
                    }
                }
            }
        } else {
            Text(
                "${selectedProvider.displayName} number is not configured yet in the Admin Panel.",
                style = MaterialTheme.typography.bodySmall,
                color = StatusPending
            )
        }

        if (submitPaymentNow) {
            OutlinedTextField(
                value = senderNumber,
                onValueChange = { senderNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20); error = null },
                label = { Text("Sender Mobile Number") },
                placeholder = { Text("017XXXXXXXX") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("checkout_sender_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = SubtleBorder
                )
            )
            OutlinedTextField(
                value = transactionId,
                onValueChange = { transactionId = it.trim().take(64); error = null },
                label = { Text("Transaction ID (TrxID)") },
                placeholder = { Text("e.g. BL94X2K8QP") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("checkout_trx_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = SubtleBorder
                )
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(7); error = null },
                label = { Text("Paid Amount (BDT)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("checkout_amount_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricViolet,
                    unfocusedBorderColor = SubtleBorder
                )
            )
        }

        if (error != null) {
            Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        GradientPrimaryButton(
            text = if (submitPaymentNow) "Confirm Order & Submit TrxID" else "Place Order (Pay Later)",
            enabled = verifiedForCurrentId,
            loading = isBusy,
            icon = Icons.Rounded.ShoppingBag,
            onClick = {
                val cleanBigo = bigoId.trim()
                val parsedAmount = amountText.toLongOrNull() ?: 0L
                when {
                    cleanBigo.length < 2 -> error = "Enter your BIGO ID (at least 2 characters)."
                    !verifiedForCurrentId ->
                        error = "Verify your BIGO ID first so we can confirm your profile nickname."
                    submitPaymentNow && senderNumber.trim().length < 6 ->
                        error = "Enter a valid sender mobile number."
                    submitPaymentNow && transactionId.trim().length < 4 ->
                        error = "Enter a valid Transaction ID (at least 4 characters)."
                    submitPaymentNow && parsedAmount <= 0L ->
                        error = "Enter a valid paid amount."
                    else -> onSubmit(
                        cleanBigo,
                        selectedProvider,
                        if (submitPaymentNow) transactionId else "",
                        if (submitPaymentNow) senderNumber else "",
                        if (submitPaymentNow) parsedAmount else 0L,
                        submitPaymentNow
                    )
                }
            },
            modifier = Modifier.testTag("confirm_diamond_order_button")
        )
    }
}
