package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountStatus
import com.example.data.AdminActivityLog
import com.example.data.AdminRepository
import com.example.data.Announcement
import com.example.data.AppSettings
import com.example.data.BotxCloudFunctionClient
import com.example.data.DiamondOrder
import com.example.data.DiamondOrderStatus
import com.example.data.DiamondPackage
import com.example.data.LoginSessionRecord
import com.example.data.NotificationCategory
import com.example.data.PaymentMethod
import com.example.data.PaymentProvider
import com.example.data.PaymentRecord
import com.example.data.SubscriptionPlan
import com.example.data.UiState
import com.example.data.UserRecord
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: AdminRepository
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    val usersState: StateFlow<UiState<List<UserRecord>>> =
        repository.observeAllUsers().toUiState("Failed to load users")

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        repository.observeAllPayments().toUiState("Failed to load payments")

    val sessionsState: StateFlow<UiState<List<LoginSessionRecord>>> =
        repository.observeAllSessions().toUiState("Failed to load sessions")

    val plansState: StateFlow<UiState<List<SubscriptionPlan>>> =
        repository.observeAllPlans().toUiState("Failed to load plans")

    val methodsState: StateFlow<UiState<List<PaymentMethod>>> =
        repository.observeAllPaymentMethods().toUiState("Failed to load payment methods")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        repository.observeAllAnnouncements().toUiState("Failed to load announcements")

    val settingsState: StateFlow<UiState<AppSettings?>> =
        repository.observeSettings().toUiState("Failed to load settings")

    val logsState: StateFlow<UiState<List<AdminActivityLog>>> =
        repository.observeAuditLogs().toUiState("Failed to load audit logs")

    val diamondPackagesState: StateFlow<UiState<List<DiamondPackage>>> =
        repository.observeAllDiamondPackages().toUiState("Failed to load diamond packages")

    val diamondOrdersState: StateFlow<UiState<List<DiamondOrder>>> =
        repository.observeAllDiamondOrders().toUiState("Failed to load diamond orders")

    private val _isSyncingPrices = MutableStateFlow(false)
    val isSyncingPrices: StateFlow<Boolean> = _isSyncingPrices.asStateFlow()

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w("AdminVM", label, root)
                emit(UiState.Error(friendlyFirestoreMessage(root)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun launchOp(successMsg: String, block: suspend () -> Result<Unit>, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            block()
                .onSuccess {
                    _feedback.value = successMsg
                    onDone()
                }
                .onFailure { err ->
                    _feedback.value = err.message?.takeIf { it.isNotBlank() } ?: friendlyFirestoreMessage(err)
                }
            _isBusy.value = false
        }
    }

    fun initializeDefaults() = launchOp(
        "Defaults initialized! Update your real bKash/Nagad/Rocket numbers in Manage.",
        { repository.initializeDefaults() }
    )

    fun approvePayment(payment: PaymentRecord, user: UserRecord?, note: String) = launchOp(
        "Payment approved & subscription activated!",
        { repository.approvePayment(payment, user, note) }
    )

    fun rejectPayment(payment: PaymentRecord, user: UserRecord?, reason: String) = launchOp(
        "Payment rejected.",
        { repository.rejectPayment(payment, user, reason) }
    )

    fun setUserStatus(uid: String, status: AccountStatus, reason: String) = launchOp(
        "User status updated to ${status.name}.",
        { repository.setUserStatus(uid, status, reason) }
    )

    fun extendUser(user: UserRecord, days: Long) = launchOp(
        "Subscription extended by $days days.",
        { repository.extendUserSubscription(user, days) }
    )

    fun deleteUser(uid: String, onDone: () -> Unit) = launchOp(
        "User deleted.",
        { repository.deleteUser(uid) },
        onDone = onDone
    )

    fun savePlan(
        existingId: String?,
        name: String,
        durationDays: Long,
        priceBdt: Long,
        description: String,
        featuresCsv: String,
        active: Boolean,
        sortOrder: Long,
        onDone: () -> Unit
    ) = launchOp(
        "Plan saved.",
        { repository.savePlan(existingId, name, durationDays, priceBdt, description, featuresCsv, active, sortOrder) },
        onDone = onDone
    )

    fun deletePlan(planId: String) = launchOp(
        "Plan deleted.",
        { repository.deletePlan(planId) }
    )

    fun savePaymentMethod(
        provider: PaymentProvider,
        label: String,
        accountNumber: String,
        accountType: String,
        instructions: String,
        active: Boolean,
        isExisting: Boolean,
        onDone: () -> Unit
    ) = launchOp(
        "${provider.displayName} saved.",
        { repository.savePaymentMethod(provider, label, accountNumber, accountType, instructions, active, isExisting) },
        onDone = onDone
    )

    fun publishAnnouncement(title: String, message: String, severity: String, onDone: () -> Unit) = launchOp(
        "Announcement published!",
        { repository.publishAnnouncement(title, message, severity) },
        onDone = onDone
    )

    fun toggleAnnouncement(id: String, active: Boolean) = launchOp(
        if (active) "Announcement shown." else "Announcement hidden.",
        { repository.toggleAnnouncement(id, active) }
    )

    fun deleteAnnouncement(id: String) = launchOp(
        "Announcement removed.",
        { repository.deleteAnnouncement(id) }
    )

    fun sendUserNotification(
        targetUid: String,
        title: String,
        message: String,
        category: NotificationCategory,
        onDone: () -> Unit
    ) = launchOp(
        "Notification sent to user!",
        { repository.sendUserNotification(targetUid, title, message, category) },
        onDone = onDone
    )

    fun saveDiamondPackage(
        existingId: String?,
        name: String,
        diamondQuantity: Long,
        botxCustomerPriceBdt: Long,
        useIndividualMargin: Boolean,
        individualMarginBdt: Long,
        globalMarginBdt: Long,
        botxProductCode: String,
        active: Boolean,
        sortOrder: Long,
        onDone: () -> Unit
    ) = launchOp(
        "Diamond package saved!",
        {
            repository.saveDiamondPackage(
                existingId, name, diamondQuantity, botxCustomerPriceBdt,
                useIndividualMargin, individualMarginBdt, globalMarginBdt,
                botxProductCode, active, sortOrder
            )
        },
        onDone = onDone
    )

    fun toggleDiamondPackage(packageId: String, active: Boolean) = launchOp(
        if (active) "Package activated." else "Package deactivated.",
        { repository.toggleDiamondPackage(packageId, active) }
    )

    fun deleteDiamondPackage(packageId: String) = launchOp(
        "Diamond package deleted.",
        { repository.deleteDiamondPackage(packageId) }
    )

    fun updateGlobalMargin(
        newMarginBdt: Long,
        existingPackages: List<DiamondPackage>,
        currentSettings: AppSettings?,
        onDone: () -> Unit = {}
    ) = launchOp(
        "Global extra margin updated to ৳$newMarginBdt!",
        { repository.updateGlobalMarginAndRecalculate(newMarginBdt, existingPackages, currentSettings) },
        onDone = onDone
    )

    fun updateDiamondOrderStatus(
        orderId: String,
        newStatus: DiamondOrderStatus,
        adminNote: String,
        rejectionReason: String,
        onDone: () -> Unit = {}
    ) = launchOp(
        "Order marked as ${newStatus.displayLabel}.",
        { repository.updateDiamondOrderStatus(orderId, newStatus, adminNote, rejectionReason) },
        onDone = onDone
    )

    fun syncBotxPrices() {
        viewModelScope.launch {
            _isSyncingPrices.value = true
            val result = BotxCloudFunctionClient.syncBotxPrices()
            _feedback.value = result.message
            _isSyncingPrices.value = false
        }
    }

    fun saveSettings(
        appName: String,
        ownerName: String,
        supportContact: String,
        maintenanceMode: Boolean,
        maintenanceMessage: String,
        minAppVersionCode: Long,
        latestAppVersionCode: Long,
        latestAppVersionName: String,
        updateDownloadUrl: String,
        heartbeatWindowSeconds: Long,
        paymentInstructions: String
    ) = launchOp(
        "System settings saved!",
        {
            repository.saveSettings(
                appName, ownerName, supportContact, maintenanceMode, maintenanceMessage,
                minAppVersionCode, latestAppVersionCode, latestAppVersionName,
                updateDownloadUrl, heartbeatWindowSeconds, paymentInstructions
            )
        }
    )

    fun clearFeedback() {
        _feedback.value = null
    }

    companion object {
        fun isUserOnline(user: UserRecord, windowSeconds: Long): Boolean {
            val hb = user.lastHeartbeatAt?.toDate()?.time ?: return false
            val windowMs = windowSeconds.coerceAtLeast(30L) * 1000L
            return System.currentTimeMillis() - hb <= windowMs
        }

        fun isSubscriptionActive(user: UserRecord): Boolean {
            val exp = user.subscriptionExpiryAt?.toDate()?.time ?: return false
            return user.accountStatusEnum() == AccountStatus.APPROVED &&
                user.subscriptionStatus.equals("ACTIVE", ignoreCase = true) &&
                exp > System.currentTimeMillis()
        }
    }
}
