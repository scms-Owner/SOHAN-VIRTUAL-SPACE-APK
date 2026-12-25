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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.DiamondOrder
import com.example.data.PaymentMethod
import com.example.data.PaymentProvider
import com.example.data.PaymentRecord
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.BkashPink
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.RocketPurple
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun StorePaymentsScreen(
    paymentMethods: List<PaymentMethod>,
    diamondOrders: List<DiamondOrder>,
    legacyPayments: List<PaymentRecord>,
    settings: AppSettings?,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val paidOrders = remember(diamondOrders) {
        diamondOrders.filter { it.transactionId.isNotBlank() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Payment Methods",
                subtitle = "Send money via bKash, Nagad, or Rocket and submit your TrxID",
                icon = Icons.Rounded.AccountBalanceWallet
            )
        }

        if (paymentMethods.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "Payment Numbers Not Configured",
                    message = "The store admin will publish bKash, Nagad, and Rocket numbers here shortly."
                )
            }
        } else {
            item {
                GlassCard(borderColor = ElectricViolet.copy(alpha = 0.45f)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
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
                                            Text(
                                                method.instructions,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText(method.provider, method.accountNumber))
                                            onFeedback("${method.provider} number copied: ${method.accountNumber}")
                                        },
                                        modifier = Modifier.testTag("copy_store_${method.provider.lowercase()}_button")
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ${method.provider} number", tint = TextPrimary)
                                    }
                                }
                            }
                        }
                        if (!settings?.paymentInstructions.isNullOrBlank()) {
                            Text(
                                settings!!.paymentInstructions,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Diamond Order Payments",
                subtitle = "All submitted Transaction IDs for your top-up orders",
                icon = Icons.Rounded.History
            )
        }

        if (paidOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "No Submitted Payments",
                    message = "When you submit a Transaction ID during checkout or in My Orders, it will appear here."
                )
            }
        } else {
            items(paidOrders, key = { "ord_${it.id}" }) { ord ->
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${ord.packageName} (${ord.bigoId})", style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                            StatusPill(ord.statusEnum().displayLabel, ord.status)
                        }
                        HorizontalDivider(color = SubtleBorder.copy(alpha = 0.55f))
                        InfoRow("Method", ord.providerEnum().displayName)
                        InfoRow("TrxID", ord.transactionId, AzureGlow)
                        InfoRow("Sender", ord.senderNumber)
                        InfoRow("Paid", "৳${ord.paidAmountBdt} BDT", StatusApproved)
                        InfoRow("Date", ord.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "Syncing...")
                    }
                }
            }
        }

        if (legacyPayments.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Previous Records",
                    subtitle = "Archived account payment records",
                    icon = Icons.Rounded.History
                )
            }
            items(legacyPayments, key = { "leg_${it.id}" }) { p ->
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(p.planName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            StatusPill(p.statusEnum().displayLabel, p.status)
                        }
                        InfoRow("TrxID", p.transactionId, AzureGlow)
                        InfoRow("Amount", "৳${p.amountBdt} BDT", StatusApproved)
                    }
                }
            }
        }
    }
}
