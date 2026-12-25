package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HELP_CENTER_WHATSAPP_INTL
import com.example.data.HELP_CENTER_WHATSAPP_LOCAL
import com.example.ui.theme.AzureGlow
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.GlassCardSurface
import com.example.ui.theme.StatusApproved
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

fun openWhatsAppHelpChat(context: Context, onFeedback: (String) -> Unit) {
    val encodedText = Uri.encode("হ্যালো, বিগো লাইভ ডায়মন্ড টপ-আপ সম্পর্কে জানতে চাই।")
    val waUri = Uri.parse("https://wa.me/$HELP_CENTER_WHATSAPP_INTL?text=$encodedText")
    val intent = Intent(Intent.ACTION_VIEW, waUri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val opened = runCatching { context.startActivity(intent) }.isSuccess
    if (!opened) {
        copyWhatsAppNumber(context, onFeedback)
    }
}

fun copyWhatsAppNumber(context: Context, onFeedback: (String) -> Unit) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("WhatsApp Help Center", HELP_CENTER_WHATSAPP_LOCAL))
    onFeedback("WhatsApp নম্বর কপি করা হয়েছে: $HELP_CENTER_WHATSAPP_LOCAL")
}

@Composable
fun DiamondTopUpNoticeCard(
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val borderBrush = Brush.linearGradient(
        listOf(AzureGlow.copy(alpha = 0.85f), ElectricViolet.copy(alpha = 0.8f), StatusApproved.copy(alpha = 0.8f))
    )
    val surfaceBrush = Brush.linearGradient(
        listOf(
            Color(0xFF102435).copy(alpha = 0.94f),
            GlassCardSurface.copy(alpha = 0.96f),
            Color(0xFF0D2523).copy(alpha = 0.94f)
        )
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, borderBrush),
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .background(surfaceBrush)
                .padding(if (compact) 14.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 40.dp else 46.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(AzureGlow.copy(alpha = 0.28f), ElectricViolet.copy(alpha = 0.3f)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Diamond,
                        contentDescription = stringResource(R.string.diamond_topup_notice_title),
                        tint = AzureGlow,
                        modifier = Modifier.size(if (compact) 21.dp else 24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    StatusPill(
                        label = stringResource(R.string.diamond_topup_notice_badge),
                        tone = "INFO"
                    )
                    Text(
                        text = stringResource(R.string.diamond_topup_notice_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                }
            }

            Text(
                text = stringResource(R.string.diamond_topup_notice_body),
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary.copy(alpha = 0.92f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { openWhatsAppHelpChat(context, onFeedback) },
                    modifier = Modifier
                        .weight(1.45f)
                        .height(48.dp)
                        .testTag("whatsapp_live_chat_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusApproved,
                        contentColor = Color(0xFF031D15)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.whatsapp_live_chat),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { copyWhatsAppNumber(context, onFeedback) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_whatsapp_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, AzureGlow.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AzureGlow),
                    contentPadding = PaddingValues(horizontal = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.copy_whatsapp_number),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
            if (!compact) {
                Text(
                    text = "হেল্প সেন্টার WhatsApp: $HELP_CENTER_WHATSAPP_LOCAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}
