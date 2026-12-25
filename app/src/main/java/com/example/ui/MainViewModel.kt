package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AccountShortcut
import com.example.data.AccountStatus
import com.example.data.Announcement
import com.example.data.AppSettings
import com.example.data.BigoLookupResult
import com.example.data.BotxCloudFunctionClient
import com.example.data.DeviceCompatInfo
import com.example.data.DiamondOrder
import com.example.data.DiamondPackage
import com.example.data.PaymentMethod
import com.example.data.PaymentProvider
import com.example.data.PaymentRecord
import com.example.data.ShortcutMode
import com.example.data.SohanRepository
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionRecord
import com.example.data.UiState
import com.example.data.UserNotification
import com.example.data.UserRecord
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: SohanRepository,
    val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String,
    private val deviceInfo: DeviceCompatInfo
) : ViewModel() {

    private var activeSessionId: String? = null
    private var heartbeatJob: Job? = null

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _heartbeatActive = MutableStateFlow(false)
    val heartbeatActive: StateFlow<Boolean> = _heartbeatActive.asStateFlow()

    private val _deviceCompat = MutableStateFlow(deviceInfo)
    val deviceCompat: StateFlow<DeviceCompatInfo> = _deviceCompat.asStateFlow()

    val userState: StateFlow<UiState<UserRecord?>> = repository.observeUser(currentUserId)
        .toUiState("Failed to load account status")

    val plansState: StateFlow<UiState<List<SubscriptionPlan>>> = repository.observePlans()
        .toUiState("Failed to load subscription plans")

    val paymentMethodsState: StateFlow<UiState<List<PaymentMethod>>> = repository.observePaymentMethods()
        .toUiState("Failed to load payment methods")

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> = repository.observeUserPayments(currentUserId)
        .toUiState("Failed to load payment history")

    val subscriptionsState: StateFlow<UiState<List<SubscriptionRecord>>> = repository.observeUserSubscriptions(currentUserId)
        .toUiState("Failed to load subscriptions")

    val announcementsState: StateFlow<UiState<List<Announcement>>> = repository.observeAnnouncements()
        .toUiState("Failed to load announcements")

    val settingsState: StateFlow<UiState<AppSettings?>> = repository.observeAppSettings()
        .toUiState("Failed to load settings")

    val shortcutsState: StateFlow<UiState<List<AccountShortcut>>> = repository.observeShortcuts(currentUserId)
        .toUiState("Failed to load shortcuts")

    val notificationsState: StateFlow<UiState<List<UserNotification>>> = repository.observeUserNotifications(currentUserId)
        .toUiState("Failed to load notifications")

    val diamondPackagesState: StateFlow<UiState<List<DiamondPackage>>> = repository.observeDiamondPackages()
        .toUiState("Failed to load diamond packages")

    val diamondOrdersState: StateFlow<UiState<List<DiamondOrder>>> = repository.observeUserDiamondOrders(currentUserId)
        .toUiState("Failed to load diamond orders")

    private val _bigoLookupResult = MutableStateFlow<BigoLookupResult?>(null)
    val bigoLookupResult: StateFlow<BigoLookupResult?> = _bigoLookupResult.asStateFlow()

    private val _isVerifyingBigo = MutableStateFlow(false)
    val isVerifyingBigo: StateFlow<Boolean> = _isVerifyingBigo.asStateFlow()

    init {
        bootstrapSession()
    }

    private fun <T> Flow<T>.toUiState(defaultError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, defaultError, root)
                emit(UiState.Error(friendlyFirestoreMessage(root)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun bootstrapSession() {
        viewModelScope.launch {
            val appVer = BuildConfig.VERSION_NAME
            val deviceLabel = "${deviceInfo.manufacturer} ${deviceInfo.model}"
            repository.ensureUserProfile(
                email = userEmail,
                displayName = userDisplayName,
                deviceInfo = deviceInfo,
                appVersionName = appVer
            ).onFailure { err ->
                _feedbackMessage.value = friendlyFirestoreMessage(err)
            }
            repository.syncDeviceInfo(deviceInfo, appVer)
            repository.startSession(
                userEmail = userEmail,
                userName = userDisplayName,
                deviceModel = deviceLabel,
                appVersionName = appVer
            ).onSuccess { sid ->
                activeSessionId = sid
                startHeartbeatLoop(sid, deviceLabel, appVer)
            }
        }
    }

    private fun startHeartbeatLoop(sessionId: String, deviceLabel: String, appVer: String) {
        heartbeatJob?.cancel()
        heartbeatJob = viewModelScope.launch {
            _heartbeatActive.value = true
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                val name = (userState.value as? UiState.Success)?.data?.fullName ?: userDisplayName
                val res = repository.sendHeartbeat(sessionId, name, deviceLabel, appVer)
                _heartbeatActive.value = res.isSuccess
            }
        }
    }

    fun refreshDeviceCompat(updated: DeviceCompatInfo) {
        _deviceCompat.value = updated
        viewModelScope.launch {
            repository.syncDeviceInfo(updated, BuildConfig.VERSION_NAME)
        }
    }

    fun completeRegistration(fullName: String, mobileNumber: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.completeRegistration(fullName, mobileNumber)
                .onSuccess { _feedbackMessage.value = "রেজিস্ট্রেশন সম্পন্ন! এখন সরাসরি ডায়মন্ড অর্ডার করতে পারবেন।" }
                .onFailure { err -> _feedbackMessage.value = friendlyFirestoreMessage(err) }
            _isBusy.value = false
        }
    }

    fun submitPayment(
        user: UserRecord,
        plan: SubscriptionPlan,
        method: PaymentProvider,
        transactionId: String,
        senderNumber: String,
        amountBdt: Long,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val isCurrentlyActive = isSubscriptionCurrentlyActive(user)
            repository.submitPayment(
                user = user,
                plan = plan,
                method = method,
                transactionId = transactionId,
                senderNumber = senderNumber,
                amountBdt = amountBdt,
                shouldMarkUserPending = !isCurrentlyActive
            ).onSuccess {
                _feedbackMessage.value = "Payment submitted! Waiting for admin verification."
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message?.takeIf { it.isNotBlank() } ?: friendlyFirestoreMessage(err)
            }
            _isBusy.value = false
        }
    }

    fun addShortcut(label: String, mode: ShortcutMode, packageName: String, note: String, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addShortcut(label, mode, packageName, note)
                .onSuccess {
                    _feedbackMessage.value = "Shortcut saved."
                    onDone()
                }
                .onFailure { err -> _feedbackMessage.value = friendlyFirestoreMessage(err) }
            _isBusy.value = false
        }
    }

    fun deleteShortcut(shortcutId: String) {
        viewModelScope.launch {
            repository.deleteShortcut(shortcutId)
                .onSuccess { _feedbackMessage.value = "Shortcut removed." }
                .onFailure { err -> _feedbackMessage.value = friendlyFirestoreMessage(err) }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
                .onFailure { err -> _feedbackMessage.value = friendlyFirestoreMessage(err) }
        }
    }

    fun markAllNotificationsRead(unreadPersonalIds: List<String>) {
        if (unreadPersonalIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadPersonalIds)
                .onFailure { err -> _feedbackMessage.value = friendlyFirestoreMessage(err) }
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            repository.deleteNotification(notificationId)
                .onSuccess { _feedbackMessage.value = "নোটিফিকেশন মুছে ফেলা হয়েছে।" }
                .onFailure { err -> _feedbackMessage.value = friendlyFirestoreMessage(err) }
        }
    }

    fun verifyBigoId(bigoId: String, productId: String = "") {
        val clean = bigoId.trim()
        if (clean.length < 2) {
            _feedbackMessage.value = "সঠিক BIGO ID লিখুন।"
            return
        }
        viewModelScope.launch {
            _isVerifyingBigo.value = true
            _bigoLookupResult.value = BotxCloudFunctionClient.verifyBigoId(clean, productId)
            _isVerifyingBigo.value = false
        }
    }

    fun clearBigoLookup() {
        _bigoLookupResult.value = null
    }

    fun createDiamondOrder(
        user: UserRecord,
        pkg: DiamondPackage,
        globalMarginBdt: Long,
        bigoId: String,
        paymentMethod: PaymentProvider,
        transactionId: String,
        senderNumber: String,
        paidAmountBdt: Long,
        submitPaymentNow: Boolean,
        onSuccess: () -> Unit
    ) {
        voidUserAndMargin(user, globalMarginBdt)
        viewModelScope.launch {
            _isBusy.value = true
            BotxCloudFunctionClient.createVerifiedDiamondOrder(
                packageId = pkg.id,
                bigoId = bigoId,
                paymentMethod = paymentMethod,
                transactionId = transactionId,
                senderNumber = senderNumber,
                paidAmountBdt = paidAmountBdt,
                submitPaymentNow = submitPaymentNow
            ).onSuccess {
                _bigoLookupResult.value = null
                _feedbackMessage.value = if (submitPaymentNow) {
                    "অর্ডার সাবমিট হয়েছে! অ্যাডমিন পেমেন্ট যাচাই করে ডায়মন্ড পাঠাবেন।"
                } else {
                    "অর্ডার তৈরি হয়েছে। পেমেন্ট করে My Orders থেকে TrxID দিন।"
                }
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message?.takeIf { it.isNotBlank() } ?: friendlyFirestoreMessage(err)
            }
            _isBusy.value = false
        }
    }

    private fun voidUserAndMargin(user: UserRecord, globalMarginBdt: Long) {
        // Server reads authoritative user profile and margin snapshot directly from Firestore.
        user.id; globalMarginBdt
    }

    fun submitOrderPaymentProof(
        orderId: String,
        paymentMethod: PaymentProvider,
        transactionId: String,
        senderNumber: String,
        paidAmountBdt: Long,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitOrderPaymentProof(
                orderId = orderId,
                paymentMethod = paymentMethod,
                transactionId = transactionId,
                senderNumber = senderNumber,
                paidAmountBdt = paidAmountBdt
            ).onSuccess {
                _feedbackMessage.value = "পেমেন্ট তথ্য জমা হয়েছে! অ্যাডমিন যাচাই করে ডায়মন্ড পাঠাবেন।"
                onSuccess()
            }.onFailure { err ->
                _feedbackMessage.value = err.message?.takeIf { it.isNotBlank() } ?: friendlyFirestoreMessage(err)
            }
            _isBusy.value = false
        }
    }

    suspend fun endActiveSessionBeforeSignOut() {
        heartbeatJob?.cancel()
        _heartbeatActive.value = false
        repository.endSession(activeSessionId)
        activeSessionId = null
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showMessage(message: String) {
        _feedbackMessage.value = message
    }

    override fun onCleared() {
        heartbeatJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val TAG = "MainVM"
        private const val HEARTBEAT_INTERVAL_MS = 45_000L

        fun isSubscriptionCurrentlyActive(user: UserRecord?): Boolean {
            if (user == null) return false
            if (user.accountStatusEnum() != AccountStatus.APPROVED) return false
            val expiry = user.subscriptionExpiryAt?.toDate()?.time ?: return false
            return user.subscriptionStatus.equals("ACTIVE", ignoreCase = true) && expiry > System.currentTimeMillis()
        }

        fun remainingDays(user: UserRecord?): Long {
            val expiry = user?.subscriptionExpiryAt?.toDate()?.time ?: return 0L
            val diff = expiry - System.currentTimeMillis()
            if (diff <= 0L) return 0L
            return ((diff + 86_399_999L) / 86_400_000L)
        }
    }
}
