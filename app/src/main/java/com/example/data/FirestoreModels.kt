package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AccountStatus(val displayLabel: String) {
    PENDING("Pending Review"),
    PAYMENT_PENDING("Payment Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    SUSPENDED("Suspended"),
    EXPIRED("Expired");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class SubscriptionStatus(val displayLabel: String) {
    NONE("No Plan"),
    PENDING("Pending Verification"),
    ACTIVE("Active"),
    EXPIRED("Expired"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): SubscriptionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class PaymentStatus(val displayLabel: String) {
    PENDING("Pending Verification"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class PaymentProvider(val displayName: String) {
    BKASH("bKash Personal"),
    NAGAD("Nagad Personal"),
    ROCKET("Rocket Personal");

    companion object {
        fun fromRaw(raw: String?): PaymentProvider =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BKASH
    }
}

enum class ShortcutMode(val label: String) {
    ORIGINAL("BIGO LIVE Original"),
    LITE("BIGO LIVE Lite"),
    WORK_PROFILE("Work Profile"),
    DUAL_APP("Dual Apps / Twin");

    companion object {
        fun fromRaw(raw: String?): ShortcutMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ORIGINAL
    }
}

@Keep
@IgnoreExtraProperties
data class UserRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val status: String = AccountStatus.PENDING.name,
    val statusReason: String = "",
    val profileComplete: Boolean = false,
    val activePlanId: String = "",
    val activePlanName: String = "",
    val subscriptionStartAt: Timestamp? = null,
    val subscriptionExpiryAt: Timestamp? = null,
    val subscriptionStatus: String = SubscriptionStatus.NONE.name,
    val lastDeviceModel: String = "",
    val lastAndroidVersion: String = "",
    val lastAppVersion: String = "",
    @ServerTimestamp val lastLoginAt: Timestamp? = null,
    @ServerTimestamp val lastHeartbeatAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun accountStatusEnum(): AccountStatus = AccountStatus.fromRaw(status)
    fun subscriptionStatusEnum(): SubscriptionStatus = SubscriptionStatus.fromRaw(subscriptionStatus)
}

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    @DocumentId val id: String = "",
    val name: String = "",
    val durationDays: Long = 30L,
    val priceBdt: Long = 0L,
    val currency: String = "BDT",
    val description: String = "",
    val features: List<String> = emptyList(),
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentMethod(
    @DocumentId val id: String = "",
    val provider: String = PaymentProvider.BKASH.name,
    val label: String = "",
    val accountNumber: String = "",
    val accountType: String = "Personal",
    val instructions: String = "",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun providerEnum(): PaymentProvider = PaymentProvider.fromRaw(provider)
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val planId: String = "",
    val planName: String = "",
    val durationDays: Long = 30L,
    val method: String = PaymentProvider.BKASH.name,
    val transactionId: String = "",
    val senderNumber: String = "",
    val amountBdt: Long = 0L,
    val status: String = PaymentStatus.PENDING.name,
    val adminNote: String = "",
    val reviewedBy: String = "",
    val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): PaymentStatus = PaymentStatus.fromRaw(status)
    fun providerEnum(): PaymentProvider = PaymentProvider.fromRaw(method)
}

@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val planId: String = "",
    val planName: String = "",
    val paymentId: String = "",
    val amountBdt: Long = 0L,
    val paymentStatus: String = "MANUAL",
    val status: String = "ACTIVE",
    val startAt: Timestamp? = null,
    val expiryAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = "INFO",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val appName: String = "SOHAN VIRTUAL SPACE",
    val ownerName: String = "MD SOHAN MONDOL",
    val supportContact: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val minAppVersionCode: Long = 1L,
    val latestAppVersionCode: Long = 1L,
    val latestAppVersionName: String = "1.0",
    val updateDownloadUrl: String = "",
    val heartbeatWindowSeconds: Long = 120L,
    val paymentInstructions: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AccountShortcut(
    @DocumentId val id: String = "",
    val label: String = "",
    val mode: String = ShortcutMode.ORIGINAL.name,
    val packageName: String = "sg.bigo.live",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun modeEnum(): ShortcutMode = ShortcutMode.fromRaw(mode)
}

const val HELP_CENTER_WHATSAPP_LOCAL = "01410590555"
const val HELP_CENTER_WHATSAPP_INTL = "8801410590555"
const val DIAMOND_TOPUP_NOTICE_TITLE = "বিগো লাইভ ডায়মন্ড টপ-আপ"
const val DIAMOND_TOPUP_NOTICE_MESSAGE =
    "বিগো লাইভে ডায়মন্ড টপ উপ করা হয়। টপ আপ করতে সরাসরি হেল্প সেন্টারে যোগাযোগ করুন। Whatsapp: 01410590555 লাইভ চ্যাট।"

enum class NotificationCategory(val label: String) {
    INFO("Info"),
    PAYMENT("Payment"),
    SUBSCRIPTION("Subscription"),
    TOPUP("Diamond Top-Up"),
    WARNING("Warning"),
    CRITICAL("Critical");

    companion object {
        fun fromRaw(raw: String?): NotificationCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = NotificationCategory.INFO.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): NotificationCategory = NotificationCategory.fromRaw(category)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
