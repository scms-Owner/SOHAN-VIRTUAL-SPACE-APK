package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.AppSettings
import com.example.data.DeviceCompatInfo
import com.example.data.UserRecord
import com.example.ui.MainViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.InfoRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProfileScreen(
    user: UserRecord,
    deviceInfo: DeviceCompatInfo,
    heartbeatActive: Boolean,
    settings: AppSettings?,
    onSignOut: () -> Unit,
    onFeedback: (String) -> Unit = {}
) {
    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    val remainingDays = MainViewModel.remainingDays(user)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            GlassCard(borderColor = ElectricViolet.copy(alpha = 0.45f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(ElectricViolet.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = "Profile", tint = ElectricViolet, modifier = Modifier.size(30.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(user.fullName.ifBlank { "Member" }, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(user.email, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(user.accountStatusEnum().displayLabel, user.status)
                            StatusPill(if (heartbeatActive) "Online" else "Idle", if (heartbeatActive) "ONLINE" else "WARNING")
                        }
                    }
                }
            }
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Account & Subscription", "Verified server-side status", Icons.Rounded.VerifiedUser)
                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))
                    InfoRow("Mobile Number", user.mobileNumber.ifBlank { "Not set" })
                    InfoRow("Account Status", user.accountStatusEnum().displayLabel)
                    InfoRow("Subscription", user.subscriptionStatusEnum().displayLabel)
                    InfoRow("Active Plan", user.activePlanName.ifBlank { "None" })
                    InfoRow(
                        "Expires On",
                        user.subscriptionExpiryAt?.toDate()?.let { dateFormat.format(it) } ?: "—",
                        if (remainingDays > 0) StatusApproved else StatusPending
                    )
                    InfoRow("Remaining Days", if (remainingDays > 0) "$remainingDays days" else "0 days", if (remainingDays > 0) AzureGlow else StatusPending)
                    InfoRow("Member Since", user.createdAt?.toDate()?.let { dateFormat.format(it) } ?: "—")
                }
            }
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Device & App Info", "Registered session diagnostics", Icons.Rounded.Memory)
                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))
                    InfoRow("Device", "${deviceInfo.manufacturer} ${deviceInfo.model}")
                    InfoRow("Android OS", "Android ${deviceInfo.androidVersion} (API ${deviceInfo.sdkInt})")
                    InfoRow("App Version", "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                    InfoRow("Latest Version", settings?.latestAppVersionName?.let { "v$it" } ?: "v${BuildConfig.VERSION_NAME}")
                    InfoRow("BIGO LIVE", if (deviceInfo.bigoInstalled) "Installed (${deviceInfo.bigoVersionName ?: "OK"})" else "Not installed", if (deviceInfo.bigoInstalled) StatusApproved else StatusPending)
                    InfoRow("BIGO Lite", if (deviceInfo.bigoLiteInstalled) "Installed (${deviceInfo.bigoLiteVersionName ?: "OK"})" else "Not installed", if (deviceInfo.bigoLiteInstalled) StatusApproved else TextMuted)
                    InfoRow("Work Profile", if (deviceInfo.workProfileSupported) "Supported" else "Unavailable", if (deviceInfo.workProfileSupported) StatusApproved else StatusPending)
                    InfoRow("Dual Apps Feature", deviceInfo.dualAppFeatureName)
                }
            }
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Ownership & Security", "Private APK Distribution", Icons.Rounded.AdminPanelSettings)
                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))
                    InfoRow("Platform", settings?.appName ?: stringResource(R.string.brand_full_name))
                    InfoRow("Owner", settings?.ownerName ?: "MD SOHAN MONDOL")
                    if (!settings?.supportContact.isNullOrBlank()) {
                        InfoRow("Support", settings!!.supportContact, AzureGlow)
                    }
                    Text(
                        "Administrator controls unlock exclusively for the verified owner Gmail account and are enforced server-side by database security rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        }

        item {
            com.example.ui.components.DiamondTopUpNoticeCard(onFeedback = onFeedback, compact = true)
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("profile_sign_out_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StatusRejected.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRejected)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.sign_out))
            }
        }
    }
}
