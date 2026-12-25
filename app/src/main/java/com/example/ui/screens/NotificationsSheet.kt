package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Announcement
import com.example.data.LocalNotificationHelper
import com.example.data.NotificationCategory
import com.example.data.UserNotification
import com.example.ui.components.DiamondTopUpNoticeCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassCardSurface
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

private sealed interface FeedNotificationItem {
    val key: String
    val timestampMs: Long
    val unread: Boolean

    data class Personal(val data: UserNotification) : FeedNotificationItem {
        override val key: String = "p_${data.id}"
        override val timestampMs: Long = data.createdAt?.toDate()?.time ?: 0L
        override val unread: Boolean = !data.read
    }

    data class Broadcast(val data: Announcement, val isRead: Boolean) : FeedNotificationItem {
        override val key: String = "a_${data.id}"
        override val timestampMs: Long = data.createdAt?.toDate()?.time ?: 0L
        override val unread: Boolean = !isRead
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    personalNotifications: List<UserNotification>,
    announcements: List<Announcement>,
    readAnnouncementIds: Set<String>,
    onDismiss: () -> Unit,
    onMarkPersonalRead: (String) -> Unit,
    onMarkAnnouncementRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeletePersonal: (String) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    var hasOsPermission by remember {
        mutableStateOf(LocalNotificationHelper.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasOsPermission = granted
        if (granted) {
            LocalNotificationHelper.ensureChannel(context)
            onFeedback("ডিভাইস নোটিফিকেশন অ্যালার্ট চালু করা হয়েছে!")
        } else {
            onFeedback("নোটিফিকেশন পারমিশন দেওয়া হয়নি। অ্যাপের ভেতরে সব আপডেট দেখতে পারবেন।")
        }
    }

    val feedItems = remember(personalNotifications, announcements, readAnnouncementIds) {
        val personal = personalNotifications.map { FeedNotificationItem.Personal(it) }
        val broadcasts = announcements.map {
            FeedNotificationItem.Broadcast(it, isRead = it.id in readAnnouncementIds)
        }
        (personal + broadcasts).sortedByDescending { it.timestampMs }
    }

    val unreadCount = feedItems.count { it.unread }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(ElectricViolet.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = AzureGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.notifications_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        if (unreadCount > 0) {
                            Text(
                                text = "$unreadCount টি অপঠিত নোটিফিকেশন",
                                style = MaterialTheme.typography.labelSmall,
                                color = AzureGlow
                            )
                        }
                    }
                }
                if (unreadCount > 0) {
                    TextButton(
                        onClick = onMarkAllRead,
                        modifier = Modifier.testTag("notifications_mark_all_read_button")
                    ) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.notifications_mark_all_read))
                    }
                }
            }

            // OS Notification Permission Banner
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (hasOsPermission) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(stringResource(R.string.notifications_alerts_enabled), "ONLINE")
                    }
                } else {
                    OutlinedButton(
                        onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("enable_os_notifications_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AzureGlow.copy(alpha = 0.55f))
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.notifications_enable_alerts))
                    }
                }
            }

            HorizontalDivider(color = SubtleBorder.copy(alpha = 0.6f))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                // Always-visible Help Center Diamond Top-Up Notice
                item(key = "pinned_diamond_topup") {
                    DiamondTopUpNoticeCard(onFeedback = onFeedback, compact = true)
                }

                if (feedItems.isEmpty()) {
                    item(key = "empty_notifications") {
                        EmptyStateCard(
                            icon = Icons.Rounded.Notifications,
                            title = stringResource(R.string.notifications_empty_title),
                            message = stringResource(R.string.notifications_empty_body)
                        )
                    }
                } else {
                    items(feedItems, key = { it.key }) { item ->
                        when (item) {
                            is FeedNotificationItem.Personal -> {
                                val n = item.data
                                val (icon, accent) = categoryStyle(n.categoryEnum())
                                NotificationRowCard(
                                    title = n.title,
                                    message = n.message,
                                    badgeLabel = n.categoryEnum().label,
                                    timestampText = n.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "এখন",
                                    icon = icon,
                                    accent = accent,
                                    unread = !n.read,
                                    onTap = { if (!n.read) onMarkPersonalRead(n.id) },
                                    onDelete = { onDeletePersonal(n.id) }
                                )
                            }
                            is FeedNotificationItem.Broadcast -> {
                                val a = item.data
                                val (icon, accent) = when (a.severity.uppercase()) {
                                    "CRITICAL" -> Icons.Rounded.ErrorOutline to StatusRejected
                                    "WARNING" -> Icons.Rounded.WarningAmber to StatusPending
                                    else -> Icons.Rounded.Campaign to AzureGlow
                                }
                                NotificationRowCard(
                                    title = a.title,
                                    message = a.message,
                                    badgeLabel = "নোটিশ",
                                    timestampText = a.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "লাইভ",
                                    icon = icon,
                                    accent = accent,
                                    unread = !item.isRead,
                                    onTap = { if (!item.isRead) onMarkAnnouncementRead(a.id) },
                                    onDelete = null
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun categoryStyle(category: NotificationCategory): Pair<ImageVector, Color> = when (category) {
    NotificationCategory.PAYMENT -> Icons.Rounded.Payments to StatusApproved
    NotificationCategory.SUBSCRIPTION -> Icons.Rounded.VerifiedUser to ElectricViolet
    NotificationCategory.TOPUP -> Icons.Rounded.Diamond to AzureGlow
    NotificationCategory.WARNING -> Icons.Rounded.WarningAmber to StatusPending
    NotificationCategory.CRITICAL -> Icons.Rounded.ErrorOutline to StatusRejected
    NotificationCategory.INFO -> Icons.Rounded.CheckCircle to AzureGlow
}

@Composable
private fun NotificationRowCard(
    title: String,
    message: String,
    badgeLabel: String,
    timestampText: String,
    icon: ImageVector,
    accent: Color,
    unread: Boolean,
    onTap: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val border = if (unread) accent.copy(alpha = 0.65f) else SubtleBorder.copy(alpha = 0.55f)
    val bg = if (unread) accent.copy(alpha = 0.12f) else GlassCardSurface.copy(alpha = 0.72f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onTap() },
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = badgeLabel, tint = accent, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (unread) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(AzureGlow)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(badgeLabel, style = MaterialTheme.typography.labelSmall, color = accent)
                }
                Text(message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(timestampText, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete notification",
                        tint = TextMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
