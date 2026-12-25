package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountShortcut
import com.example.data.Announcement
import com.example.data.DeviceCompatHelper
import com.example.data.DeviceCompatInfo
import com.example.data.PKG_BIGO_LITE
import com.example.data.PKG_BIGO_LIVE
import com.example.data.ShortcutMode
import com.example.data.UserRecord
import com.example.ui.MainViewModel
import com.example.ui.components.AnnouncementBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.InfoRow
import com.example.ui.components.LocalArtworkImage
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SpaceDashboardScreen(
    user: UserRecord,
    deviceInfo: DeviceCompatInfo,
    shortcuts: List<AccountShortcut>,
    announcements: List<Announcement>,
    heartbeatActive: Boolean,
    isBusy: Boolean,
    onRefreshCompat: () -> Unit,
    onOpenPlans: () -> Unit,
    onAddShortcut: (String, ShortcutMode, String, String, () -> Unit) -> Unit,
    onDeleteShortcut: (String) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val remainingDays = MainViewModel.remainingDays(user)
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Pinned Help Center Diamond Top-Up Notice
        item(key = "diamond_topup_notice") {
            com.example.ui.components.DiamondTopUpNoticeCard(onFeedback = onFeedback)
        }

        val otherAnnouncements = announcements.filterNot { it.id == "notice_diamond_topup" }
        if (otherAnnouncements.isNotEmpty()) {
            items(otherAnnouncements.take(2), key = { it.id }) { ann ->
                AnnouncementBanner(ann)
            }
        }

        // Hero Subscription Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(ObsidianBlack)
            ) {
                LocalArtworkImage(
                    resId = R.drawable.img_brand_hero_1798189404225,
                    contentDescription = "Sohan Virtual Space Dashboard Banner",
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(ObsidianBlack.copy(alpha = 0.15f), ObsidianBlack.copy(alpha = 0.88f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill("Active • $remainingDays days left", "ACTIVE")
                        StatusPill(if (heartbeatActive) "Live" else "Connected", if (heartbeatActive) "ONLINE" else "INFO")
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("SOHAN VIRTUAL SPACE", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                        Text(
                            "${user.activePlanName.ifBlank { "Premium Plan" }} • ${user.fullName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = AzureGlow
                        )
                    }
                }
            }
        }

        // Primary BIGO Launchers
        item {
            SectionHeader(
                title = "BIGO App Launchers",
                subtitle = "Verified Android-supported package detection & launch",
                icon = Icons.Rounded.Apps
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BigoLauncherTile(
                    title = "BIGO LIVE",
                    subtitle = if (deviceInfo.bigoInstalled) "v${deviceInfo.bigoVersionName ?: "OK"}" else "Not installed",
                    installed = deviceInfo.bigoInstalled,
                    accent = ElectricViolet,
                    modifier = Modifier.weight(1f).testTag("launch_bigo_original"),
                    onClick = {
                        if (deviceInfo.bigoInstalled) {
                            val ok = DeviceCompatHelper.launchPackage(context, PKG_BIGO_LIVE)
                            if (!ok) onFeedback("Could not open BIGO LIVE.")
                        } else {
                            DeviceCompatHelper.openPlayStoreListing(context, PKG_BIGO_LIVE)
                        }
                    }
                )
                BigoLauncherTile(
                    title = "BIGO Lite",
                    subtitle = if (deviceInfo.bigoLiteInstalled) "v${deviceInfo.bigoLiteVersionName ?: "OK"}" else "Not installed",
                    installed = deviceInfo.bigoLiteInstalled,
                    accent = RoyalBlue,
                    modifier = Modifier.weight(1f).testTag("launch_bigo_lite"),
                    onClick = {
                        if (deviceInfo.bigoLiteInstalled) {
                            val ok = DeviceCompatHelper.launchPackage(context, PKG_BIGO_LITE)
                            if (!ok) onFeedback("Could not open BIGO LIVE Lite.")
                        } else {
                            DeviceCompatHelper.openPlayStoreListing(context, PKG_BIGO_LITE)
                        }
                    }
                )
            }
        }

        // Legitimate Multi-Account Mechanisms
        item {
            GlassCard(borderColor = RoyalBlue.copy(alpha = 0.5f)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LocalArtworkImage(
                        resId = R.drawable.img_virtual_space_card_1798189404948,
                        contentDescription = "Dual Workspace Environments",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 7.5f)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    SectionHeader(
                        title = "Second BIGO Account Setup",
                        subtitle = "Official Android Dual Apps & Work Profile launchers",
                        icon = Icons.Rounded.Layers
                    )
                    Text(
                        "Android isolates every app inside its own sandbox. For genuine, safe second BIGO accounts without violating platform security, use your phone's built-in ${deviceInfo.dualAppFeatureName} or Android Work Profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val msg = DeviceCompatHelper.openDualAppsSettings(context)
                                onFeedback(msg)
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("open_dual_apps_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.65f))
                        ) {
                            Icon(Icons.Rounded.Workspaces, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Dual Apps", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                val msg = DeviceCompatHelper.openWorkProfileSettings(context)
                                onFeedback(msg)
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("open_work_profile_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, AzureGlow.copy(alpha = 0.65f))
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Work Profile", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Custom Account Shortcuts Management
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "My Account Shortcuts",
                    subtitle = "Organize your BIGO profiles & launch modes",
                    icon = Icons.Rounded.Launch
                )
            }
        }

        item {
            GradientPrimaryButton(
                text = "Add Account Shortcut",
                icon = Icons.Rounded.Add,
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_shortcut_button")
            )
        }

        if (shortcuts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Layers,
                    title = "No Custom Shortcuts Saved",
                    message = "Save quick-launch profiles for your Primary BIGO, BIGO Lite, Dual App, or Work Profile account."
                )
            }
        } else {
            items(shortcuts, key = { it.id }) { shortcut ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ElectricViolet.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Launch, contentDescription = null, tint = AzureGlow, modifier = Modifier.size(22.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(shortcut.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(shortcut.modeEnum().label, style = MaterialTheme.typography.labelSmall, color = AzureGlow)
                            if (shortcut.note.isNotBlank()) {
                                Text(shortcut.note, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                        }
                        IconButton(
                            onClick = {
                                when (shortcut.modeEnum()) {
                                    ShortcutMode.ORIGINAL -> {
                                        if (!DeviceCompatHelper.launchPackage(context, PKG_BIGO_LIVE)) {
                                            DeviceCompatHelper.openPlayStoreListing(context, PKG_BIGO_LIVE)
                                        }
                                    }
                                    ShortcutMode.LITE -> {
                                        if (!DeviceCompatHelper.launchPackage(context, PKG_BIGO_LITE)) {
                                            DeviceCompatHelper.openPlayStoreListing(context, PKG_BIGO_LITE)
                                        }
                                    }
                                    ShortcutMode.DUAL_APP -> onFeedback(DeviceCompatHelper.openDualAppsSettings(context))
                                    ShortcutMode.WORK_PROFILE -> onFeedback(DeviceCompatHelper.openWorkProfileSettings(context))
                                }
                            },
                            modifier = Modifier.testTag("launch_shortcut_${shortcut.id}")
                        ) {
                            Icon(Icons.Rounded.Launch, contentDescription = "Launch ${shortcut.label}", tint = StatusApproved)
                        }
                        IconButton(
                            onClick = { onDeleteShortcut(shortcut.id) },
                            modifier = Modifier.testTag("delete_shortcut_${shortcut.id}")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${shortcut.label}", tint = StatusRejected)
                        }
                    }
                }
            }
        }

        // Device Compatibility Information
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader("Device Compatibility", "Hardware & OS capability report", Icons.Rounded.PhoneAndroid)
                    }
                    HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))
                    InfoRow("Device", "${deviceInfo.manufacturer} ${deviceInfo.model}")
                    InfoRow("Android", "${deviceInfo.androidVersion} (API ${deviceInfo.sdkInt})")
                    InfoRow("BIGO LIVE", if (deviceInfo.bigoInstalled) "Detected" else "Not Installed", if (deviceInfo.bigoInstalled) StatusApproved else StatusPending)
                    InfoRow("BIGO Lite", if (deviceInfo.bigoLiteInstalled) "Detected" else "Not Installed", if (deviceInfo.bigoLiteInstalled) StatusApproved else TextMuted)
                    InfoRow("Dual Apps OEM", if (deviceInfo.dualAppSupported) "${deviceInfo.dualAppBrand} (${deviceInfo.dualAppFeatureName})" else "Check Settings", if (deviceInfo.dualAppSupported) StatusApproved else StatusPending)
                    InfoRow("Work Profile", if (deviceInfo.workProfileSupported) "Supported" else "Not Supported", if (deviceInfo.workProfileSupported) StatusApproved else StatusRejected)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onRefreshCompat,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("refresh_compat_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Re-Scan")
                        }
                        OutlinedButton(
                            onClick = onOpenPlans,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("renew_plan_shortcut"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Renew Plan")
                        }
                    }
                }
            }
        }

        // Add Account Guide
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Add Account Guide", "How to safely run multiple BIGO accounts", Icons.Rounded.Info)
                    GuideStep("1", "Install BIGO LIVE and/or BIGO LIVE Lite directly from Google Play Store.")
                    GuideStep("2", "Tap 'Dual Apps' above to enable your manufacturer's official ${deviceInfo.dualAppFeatureName} toggle for BIGO LIVE.")
                    GuideStep("3", "On devices without Dual Apps, configure an Android Work Profile (e.g. via your phone's Accounts/Work Profile settings) and install BIGO inside it.")
                    GuideStep("4", "Save labeled shortcuts above for one-tap access to each environment.")
                }
            }
        }
    }

    if (showAddDialog) {
        AddShortcutDialog(
            isBusy = isBusy,
            onDismiss = { showAddDialog = false },
            onSave = { label, mode, note ->
                val pkg = when (mode) {
                    ShortcutMode.LITE -> PKG_BIGO_LITE
                    else -> PKG_BIGO_LIVE
                }
                onAddShortcut(label, mode, pkg, note) { showAddDialog = false }
            }
        )
    }
}

@Composable
private fun BigoLauncherTile(
    title: String,
    subtitle: String,
    installed: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier,
        borderColor = if (installed) accent.copy(alpha = 0.65f) else SubtleBorder,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Launch, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
                StatusPill(if (installed) "Ready" else "Install", if (installed) "APPROVED" else "WARNING")
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun GuideStep(number: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            modifier = Modifier.size(24.dp),
            shape = CircleShape,
            color = ElectricViolet.copy(alpha = 0.22f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(number, style = MaterialTheme.typography.labelSmall, color = AzureGlow)
            }
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextSecondary, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun AddShortcutDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, ShortcutMode, String) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(ShortcutMode.DUAL_APP) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = MidnightSurface,
        title = { Text("Add BIGO Account Shortcut", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(60); error = null },
                    label = { Text("Shortcut Label") },
                    placeholder = { Text("e.g. Second BIGO Live") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Launch Mode", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = mode == ShortcutMode.ORIGINAL,
                            onClick = { mode = ShortcutMode.ORIGINAL },
                            label = { Text("Main") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = mode == ShortcutMode.LITE,
                            onClick = { mode = ShortcutMode.LITE },
                            label = { Text("Lite") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = mode == ShortcutMode.DUAL_APP,
                            onClick = { mode = ShortcutMode.DUAL_APP },
                            label = { Text("Dual App") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = mode == ShortcutMode.WORK_PROFILE,
                            onClick = { mode = ShortcutMode.WORK_PROFILE },
                            label = { Text("Work") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Optional Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isBusy,
                onClick = {
                    if (label.trim().isEmpty()) error = "Enter a label for this shortcut."
                    else onSave(label.trim(), mode, note.trim())
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) { Text("Cancel") }
        }
    )
}
