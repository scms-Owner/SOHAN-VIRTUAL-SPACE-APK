package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountStatus
import com.example.data.AppSettings
import com.example.data.UserRecord
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.InfoRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AccountStatusGateCard(
    user: UserRecord,
    onOpenPlans: () -> Unit,
    supportContact: String,
    modifier: Modifier = Modifier,
    onFeedback: (String) -> Unit = {}
) {
    val status = user.accountStatusEnum()
    val effectiveStatus = if (status == AccountStatus.APPROVED &&
        (user.subscriptionExpiryAt?.toDate()?.time ?: 0L) <= System.currentTimeMillis()
    ) {
        AccountStatus.EXPIRED
    } else {
        status
    }

    val (icon: ImageVector, accent: Color, title: String, desc: String, cta: String?) = when (effectiveStatus) {
        AccountStatus.PENDING -> StatusPresentation(
            Icons.Rounded.HourglassTop,
            StatusPending,
            stringResource(R.string.status_pending),
            "Your account is registered and waiting for subscription payment. Select a plan, pay via bKash, Nagad, or Rocket, and submit your Transaction ID.",
            "Choose Subscription Plan"
        )
        AccountStatus.PAYMENT_PENDING -> StatusPresentation(
            Icons.Rounded.Schedule,
            AzureGlow,
            stringResource(R.string.status_payment_pending),
            "We received your manual payment proof. The administrator is verifying your Transaction ID. Access unlocks automatically once approved.",
            "View Payment History"
        )
        AccountStatus.REJECTED -> StatusPresentation(
            Icons.Rounded.Cancel,
            StatusRejected,
            stringResource(R.string.status_rejected),
            user.statusReason.ifBlank { "Your registration or payment submission was rejected. Please review your payment details and resubmit." },
            "Resubmit Payment"
        )
        AccountStatus.SUSPENDED -> StatusPresentation(
            Icons.Rounded.Block,
            StatusRejected,
            stringResource(R.string.status_suspended),
            user.statusReason.ifBlank { "Your account has been temporarily suspended by the administrator. Please contact support for assistance." },
            null
        )
        AccountStatus.EXPIRED -> StatusPresentation(
            Icons.Rounded.Schedule,
            StatusPending,
            stringResource(R.string.status_expired),
            "Your subscription period has ended. Virtual Space access is paused until you renew your plan and admin verifies payment.",
            "Renew Subscription"
        )
        AccountStatus.APPROVED -> StatusPresentation(
            Icons.Rounded.HourglassTop,
            AzureGlow,
            stringResource(R.string.status_approved),
            "Preparing your Virtual Space workspace...",
            null
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        com.example.ui.components.DiamondTopUpNoticeCard(onFeedback = onFeedback)

        GlassCard(borderColor = accent.copy(alpha = 0.5f)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(34.dp))
                }

                StatusPill(label = effectiveStatus.displayLabel, tone = effectiveStatus.name)

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                if (user.statusReason.isNotBlank() && effectiveStatus != AccountStatus.REJECTED && effectiveStatus != AccountStatus.SUSPENDED) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "Note: ${user.statusReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                InfoRow("Member", user.fullName.ifBlank { user.email })
                InfoRow("Email", user.email)
                if (user.mobileNumber.isNotBlank()) InfoRow("Mobile", user.mobileNumber)
                if (user.activePlanName.isNotBlank()) InfoRow("Last Plan", user.activePlanName)

                if (cta != null) {
                    Spacer(Modifier.height(6.dp))
                    GradientPrimaryButton(
                        text = cta,
                        icon = Icons.Rounded.CreditCard,
                        onClick = onOpenPlans,
                        modifier = Modifier.testTag("status_gate_cta_button")
                    )
                }
            }
        }

        if (supportContact.isNotBlank()) {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Owner Support", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(supportContact, style = MaterialTheme.typography.bodySmall, color = AzureGlow)
                }
            }
        }
    }
}

private data class StatusPresentation(
    val icon: ImageVector,
    val accent: Color,
    val title: String,
    val desc: String,
    val cta: String?
)

@Composable
fun MaintenanceScreen(settings: AppSettings, onSignOut: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(ObsidianBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp)
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            GlassCard(borderColor = StatusPending.copy(alpha = 0.55f)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Build, contentDescription = "Maintenance", tint = StatusPending, modifier = Modifier.size(48.dp))
                    Text(stringResource(R.string.maintenance_title), style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text(
                        settings.maintenanceMessage.ifBlank { "We are performing scheduled upgrades to keep Sohan Virtual Space fast and secure. Please check back shortly." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (settings.supportContact.isNotBlank()) {
                        Text(settings.supportContact, style = MaterialTheme.typography.labelMedium, color = AzureGlow)
                    }
                    TextButton(onClick = onSignOut) {
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}

@Composable
fun ForceUpdateScreen(settings: AppSettings, currentVersion: String) {
    val context = LocalContext.current
    Box(
        modifier = Modifier.fillMaxSize().background(ObsidianBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp)
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassCard(borderColor = AzureGlow.copy(alpha = 0.55f)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.SystemUpdate, contentDescription = "Update required", tint = AzureGlow, modifier = Modifier.size(48.dp))
                    Text(stringResource(R.string.update_required_title), style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text(
                        "A newer version (${settings.latestAppVersionName}) is required to continue. You are currently on version $currentVersion.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    if (settings.updateDownloadUrl.startsWith("https://")) {
                        GradientPrimaryButton(
                            text = stringResource(R.string.download_update),
                            icon = Icons.Rounded.SystemUpdate,
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(settings.updateDownloadUrl))
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(intent) }
                            }
                        )
                    } else {
                        Text(
                            "Contact ${settings.ownerName} to receive the latest signed APK.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AzureGlow,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OptionalUpdateBanner(settings: AppSettings) {
    val context = LocalContext.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = AzureGlow.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, AzureGlow.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = AzureGlow)
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.update_available_title), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("Version ${settings.latestAppVersionName} is available. Update at your convenience.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            if (settings.updateDownloadUrl.startsWith("https://")) {
                TextButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(settings.updateDownloadUrl))
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    }
                ) { Text("Update") }
            }
        }
    }
}
