package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PriceChange
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AdminActivityLog
import com.example.data.Announcement
import com.example.data.AppSettings
import com.example.data.DIAMOND_TOPUP_NOTICE_MESSAGE
import com.example.data.DIAMOND_TOPUP_NOTICE_TITLE
import com.example.data.DiamondPackage
import com.example.data.NotificationCategory
import com.example.data.PaymentMethod
import com.example.data.PaymentProvider
import com.example.data.SubscriptionPlan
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
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusRejected
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Locale

private enum class ManageSection(val label: String) {
    PACKAGES("Packages"),
    PRICING("Pricing & Sync"),
    METHODS("bKash/Nagad"),
    ANNOUNCEMENTS("Notices"),
    SETTINGS("Settings"),
    LOGS("Logs")
}

@Composable
fun AdminManageTab(
    viewModel: AdminViewModel,
    users: List<UserRecord>,
    diamondPackages: List<DiamondPackage>,
    plans: List<SubscriptionPlan>,
    methods: List<PaymentMethod>,
    announcements: List<Announcement>,
    settings: AppSettings?,
    logs: List<AdminActivityLog>,
    isBusy: Boolean,
    isSyncingPrices: Boolean
) {
    var section by remember { mutableStateOf(ManageSection.PACKAGES) }
    var editingPackage by remember { mutableStateOf<DiamondPackage?>(null) }
    var showPackageDialog by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<PaymentProvider?>(null) }
    var showAnnDialog by remember { mutableStateOf(false) }
    var showUserNotifDialog by remember { mutableStateOf(false) }
    val globalMarginBdt = settings?.globalMarginBdt ?: 0L
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ManageSection.entries) { s ->
                    FilterChip(
                        selected = section == s,
                        onClick = { section = s },
                        label = { Text(s.label) }
                    )
                }
            }
        }

        when (section) {
            ManageSection.PACKAGES -> {
                item {
                    GradientPrimaryButton(
                        text = "Add Diamond Package",
                        icon = Icons.Rounded.Add,
                        onClick = { editingPackage = null; showPackageDialog = true }
                    )
                }
                if (diamondPackages.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Diamond,
                            title = "No Diamond Packages Yet",
                            message = "Add BIGO Diamond packages here. Final Selling Price = BotX Customer Selling Price + Margin."
                        )
                    }
                } else {
                    items(diamondPackages, key = { it.id }) { pkg ->
                        val effMargin = pkg.effectiveMarginBdt(globalMarginBdt)
                        val finalPrice = pkg.computedFinalPriceBdt(globalMarginBdt)
                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(pkg.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text("${pkg.diamondQuantity} Diamonds", style = MaterialTheme.typography.bodySmall, color = AzureGlow)
                                    }
                                    StatusPill(if (pkg.active) "ON" else "OFF", if (pkg.active) "ACTIVE" else "OFFLINE")
                                }
                                HorizontalDivider(color = SubtleBorder.copy(alpha = 0.55f))
                                InfoRow("Base Customer Price", "৳${pkg.botxCustomerPriceBdt}")
                                InfoRow(
                                    if (pkg.useIndividualMargin) "Individual Margin" else "Global Margin",
                                    "৳$effMargin",
                                    StatusPending
                                )
                                InfoRow("Final Selling Price", "৳$finalPrice", StatusApproved)
                                InfoRow("Availability", if (pkg.inStock) "In Stock" else "Out of Stock", if (pkg.inStock) StatusApproved else StatusRejected)
                                if (pkg.vertexVariationId.isNotBlank()) {
                                    InfoRow("Vertex Variation", "${pkg.vertexProductId}:${pkg.vertexVariationId}", TextMuted)
                                } else if (pkg.botxProductCode.isNotBlank()) {
                                    InfoRow("API Mapping", pkg.botxProductCode, TextMuted)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Switch(
                                            checked = pkg.active,
                                            onCheckedChange = { viewModel.toggleDiamondPackage(pkg.id, it) }
                                        )
                                        Text(if (pkg.active) "Active" else "Hidden", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                    }
                                    Row {
                                        IconButton(onClick = { editingPackage = pkg; showPackageDialog = true }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit package", tint = AzureGlow)
                                        }
                                        IconButton(onClick = { viewModel.deleteDiamondPackage(pkg.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete package", tint = StatusRejected)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ManageSection.PRICING -> {
                item {
                    GlobalMarginAndSyncCard(
                        settings = settings,
                        diamondPackages = diamondPackages,
                        isBusy = isBusy,
                        isSyncingPrices = isSyncingPrices,
                        dateFmt = dateFmt,
                        viewModel = viewModel
                    )
                }
            }


            ManageSection.METHODS -> {
                items(PaymentProvider.entries) { provider ->
                    val existing = methods.firstOrNull { it.providerEnum() == provider }
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = ElectricViolet)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(existing?.label?.ifBlank { provider.displayName } ?: provider.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(existing?.accountNumber ?: "Not configured", style = MaterialTheme.typography.bodyMedium, color = AzureGlow)
                                if (!existing?.instructions.isNullOrBlank()) {
                                    Text(existing!!.instructions, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                            StatusPill(if (existing?.active == true) "ON" else "OFF", if (existing?.active == true) "ACTIVE" else "OFFLINE")
                            IconButton(onClick = { editingProvider = provider }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${provider.name}", tint = AzureGlow)
                            }
                        }
                    }
                }
            }

            ManageSection.ANNOUNCEMENTS -> {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GradientPrimaryButton(
                            text = "Publish Broadcast Notice",
                            icon = Icons.Rounded.Campaign,
                            onClick = { showAnnDialog = true }
                        )
                        OutlinedButton(
                            onClick = { showUserNotifDialog = true },
                            enabled = users.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                            Text("  Send Personal User Notification")
                        }
                    }
                }
                if (announcements.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Campaign,
                            title = "No Announcements",
                            message = "Publish broadcast notices here to display instantly inside every user's dashboard."
                        )
                    }
                } else {
                    items(announcements, key = { it.id }) { ann ->
                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(ann.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                    StatusPill(ann.severity, ann.severity)
                                }
                                Text(ann.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Switch(checked = ann.active, onCheckedChange = { viewModel.toggleAnnouncement(ann.id, it) })
                                        Text(if (ann.active) "Visible" else "Hidden", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                    }
                                    IconButton(onClick = { viewModel.deleteAnnouncement(ann.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = StatusRejected)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ManageSection.SETTINGS -> {
                item {
                    AdminSettingsEditorCard(settings = settings, isBusy = isBusy, viewModel = viewModel)
                }
            }

            ManageSection.LOGS -> {
                if (logs.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.History,
                            title = "No Audit Logs Yet",
                            message = "Every approval, rejection, suspension, and settings update is permanently logged here."
                        )
                    }
                } else {
                    items(logs, key = { it.id }) { log ->
                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(log.action, style = MaterialTheme.typography.labelSmall, color = AzureGlow)
                                    Text(log.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "—", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                }
                                Text(log.details, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Text("${log.targetType}/${log.targetId}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPackageDialog) {
        DiamondPackageEditorDialog(
            pkg = editingPackage,
            globalMarginBdt = globalMarginBdt,
            isBusy = isBusy,
            onDismiss = { showPackageDialog = false },
            onSave = { name, qty, basePrice, useInd, indMargin, code, active, sort ->
                viewModel.saveDiamondPackage(
                    existingId = editingPackage?.id,
                    name = name,
                    diamondQuantity = qty,
                    botxCustomerPriceBdt = basePrice,
                    useIndividualMargin = useInd,
                    individualMarginBdt = indMargin,
                    globalMarginBdt = globalMarginBdt,
                    botxProductCode = code,
                    active = active,
                    sortOrder = sort
                ) {
                    showPackageDialog = false
                }
            }
        )
    }

    editingProvider?.let { provider ->
        val existing = methods.firstOrNull { it.providerEnum() == provider }
        PaymentMethodEditorDialog(
            provider = provider,
            existing = existing,
            isBusy = isBusy,
            onDismiss = { editingProvider = null },
            onSave = { label, num, type, inst, active ->
                viewModel.savePaymentMethod(provider, label, num, type, inst, active, existing != null) {
                    editingProvider = null
                }
            }
        )
    }

    if (showAnnDialog) {
        AnnouncementDialog(
            isBusy = isBusy,
            onDismiss = { showAnnDialog = false },
            onPublish = { title, msg, sev ->
                viewModel.publishAnnouncement(title, msg, sev) { showAnnDialog = false }
            }
        )
    }

    if (showUserNotifDialog) {
        SendUserNotificationDialog(
            users = users,
            isBusy = isBusy,
            onDismiss = { showUserNotifDialog = false },
            onSend = { targetUid, title, msg, category ->
                viewModel.sendUserNotification(targetUid, title, msg, category) {
                    showUserNotifDialog = false
                }
            }
        )
    }
}

@Composable
private fun GlobalMarginAndSyncCard(
    settings: AppSettings?,
    diamondPackages: List<DiamondPackage>,
    isBusy: Boolean,
    isSyncingPrices: Boolean,
    dateFmt: SimpleDateFormat,
    viewModel: AdminViewModel
) {
    var marginText by remember(settings?.globalMarginBdt) {
        mutableStateOf((settings?.globalMarginBdt ?: 0L).toString())
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassCard(borderColor = ElectricViolet.copy(alpha = 0.45f)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader("Global Extra Margin", "Final Price = BotX Customer Price + Margin", Icons.Rounded.PriceChange)
                HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))
                Text(
                    "Only packages with 'Individual Margin' turned OFF will recalculate automatically when you save this global margin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = marginText,
                    onValueChange = { marginText = it.filter(Char::isDigit).take(6) },
                    label = { Text("Global Extra Margin (BDT)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                GradientPrimaryButton(
                    text = "Save & Recalculate Prices",
                    loading = isBusy,
                    onClick = {
                        viewModel.updateGlobalMargin(
                            newMarginBdt = marginText.toLongOrNull() ?: 0L,
                            existingPackages = diamondPackages,
                            currentSettings = settings
                        )
                    },
                    modifier = Modifier.height(50.dp)
                )
            }
        }

        GlassCard(borderColor = AzureGlow.copy(alpha = 0.45f)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader("VertexBazaar API Sync", "Normal 'price' field ONLY (never reseller_price)", Icons.Rounded.Sync)
                HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))
                InfoRow("API Status", if (settings?.botxApiConfigured == true) "Connected" else "Setup Pending", if (settings?.botxApiConfigured == true) StatusApproved else StatusPending)
                InfoRow("Last Successful Sync", settings?.botxLastSyncAt?.toDate()?.let { dateFmt.format(it) } ?: "Never")
                InfoRow("Price Mode", settings?.botxPriceModeNote ?: "VertexBazaar customer 'price' field only", AzureGlow)
                Text(
                    settings?.botxLastSyncStatus ?: "Set VERTEXBAZAAR_API_KEY in Secret Manager & deploy Cloud Functions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedButton(
                    onClick = viewModel::syncBotxPrices,
                    enabled = !isSyncingPrices,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, tint = AzureGlow)
                    Text(if (isSyncingPrices) "  Syncing Prices..." else "  Sync Prices from VertexBazaar", color = AzureGlow)
                }
            }
        }
    }
}

@Composable
private fun DiamondPackageEditorDialog(
    pkg: DiamondPackage?,
    globalMarginBdt: Long,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Long, Long, Boolean, Long, String, Boolean, Long) -> Unit
) {
    var name by remember { mutableStateOf(pkg?.name ?: "") }
    var qty by remember { mutableStateOf((pkg?.diamondQuantity ?: 100L).toString()) }
    var basePrice by remember { mutableStateOf((pkg?.botxCustomerPriceBdt ?: 250L).toString()) }
    var useIndMargin by remember { mutableStateOf(pkg?.useIndividualMargin ?: false) }
    var indMargin by remember { mutableStateOf((pkg?.individualMarginBdt ?: 0L).toString()) }
    var code by remember { mutableStateOf(pkg?.botxProductCode ?: "") }
    var sort by remember { mutableStateOf((pkg?.sortOrder ?: 1L).toString()) }
    var active by remember { mutableStateOf(pkg?.active ?: true) }

    val parsedBase = basePrice.toLongOrNull() ?: 0L
    val effMargin = if (useIndMargin) (indMargin.toLongOrNull() ?: 0L) else globalMarginBdt
    val previewFinal = (parsedBase + effMargin).coerceAtLeast(1L)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        title = { Text(if (pkg == null) "New Diamond Package" else "Edit Diamond Package", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(80) }, label = { Text("Package Name") }, placeholder = { Text("e.g. 100 Diamonds") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(qty, { qty = it.filter(Char::isDigit).take(8) }, label = { Text("Diamonds") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(basePrice, { basePrice = it.filter(Char::isDigit).take(7) }, label = { Text("BotX Price (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Use Individual Margin", color = TextPrimary)
                    Switch(checked = useIndMargin, onCheckedChange = { useIndMargin = it })
                }
                if (useIndMargin) {
                    OutlinedTextField(indMargin, { indMargin = it.filter(Char::isDigit).take(6) }, label = { Text("Individual Margin (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
                InfoRow("Final Selling Price Preview", "৳$previewFinal", StatusApproved)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(code, { code = it.trim().take(48) }, label = { Text("BotX Code (opt)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(sort, { sort = it.filter(Char::isDigit).take(4) }, label = { Text("Sort") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.6f), singleLine = true)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active in Store", color = TextPrimary)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isBusy && name.trim().length >= 2 && (qty.toLongOrNull() ?: 0L) > 0L, onClick = {
                onSave(
                    name,
                    qty.toLongOrNull() ?: 0L,
                    parsedBase,
                    useIndMargin,
                    indMargin.toLongOrNull() ?: 0L,
                    code,
                    active,
                    sort.toLongOrNull() ?: 1L
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AdminSettingsEditorCard(settings: AppSettings?, isBusy: Boolean, viewModel: AdminViewModel) {
    var appName by remember(settings) { mutableStateOf(settings?.appName ?: "SOHAN DIAMOND STORE") }
    var ownerName by remember(settings) { mutableStateOf(settings?.ownerName ?: "MD SOHAN MONDOL") }
    var support by remember(settings) { mutableStateOf(settings?.supportContact ?: "") }
    var heartbeatSec by remember(settings) { mutableStateOf((settings?.heartbeatWindowSeconds ?: 120L).toString()) }
    var minVer by remember(settings) { mutableStateOf((settings?.minAppVersionCode ?: 1L).toString()) }
    var latestVer by remember(settings) { mutableStateOf((settings?.latestAppVersionCode ?: 1L).toString()) }
    var latestName by remember(settings) { mutableStateOf(settings?.latestAppVersionName ?: "1.0") }
    var updateUrl by remember(settings) { mutableStateOf(settings?.updateDownloadUrl ?: "") }
    var payInst by remember(settings) { mutableStateOf(settings?.paymentInstructions ?: "") }
    var maintMsg by remember(settings) { mutableStateOf(settings?.maintenanceMessage ?: "") }
    var maintMode by remember(settings) { mutableStateOf(settings?.maintenanceMode ?: false) }

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("System Settings", "Applied live to all user devices", Icons.Rounded.Settings)
            HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))
            OutlinedTextField(appName, { appName = it }, label = { Text("App Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(ownerName, { ownerName = it }, label = { Text("Owner Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(support, { support = it }, label = { Text("Support Contact") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(heartbeatSec, { heartbeatSec = it.filter(Char::isDigit) }, label = { Text("Heartbeat (s)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(minVer, { minVer = it.filter(Char::isDigit) }, label = { Text("Min Code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(latestVer, { latestVer = it.filter(Char::isDigit) }, label = { Text("Latest Code") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(latestName, { latestName = it }, label = { Text("Version Name") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            OutlinedTextField(updateUrl, { updateUrl = it }, label = { Text("APK Download URL (https://)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(payInst, { payInst = it }, label = { Text("Payment Instructions") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(maintMsg, { maintMsg = it }, label = { Text("Maintenance Message") }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Maintenance Mode", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Switch(checked = maintMode, onCheckedChange = { maintMode = it })
            }
            GradientPrimaryButton(
                text = "Save Settings",
                loading = isBusy,
                onClick = {
                    viewModel.saveSettings(
                        appName, ownerName, support, maintMode, maintMsg,
                        minVer.toLongOrNull() ?: 1L,
                        latestVer.toLongOrNull() ?: 1L,
                        latestName, updateUrl,
                        heartbeatSec.toLongOrNull() ?: 120L,
                        payInst
                    )
                },
                modifier = Modifier.height(50.dp)
            )
        }
    }
}

@Composable
private fun PlanEditorDialog(
    plan: SubscriptionPlan?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Long, Long, String, String, Boolean, Long) -> Unit
) {
    var name by remember { mutableStateOf(plan?.name ?: "") }
    var days by remember { mutableStateOf((plan?.durationDays ?: 30L).toString()) }
    var price by remember { mutableStateOf((plan?.priceBdt ?: 300L).toString()) }
    var sort by remember { mutableStateOf((plan?.sortOrder ?: 1L).toString()) }
    var desc by remember { mutableStateOf(plan?.description ?: "") }
    var features by remember { mutableStateOf(plan?.features?.joinToString(", ") ?: "BIGO LIVE & Lite Launcher, Dual Apps Setup") }
    var active by remember { mutableStateOf(plan?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        title = { Text(if (plan == null) "New Subscription Plan" else "Edit Plan", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(days, { days = it.filter(Char::isDigit) }, label = { Text("Days") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(price, { price = it.filter(Char::isDigit) }, label = { Text("BDT") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, singleLine = true)
                OutlinedTextField(features, { features = it }, label = { Text("Features (comma separated)") })
                OutlinedTextField(sort, { sort = it.filter(Char::isDigit) }, label = { Text("Sort Order") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active", color = TextPrimary)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isBusy && name.trim().length >= 2, onClick = {
                onSave(name, days.toLongOrNull() ?: 30L, price.toLongOrNull() ?: 0L, desc, features, active, sort.toLongOrNull() ?: 1L)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PaymentMethodEditorDialog(
    provider: PaymentProvider,
    existing: PaymentMethod?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Boolean) -> Unit
) {
    var label by remember { mutableStateOf(existing?.label?.ifBlank { provider.displayName } ?: provider.displayName) }
    var number by remember { mutableStateOf(existing?.accountNumber ?: "") }
    var type by remember { mutableStateOf(existing?.accountType ?: "Personal") }
    var instructions by remember { mutableStateOf(existing?.instructions ?: "Send Money and submit your TrxID.") }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        title = { Text("Configure ${provider.displayName}", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(label, { label = it }, label = { Text("Label") }, singleLine = true)
                OutlinedTextField(number, { number = it.take(30) }, label = { Text("Account Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                OutlinedTextField(type, { type = it }, label = { Text("Type (Personal/Agent)") }, singleLine = true)
                OutlinedTextField(instructions, { instructions = it }, label = { Text("Instructions") })
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active", color = TextPrimary)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isBusy && number.trim().length >= 5, onClick = {
                onSave(label, number, type, instructions, active)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AnnouncementDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPublish: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf("INFO") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        title = { Text("Publish Announcement", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = title == DIAMOND_TOPUP_NOTICE_TITLE,
                    onClick = {
                        title = DIAMOND_TOPUP_NOTICE_TITLE
                        message = DIAMOND_TOPUP_NOTICE_MESSAGE
                        severity = "INFO"
                    },
                    label = { Text("Fill Diamond Top-Up Notice") }
                )
                OutlinedTextField(title, { title = it.take(100) }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(message, { message = it.take(800) }, label = { Text("Message") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("INFO", "WARNING", "CRITICAL").forEach { s ->
                        FilterChip(selected = severity == s, onClick = { severity = s }, label = { Text(s) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isBusy && title.trim().length >= 2 && message.trim().length >= 2, onClick = {
                onPublish(title, message, severity)
            }) { Text("Publish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SendUserNotificationDialog(
    users: List<UserRecord>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSend: (String, String, String, NotificationCategory) -> Unit
) {
    var selectedUid by remember { mutableStateOf(users.firstOrNull()?.let { it.uid.ifBlank { it.id } } ?: "") }
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(NotificationCategory.INFO) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MidnightSurface,
        title = { Text("Send User Notification", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recipient", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(users, key = { it.id }) { u ->
                        val uid = u.uid.ifBlank { u.id }
                        FilterChip(
                            selected = selectedUid == uid,
                            onClick = { selectedUid = uid },
                            label = { Text(u.fullName.ifBlank { u.email.substringBefore("@") }) }
                        )
                    }
                }
                OutlinedTextField(title, { title = it.take(100) }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(message, { message = it.take(800) }, label = { Text("Message") })
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(NotificationCategory.entries) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isBusy && selectedUid.isNotBlank() && title.trim().length >= 2 && message.trim().length >= 2,
                onClick = { onSend(selectedUid, title, message, category) }
            ) { Text("Send") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
