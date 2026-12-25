package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.DiamondOrder
import com.example.data.DiamondOrderStatus
import com.example.data.PaymentRecord
import com.example.ui.AdminViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected
import com.example.ui.theme.StatusRejectedBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun AdminOrdersTab(
    orders: List<DiamondOrder>,
    legacyPayments: List<PaymentRecord>,
    isBusy: Boolean,
    viewModel: AdminViewModel
) {
    var filter by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    var rejectingOrder by remember { mutableStateOf<DiamondOrder?>(null) }
    var completingOrder by remember { mutableStateOf<DiamondOrder?>(null) }
    var adminNote by remember { mutableStateOf("Diamonds delivered manually") }
    var rejectReason by remember { mutableStateOf("Transaction ID not found / amount mismatch") }
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val filtered = orders.filter { ord ->
        (filter == "ALL" || ord.status == filter) &&
            (search.isBlank() || "${ord.transactionId} ${ord.bigoId} ${ord.senderNumber} ${ord.userEmail} ${ord.userName} ${ord.packageName}"
                .contains(search, ignoreCase = true))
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
                placeholder = { Text("Search BIGO ID, TrxID, user, sender...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_orders_search")
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val statuses = listOf(
                    "ALL",
                    DiamondOrderStatus.PAYMENT_SUBMITTED.name,
                    DiamondOrderStatus.PROCESSING.name,
                    DiamondOrderStatus.COMPLETED.name,
                    DiamondOrderStatus.PENDING_PAYMENT.name,
                    DiamondOrderStatus.REJECTED.name
                )
                items(statuses) { st ->
                    FilterChip(
                        selected = filter == st,
                        onClick = { filter = st },
                        label = { Text(st.replace('_', ' ')) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    Icons.Rounded.ReceiptLong,
                    "No Diamond Orders",
                    "No BIGO Diamond orders match the selected filter."
                )
            }
        } else {
            items(filtered, key = { it.id }) { ord ->
                val statusEnum = ord.statusEnum()
                val isFinalCompleted = statusEnum == DiamondOrderStatus.COMPLETED
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ord.userName.ifBlank { ord.userEmail }, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(ord.userEmail, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            StatusPill(statusEnum.displayLabel, ord.status)
                        }
                        HorizontalDivider(color = SubtleBorder.copy(alpha = 0.55f))
                        InfoRow("Package", "${ord.packageName} (${ord.diamondQuantity} Diamonds)")
                        InfoRow("BIGO ID", ord.bigoId, AzureGlow)
                        if (ord.bigoAccountName.isNotBlank()) {
                            InfoRow("BIGO Name", ord.bigoAccountName, StatusApproved)
                        }
                        InfoRow("BIGO Verify", ord.verificationEnum().displayLabel)
                        InfoRow("BotX Customer", "৳${ord.baseCustomerPriceBdt}")
                        InfoRow("Extra Margin", "৳${ord.marginBdt}", StatusPending)
                        InfoRow("Final Price", "৳${ord.finalPriceBdt}", StatusApproved)
                        if (ord.transactionId.isNotBlank()) {
                            InfoRow("Method", "${ord.providerEnum().displayName} • ${ord.senderNumber}")
                            InfoRow("TrxID", ord.transactionId, AzureGlow)
                            InfoRow("Paid Amount", "৳${ord.paidAmountBdt}", StatusApproved)
                        }
                        InfoRow("Ordered At", ord.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "—")
                        if (ord.completedAt != null) {
                            InfoRow("Completed At", dateFmt.format(ord.completedAt.toDate()), StatusApproved)
                        }
                        if (ord.rejectionReason.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusRejectedBg.copy(alpha = 0.45f)
                            ) {
                                Text(
                                    "Rejection Reason: ${ord.rejectionReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                        } else if (ord.adminNote.isNotBlank()) {
                            InfoRow("Admin Note", ord.adminNote, TextSecondary)
                        }

                        if (!isFinalCompleted) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            ) {
                                if (statusEnum == DiamondOrderStatus.PAYMENT_SUBMITTED || statusEnum == DiamondOrderStatus.PENDING_PAYMENT) {
                                    OutlinedButton(
                                        enabled = !isBusy,
                                        onClick = {
                                            viewModel.updateDiamondOrderStatus(
                                                orderId = ord.id,
                                                newStatus = DiamondOrderStatus.PROCESSING,
                                                adminNote = "Payment verified. Sending diamonds manually.",
                                                rejectionReason = ""
                                            )
                                        },
                                        border = BorderStroke(1.dp, StatusInfo),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_process_${ord.id}")
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = StatusInfo, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Process", color = StatusInfo)
                                    }
                                }
                                Button(
                                    enabled = !isBusy,
                                    onClick = {
                                        adminNote = "Diamonds sent to BIGO ID ${ord.bigoId}."
                                        completingOrder = ord
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusApproved),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_complete_${ord.id}")
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Complete")
                                }
                                OutlinedButton(
                                    enabled = !isBusy,
                                    onClick = { rejectingOrder = ord },
                                    border = BorderStroke(1.dp, StatusRejected),
                                    modifier = Modifier.height(48.dp).testTag("admin_reject_${ord.id}")
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Reject order", tint = StatusRejected, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (legacyPayments.isNotEmpty()) {
            item {
                Text(
                    "Legacy Subscription Payments: ${legacyPayments.size} archived record(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }

    completingOrder?.let { ord ->
        AlertDialog(
            onDismissRequest = { completingOrder = null },
            containerColor = MidnightSurface,
            title = { Text("Confirm Manual Delivery", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Mark ${ord.diamondQuantity} Diamonds for BIGO ID ${ord.bigoId} as Completed? Completed orders are locked permanently to prevent duplicate approval.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = adminNote,
                        onValueChange = { adminNote = it.take(300) },
                        label = { Text("Completion Note (sent to user)") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = {
                        viewModel.updateDiamondOrderStatus(
                            orderId = ord.id,
                            newStatus = DiamondOrderStatus.COMPLETED,
                            adminNote = adminNote,
                            rejectionReason = ""
                        ) { completingOrder = null }
                    }
                ) { Text("Mark Completed", color = StatusApproved) }
            },
            dismissButton = {
                TextButton(onClick = { completingOrder = null }) { Text("Cancel") }
            }
        )
    }

    rejectingOrder?.let { ord ->
        AlertDialog(
            onDismissRequest = { rejectingOrder = null },
            containerColor = MidnightSurface,
            title = { Text("Reject Diamond Order", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Order: ${ord.packageName} • BIGO ID: ${ord.bigoId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = rejectReason,
                        onValueChange = { rejectReason = it.take(300) },
                        label = { Text("Rejection Reason (shown to user)") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy && rejectReason.trim().length >= 3,
                    onClick = {
                        viewModel.updateDiamondOrderStatus(
                            orderId = ord.id,
                            newStatus = DiamondOrderStatus.REJECTED,
                            adminNote = "",
                            rejectionReason = rejectReason
                        ) { rejectingOrder = null }
                    }
                ) { Text("Reject Order", color = StatusRejected) }
            },
            dismissButton = {
                TextButton(onClick = { rejectingOrder = null }) { Text("Cancel") }
            }
        )
    }
}
