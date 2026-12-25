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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.PaymentMethod
import com.example.data.PaymentProvider
import com.example.data.PaymentRecord
import com.example.data.SubscriptionPlan
import com.example.data.UserRecord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.InfoRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.BkashPink
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.RocketPurple
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansScreen(
    user: UserRecord,
    plans: List<SubscriptionPlan>,
    paymentMethods: List<PaymentMethod>,
    settings: AppSettings?,
    isBusy: Boolean,
    onSubmitPayment: (SubscriptionPlan, PaymentProvider, String, String, Long, () -> Unit) -> Unit,
    onCopyMessage: (String) -> Unit
) {
    var selectedPlanForPayment by remember { mutableStateOf<SubscriptionPlan?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Subscription Plans",
                subtitle = "Pay manually via bKash, Nagad, or Rocket and submit TrxID",
                icon = Icons.Rounded.CreditCard
            )
        }

        if (paymentMethods.isNotEmpty()) {
            item {
                PaymentNumbersCard(
                    paymentMethods = paymentMethods,
                    instructions = settings?.paymentInstructions.orEmpty(),
                    onCopyMessage = onCopyMessage
                )
            }
        }

        if (plans.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.CreditCard,
                    title = "No Plans Published Yet",
                    message = "Subscription plans are configured in the Admin Web Control Panel. Once published, they will appear here automatically."
                )
            }
        } else {
            items(plans, key = { it.id }) { plan ->
                PlanCard(
                    plan = plan,
                    isActivePlan = user.activePlanId == plan.id && user.subscriptionStatus.equals("ACTIVE", ignoreCase = true),
                    onSelect = { selectedPlanForPayment = plan }
                )
            }
        }
    }

    val activePlan = selectedPlanForPayment
    if (activePlan != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!isBusy) selectedPlanForPayment = null },
            sheetState = sheetState,
            containerColor = MidnightSurface,
            contentColor = TextPrimary
        ) {
            ManualPaymentSheetContent(
                plan = activePlan,
                paymentMethods = paymentMethods,
                defaultMobile = user.mobileNumber,
                isBusy = isBusy,
                onCopyMessage = onCopyMessage,
                onSubmit = { provider, trxId, sender, amount ->
                    onSubmitPayment(activePlan, provider, trxId, sender, amount) {
                        selectedPlanForPayment = null
                    }
                }
            )
        }
    }
}

@Composable
private fun PaymentNumbersCard(
    paymentMethods: List<PaymentMethod>,
    instructions: String,
    onCopyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    GlassCard(borderColor = ElectricViolet.copy(alpha = 0.4f)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Send Money Numbers", "Tap copy to save number", Icons.Rounded.AccountBalanceWallet)
            paymentMethods.forEach { method ->
                val accent = when (method.providerEnum()) {
                    PaymentProvider.BKASH -> BkashPink
                    PaymentProvider.NAGAD -> NagadOrange
                    PaymentProvider.ROCKET -> RocketPurple
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${method.label.ifBlank { method.providerEnum().displayName }} (${method.accountType})",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                            Text(
                                method.accountNumber,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            if (method.instructions.isNotBlank()) {
                                Text(method.instructions, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText(method.provider, method.accountNumber))
                                onCopyMessage("${method.provider} number copied: ${method.accountNumber}")
                            },
                            modifier = Modifier.testTag("copy_${method.provider.lowercase()}_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ${method.provider} number", tint = TextPrimary)
                        }
                    }
                }
            }
            if (instructions.isNotBlank()) {
                Text(instructions, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun PlanCard(
    plan: SubscriptionPlan,
    isActivePlan: Boolean,
    onSelect: () -> Unit
) {
    GlassCard(
        borderColor = if (isActivePlan) StatusApproved.copy(alpha = 0.7f) else ElectricViolet.copy(alpha = 0.4f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(plan.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text("${plan.durationDays} days full access", style = MaterialTheme.typography.bodySmall, color = AzureGlow)
                }
                if (isActivePlan) {
                    StatusPill("Current", "ACTIVE")
                }
            }

            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "৳${plan.priceBdt}",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary
                )
                Text(
                    text = plan.currency,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            if (plan.description.isNotBlank()) {
                Text(plan.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            if (plan.features.isNotEmpty()) {
                HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    plan.features.forEach { feature ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusApproved, modifier = Modifier.size(16.dp))
                            Text(feature, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            GradientPrimaryButton(
                text = if (isActivePlan) "Renew This Plan" else "Select & Pay",
                icon = Icons.Rounded.ReceiptLong,
                onClick = onSelect,
                modifier = Modifier.testTag("select_plan_${plan.id}")
            )
        }
    }
}

@Composable
private fun ManualPaymentSheetContent(
    plan: SubscriptionPlan,
    paymentMethods: List<PaymentMethod>,
    defaultMobile: String,
    isBusy: Boolean,
    onCopyMessage: (String) -> Unit,
    onSubmit: (PaymentProvider, String, String, Long) -> Unit
) {
    val context = LocalContext.current
    var selectedProvider by remember {
        mutableStateOf(paymentMethods.firstOrNull()?.providerEnum() ?: PaymentProvider.BKASH)
    }
    var transactionId by remember { mutableStateOf("") }
    var senderNumber by remember { mutableStateOf(defaultMobile) }
    var amountText by remember(plan.priceBdt) { mutableStateOf(plan.priceBdt.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    val activeMethod = paymentMethods.firstOrNull { it.providerEnum() == selectedProvider }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Submit Manual Payment", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
        Text(
            "Plan: ${plan.name} • ৳${plan.priceBdt} (${plan.durationDays} days). Admin verifies every Transaction ID manually before activating.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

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
                    modifier = Modifier.weight(1f).testTag("method_chip_${provider.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.copy(alpha = 0.25f),
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (activeMethod != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ElectricViolet.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Send Money to (${activeMethod.accountType})", style = MaterialTheme.typography.labelSmall, color = AzureGlow)
                        Text(activeMethod.accountNumber, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(activeMethod.provider, activeMethod.accountNumber))
                        onCopyMessage("Copied ${activeMethod.accountNumber}")
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy number", tint = TextPrimary)
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SubtleBorder.copy(alpha = 0.4f)
            ) {
                Text(
                    "Payment number for ${selectedProvider.displayName} is not configured yet in the Admin Panel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                )
            }
        }

        OutlinedTextField(
            value = senderNumber,
            onValueChange = { senderNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20); error = null },
            label = { Text("Sender Mobile Number") },
            placeholder = { Text("017XXXXXXXX") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("payment_sender_input"),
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
            modifier = Modifier.fillMaxWidth().testTag("payment_trx_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricViolet,
                unfocusedBorderColor = SubtleBorder
            )
        )

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(7); error = null },
            label = { Text("Paid Amount (BDT)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("payment_amount_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricViolet,
                unfocusedBorderColor = SubtleBorder
            )
        )

        if (error != null) {
            Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        GradientPrimaryButton(
            text = "Submit Payment Proof",
            loading = isBusy,
            onClick = {
                val parsedAmount = amountText.toLongOrNull() ?: 0L
                when {
                    senderNumber.trim().length < 6 -> error = "Enter a valid sender number (at least 6 digits)."
                    transactionId.trim().length < 4 -> error = "Enter a valid Transaction ID (at least 4 characters)."
                    parsedAmount <= 0L -> error = "Enter a valid paid amount."
                    else -> onSubmit(selectedProvider, transactionId, senderNumber, parsedAmount)
                }
            },
            modifier = Modifier.testTag("submit_payment_button")
        )
    }
}

@Composable
fun PaymentHistoryScreen(payments: List<PaymentRecord>) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Payment History",
                subtitle = "All submitted bKash, Nagad & Rocket requests",
                icon = Icons.Rounded.History
            )
        }

        if (payments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No Payments Yet",
                    message = "When you submit a Transaction ID from the Plans tab, its live verification status will appear here."
                )
            }
        } else {
            items(payments, key = { it.id }) { payment ->
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(payment.planName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            StatusPill(payment.statusEnum().displayLabel, payment.status)
                        }
                        HorizontalDivider(color = SubtleBorder.copy(alpha = 0.55f))
                        InfoRow("Method", payment.providerEnum().displayName)
                        InfoRow("Amount", "৳${payment.amountBdt} BDT", AzureGlow)
                        InfoRow("TrxID", payment.transactionId)
                        InfoRow("Sender", payment.senderNumber)
                        InfoRow(
                            "Submitted",
                            payment.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Syncing..."
                        )
                        if (payment.adminNote.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SubtleBorder.copy(alpha = 0.35f)
                            ) {
                                Text(
                                    "Admin Note: ${payment.adminNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
