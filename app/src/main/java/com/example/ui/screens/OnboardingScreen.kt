package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UserRecord
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.LocalArtworkImage
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun OnboardingScreen(
    user: UserRecord,
    isBusy: Boolean,
    onSubmit: (fullName: String, mobileNumber: String) -> Unit,
    onSignOut: () -> Unit
) {
    var fullName by remember(user.fullName) { mutableStateOf(user.fullName) }
    var mobileNumber by remember(user.mobileNumber) { mutableStateOf(user.mobileNumber) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(MidnightSurface, ObsidianBlack))
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LocalArtworkImage(
                resId = R.drawable.img_launcher_icon_1798189404435,
                contentDescription = "Sohan Diamond Store Emblem",
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(20.dp))
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.complete_profile_title), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text(stringResource(R.string.complete_profile_subtitle), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text(
                    "একবার তথ্য দিলেই সাথে সাথে ডায়মন্ড অর্ডার করতে পারবেন — কোনো অ্যাডমিন অ্যাপ্রুভালের অপেক্ষা নেই।",
                    style = MaterialTheme.typography.bodySmall,
                    color = com.example.ui.theme.AzureGlow
                )
            }

            GlassCard(borderColor = ElectricViolet.copy(alpha = 0.45f)) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    OutlinedTextField(
                        value = user.email,
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        label = { Text("Verified Gmail Address") },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledBorderColor = SubtleBorder,
                            disabledTextColor = TextSecondary,
                            disabledLabelColor = TextSecondary,
                            disabledLeadingIconColor = ElectricViolet
                        )
                    )

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it.take(80); validationError = null },
                        label = { Text("Full Name") },
                        placeholder = { Text("e.g. Rahim Ahmed") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricViolet,
                            unfocusedBorderColor = SubtleBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    OutlinedTextField(
                        value = mobileNumber,
                        onValueChange = { mobileNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(20); validationError = null },
                        label = { Text("Mobile Number (bKash/Nagad/Rocket)") },
                        placeholder = { Text("e.g. 017XXXXXXXX") },
                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_mobile_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricViolet,
                            unfocusedBorderColor = SubtleBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )

                    if (validationError != null) {
                        Text(validationError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }

                    Spacer(Modifier.height(4.dp))

                    GradientPrimaryButton(
                        text = "Complete Registration",
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        loading = isBusy,
                        onClick = {
                            val cleanName = fullName.trim()
                            val cleanMobile = mobileNumber.trim()
                            when {
                                cleanName.length < 2 -> validationError = "Please enter your full name (at least 2 characters)."
                                cleanMobile.length < 6 -> validationError = "Please enter a valid mobile number."
                                else -> onSubmit(cleanName, cleanMobile)
                            }
                        },
                        modifier = Modifier.testTag("complete_registration_button")
                    )
                }
            }

            TextButton(onClick = onSignOut, modifier = Modifier.testTag("onboarding_sign_out")) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Switch Google Account")
            }
        }
    }
}
