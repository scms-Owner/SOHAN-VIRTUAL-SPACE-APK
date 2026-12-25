package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Upload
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
import com.example.data.DiamondOrder
import com.example.data.DiamondOrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentProvider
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
import com.example.ui.theme.StatusRejected
import com.example.ui.theme.StatusRejectedBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiamondOrdersScreen(
    orders: List<DiamondOrder>,
    paymentMethods: List<PaymentMethod>,
    defaultMobile: String,
    isBusy: Boolean,
    onSubmitPaymentProof: (
        orderId: String,
        provider: PaymentProvider,
        trxId: String,
        senderNumber: String,
        paidAmountBdt: Long,
        onDone: () -> Unit
    ) -> Unit,
    onFeedback: (String) -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    var orderToPay by remember { mutableStateOf<DiamondOrder?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "My Orders & History",
                subtitle = "Live manual delivery tracking for all BIGO diamond top-ups",
                icon = Icons.Rounded.ReceiptLong
            )
        }

        if (orders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No Diamond Orders Yet",
                    message = "Select a BIGO diamond package from the Store tab to place your first order."
                )
            }
        } else {
            items(orders, key = { it.id }) { order ->
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(order.packageName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("${order.diamondQuantity} Diamonds", style = MaterialTheme.typography.labelSmall, color = AzureGlow)
                            }
                            StatusPill(order.statusEnum().displayLabel, order.status)
                        }
                        HorizontalDivider(color = SubtleBorder.copy(alpha = 0.55f))
                        InfoRow("Order Price", "৳${order.finalPriceBdt} BDT", StatusApproved)
                        InfoRow("BIGO ID", order.bigoId, TextPrimary)
                        if (order.bigoAccountName.isNotBlank()) {
                            InfoRow("BIGO Name", order.bigoAccountName, StatusApproved)
                        }
                        InfoRow("Verification", order.verificationEnum().displayLabel)
                        if (order.transactionId.isNotBlank()) {
                            InfoRow("Method", "${order.providerEnum().displayName} • ${order.senderNumber}")
                            InfoRow("TrxID", order.transactionId, AzureGlow)
                            InfoRow("Paid", "৳${order.paidAmountBdt} BDT", StatusApproved)
                        }
                        InfoRow(
                            "Ordered",
                            order.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Syncing..."
                        )
                        if (order.completedAt != null) {
                            InfoRow("Completed", dateFormat.format(order.completedAt.toDate()), StatusApproved)
                        }
                        if (order.rejectionReason.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusRejectedBg.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, StatusRejected.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    "Rejection Reason: ${order.rejectionReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                        } else if (order.adminNote.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SubtleBorder.copy(alpha = 0.35f)
                            ) {
                                Text(
                                    "Admin Note: ${order.adminNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                        }

                        if (order.statusEnum() == DiamondOrderStatus.PENDING_PAYMENT) {
                            GradientPrimaryButton(
                                text = "Submit Payment (TrxID)",
                                icon = Icons.Rounded.Upload,
                                onClick = { orderToPay = order },
                                modifier = Modifier.padding(top = 6.dp).testTag("pay_order_${order.id}")
                            )
                        }
                    }
                }
            }
        }
    }

    val pendingOrder = orderToPay
    if (pendingOrder != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!isBusy) orderToPay = null },
            sheetState = sheetState,
            containerColor = MidnightSurface,
            contentColor = TextPrimary
        ) {
            OrderPaymentProofSheet(
                order = pendingOrder,
                paymentMethods = paymentMethods,
                defaultMobile = defaultMobile,
                isBusy = isBusy,
                onFeedback = onFeedback,
                onSubmit = { provider, trxId, sender, amount ->
                    onSubmitPaymentProof(pendingOrder.id, provider, trxId, sender, amount) {
                        orderToPay = null
                    }
                }
            )
        }
    }
}

@Composable
private fun OrderPaymentProofSheet(
    order: DiamondOrder,
    paymentMethods: List<PaymentMethod>,
    defaultMobile: String,
    isBusy: Boolean,
    onFeedback: (String) -> Unit,
    onSubmit: (PaymentProvider, String, String, Long) -> Unit
) {
    val context = LocalContext.current
    var selectedProvider by remember { mutableStateOf(order.providerEnum()) }
    var senderNumber by remember { mutableStateOf(defaultMobile) }
    var transactionId by remember { mutableStateOf("") }
    var amountText by remember(order.finalPriceBdt) { mutableStateOf(order.finalPriceBdt.toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    val activeMethod = paymentMethods.firstOrNull { it.providerEnum() == selectedProvider }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Submit Payment Proof", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
        Text(
            "${order.packageName} • BIGO ID: ${order.bigoId} • Total: ৳${order.finalPriceBdt}",
            style = MaterialTheme.typography.bodySmall,
            color = AzureGlow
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
                    modifier = Modifier.weight(1f),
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
                    }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(activeMethod.provider, activeMethod.accountNumber))
                        onFeedback("Copied ${activeMethod.accountNumber}")
                    }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy payment number", tint = TextPrimary)
                    }
                }
            }
        }

        OutlinedTextField(
            value = senderNumber,
            onValueChange = { senderNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20); error = null },
            label = { Text("Sender Mobile Number") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("order_pay_sender_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricViolet,
                unfocusedBorderColor = SubtleBorder
            )
        )
        OutlinedTextField(
            value = transactionId,
            onValueChange = { transactionId = it.trim().take(64); error = null },
            label = { Text("Transaction ID (TrxID)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("order_pay_trx_input"),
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
            modifier = Modifier.fillMaxWidth().testTag("order_pay_amount_input"),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricViolet,
                unfocusedBorderColor = SubtleBorder
            )
        )

        if (error != null) {
            Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }

        GradientPrimaryButton(
            text = "Submit TrxID",
            loading = isBusy,
            onClick = {
                val parsedAmount = amountText.toLongOrNull() ?: 0L
                when {
                    senderNumber.trim().length < 6 -> error = "Enter a valid sender number."
                    transactionId.trim().length < 4 -> error = "Enter a valid Transaction ID."
                    parsedAmount <= 0L -> error = "Enter a valid paid amount."
                    else -> onSubmit(selectedProvider, transactionId, senderNumber, parsedAmount)
                }
            },
            modifier = Modifier.testTag("order_pay_submit_button")
        )
    }
}
