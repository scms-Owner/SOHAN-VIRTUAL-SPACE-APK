package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SohanRepository(
    private val db: FirebaseFirestore
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    private fun sanitizeId(raw: String, maxLen: Int = 60): String {
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .trim('_')
            .ifBlank { "device" }
            .take(maxLen)
    }

    fun observeUser(userId: String): Flow<UserRecord?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { e -> logStreamError(e, OperationType.GET, "users/$userId", userId); throw e }

    fun observePlans(): Flow<List<SubscriptionPlan>> =
        db.collection("subscription_plans")
            .snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.active }
                    .sortedBy { it.sortOrder }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "subscription_plans", null); throw e }

    fun observePaymentMethods(): Flow<List<PaymentMethod>> =
        db.collection("payment_methods")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentMethod::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "payment_methods", null); throw e }

    fun observeUserPayments(userId: String): Flow<List<PaymentRecord>> =
        db.collection("payments")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "payments", userId); throw e }

    fun observeUserSubscriptions(userId: String): Flow<List<SubscriptionRecord>> =
        db.collection("subscriptions")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "subscriptions", userId); throw e }

    fun observeAnnouncements(): Flow<List<Announcement>> =
        db.collection("announcements")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "announcements", null); throw e }

    fun observeAppSettings(): Flow<AppSettings?> =
        db.collection("app_settings").document("global")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { e -> logStreamError(e, OperationType.GET, "app_settings/global", null); throw e }

    fun observeShortcuts(userId: String): Flow<List<AccountShortcut>> =
        db.collection("users").document(userId).collection("shortcuts")
            .snapshots()
            .map { snap ->
                snap.toObjects(AccountShortcut::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "users/$userId/shortcuts", userId); throw e }

    fun observeUserNotifications(userId: String): Flow<List<UserNotification>> =
        db.collection("users").document(userId).collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "users/$userId/notifications", userId); throw e }

    fun observeDiamondPackages(): Flow<List<DiamondPackage>> =
        db.collection("diamond_packages")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(DiamondPackage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "diamond_packages", null); throw e }

    fun observeUserDiamondOrders(userId: String): Flow<List<DiamondOrder>> =
        db.collection("diamond_orders")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(DiamondOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "diamond_orders", userId); throw e }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String?) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val currentUid = auth.currentUser?.uid
        if (currentUid != null && (expectedUid == null || expectedUid == currentUid)) {
            handleFirestoreError(firestoreError ?: error, op, path)
        }
    }

    suspend fun ensureUserProfile(
        email: String,
        displayName: String,
        deviceInfo: DeviceCompatInfo,
        appVersionName: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val modelText = "${deviceInfo.manufacturer} ${deviceInfo.model}".take(120)
            val androidText = "Android ${deviceInfo.androidVersion}".take(40)
            val appVer = appVersionName.take(40)
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { email.substringBefore("@") }.take(80)
                val safeEmail = email.trim().ifBlank { "user@gmail.com" }.take(120)
                val payload = mapOf(
                    "uid" to uid,
                    "fullName" to safeName,
                    "email" to safeEmail,
                    "mobileNumber" to "",
                    "status" to AccountStatus.APPROVED.name,
                    "statusReason" to "",
                    "profileComplete" to false,
                    "activePlanId" to "",
                    "activePlanName" to "",
                    "subscriptionStatus" to SubscriptionStatus.NONE.name,
                    "lastDeviceModel" to modelText,
                    "lastAndroidVersion" to androidText,
                    "lastAppVersion" to appVer,
                    "lastLoginAt" to FieldValue.serverTimestamp(),
                    "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "lastDeviceModel" to modelText,
                        "lastAndroidVersion" to androidText,
                        "lastAppVersion" to appVer,
                        "lastLoginAt" to FieldValue.serverTimestamp(),
                        "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun completeRegistration(fullName: String, mobileNumber: String): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanMobile = mobileNumber.trim()
            require(cleanName.length in 2..80) { "Full name must be between 2 and 80 characters." }
            require(cleanMobile.length in 6..20) { "Please enter a valid mobile number (6–20 digits)." }
            docPath = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "fullName" to cleanName,
                    "mobileNumber" to cleanMobile,
                    "profileComplete" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncDeviceInfo(deviceInfo: DeviceCompatInfo, appVersionName: String): Result<Unit> {
        var docPath = "user_devices/unknown"
        var currentOp = OperationType.GET
        return try {
            val uid = requireUserId()
            val deviceId = "${sanitizeId(uid, 64)}_${sanitizeId(deviceInfo.model, 48)}"
            docPath = "user_devices/$deviceId"
            val docRef = db.collection("user_devices").document(deviceId)
            val snap = docRef.get().await()
            currentOp = OperationType.WRITE
            val modelText = "${deviceInfo.manufacturer} ${deviceInfo.model}".take(120)
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "deviceModel" to modelText,
                    "manufacturer" to deviceInfo.manufacturer.take(80),
                    "androidVersion" to deviceInfo.androidVersion.take(40),
                    "sdkInt" to deviceInfo.sdkInt.toLong(),
                    "appVersion" to appVersionName.take(40),
                    "workProfileSupported" to deviceInfo.workProfileSupported,
                    "dualAppBrand" to deviceInfo.dualAppBrand.take(80),
                    "bigoInstalled" to deviceInfo.bigoInstalled,
                    "bigoLiteInstalled" to deviceInfo.bigoLiteInstalled,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                currentOp = OperationType.UPDATE
                docRef.update(
                    mapOf(
                        "deviceModel" to modelText,
                        "manufacturer" to deviceInfo.manufacturer.take(80),
                        "androidVersion" to deviceInfo.androidVersion.take(40),
                        "sdkInt" to deviceInfo.sdkInt.toLong(),
                        "appVersion" to appVersionName.take(40),
                        "workProfileSupported" to deviceInfo.workProfileSupported,
                        "dualAppBrand" to deviceInfo.dualAppBrand.take(80),
                        "bigoInstalled" to deviceInfo.bigoInstalled,
                        "bigoLiteInstalled" to deviceInfo.bigoLiteInstalled,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, currentOp, docPath)
            Result.failure(e)
        }
    }

    suspend fun startSession(
        userEmail: String,
        userName: String,
        deviceModel: String,
        appVersionName: String
    ): Result<String> {
        val sessionId = "sess_${UUID.randomUUID().toString().replace("-", "").take(24)}"
        val docPath = "login_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "userId" to uid,
                "userEmail" to userEmail.take(120),
                "userName" to userName.ifBlank { "Member" }.take(80),
                "deviceModel" to deviceModel.take(120),
                "appVersion" to appVersionName.take(40),
                "active" to true,
                "startedAt" to FieldValue.serverTimestamp(),
                "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("login_sessions").document(sessionId).set(payload).await()
            Result.success(sessionId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendHeartbeat(
        sessionId: String?,
        userName: String,
        deviceModel: String,
        appVersionName: String
    ): Result<Unit> {
        var docPath = "users/heartbeat"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            db.collection("users").document(uid).update(
                mapOf(
                    "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                    "lastDeviceModel" to deviceModel.take(120),
                    "lastAppVersion" to appVersionName.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!sessionId.isNullOrBlank()) {
                docPath = "login_sessions/$sessionId"
                db.collection("login_sessions").document(sessionId).update(
                    mapOf(
                        "userName" to userName.ifBlank { "Member" }.take(80),
                        "deviceModel" to deviceModel.take(120),
                        "appVersion" to appVersionName.take(40),
                        "active" to true,
                        "lastHeartbeatAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun endSession(sessionId: String?): Result<Unit> {
        if (sessionId.isNullOrBlank()) return Result.success(Unit)
        val docPath = "login_sessions/$sessionId"
        return try {
            requireUserId()
            db.collection("login_sessions").document(sessionId).update(
                mapOf(
                    "active" to false,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitPayment(
        user: UserRecord,
        plan: SubscriptionPlan,
        method: PaymentProvider,
        transactionId: String,
        senderNumber: String,
        amountBdt: Long,
        shouldMarkUserPending: Boolean
    ): Result<Unit> {
        val docPath = "payments"
        return try {
            val uid = requireUserId()
            val cleanTrx = transactionId.trim().uppercase()
            val cleanSender = senderNumber.trim()
            require(cleanTrx.length in 4..64) { "Transaction ID must be 4–64 characters." }
            require(cleanSender.length in 6..20) { "Sender number must be 6–20 digits." }
            require(amountBdt in 1L..1_000_000L) { "Payment amount must be greater than 0." }
            require(plan.id.isNotBlank()) { "Please select a valid subscription plan." }

            val paymentRef = db.collection("payments").document()
            val paymentPayload = mapOf(
                "userId" to uid,
                "userName" to user.fullName.ifBlank { user.email.substringBefore("@") }.take(80),
                "userEmail" to user.email.take(120),
                "planId" to plan.id.take(128),
                "planName" to plan.name.take(80),
                "durationDays" to plan.durationDays,
                "method" to method.name,
                "transactionId" to cleanTrx,
                "senderNumber" to cleanSender,
                "amountBdt" to amountBdt,
                "status" to PaymentStatus.PENDING.name,
                "adminNote" to "",
                "reviewedBy" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(paymentRef, paymentPayload)
            if (shouldMarkUserPending && user.accountStatusEnum() != AccountStatus.SUSPENDED) {
                val userRef = db.collection("users").document(uid)
                batch.update(
                    userRef,
                    mapOf(
                        "status" to AccountStatus.PAYMENT_PENDING.name,
                        "subscriptionStatus" to SubscriptionStatus.PENDING.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addShortcut(
        label: String,
        mode: ShortcutMode,
        packageName: String,
        note: String
    ): Result<Unit> {
        var docPath = "users/unknown/shortcuts"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim()
            require(cleanLabel.length in 1..60) { "Label must be 1–60 characters." }
            val ref = db.collection("users").document(uid).collection("shortcuts").document()
            docPath = ref.path
            val payload = mapOf(
                "label" to cleanLabel,
                "mode" to mode.name,
                "packageName" to packageName.trim().take(120),
                "note" to note.trim().take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteShortcut(shortcutId: String): Result<Unit> {
        var docPath = "users/unknown/shortcuts/$shortcutId"
        return try {
            val uid = requireUserId()
            require(shortcutId.isNotBlank()) { "Invalid shortcut ID." }
            val ref = db.collection("users").document(uid).collection("shortcuts").document(shortcutId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var docPath = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            require(notificationId.isNotBlank()) { "Invalid notification ID." }
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        if (unreadIds.isEmpty()) return Result.success(Unit)
        var docPath = "users/unknown/notifications"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/notifications"
            val col = db.collection("users").document(uid).collection("notifications")
            val batch = db.batch()
            unreadIds.take(400).forEach { id ->
                if (id.isNotBlank()) {
                    batch.update(
                        col.document(id),
                        mapOf(
                            "read" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        var docPath = "users/unknown/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            require(notificationId.isNotBlank()) { "Invalid notification ID." }
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createDiamondOrder(
        user: UserRecord,
        pkg: DiamondPackage,
        globalMarginBdt: Long,
        bigoId: String,
        paymentMethod: PaymentProvider,
        transactionId: String,
        senderNumber: String,
        paidAmountBdt: Long,
        submitPaymentNow: Boolean
    ): Result<String> {
        val docPath = "diamond_orders"
        return try {
            val uid = requireUserId()
            val cleanBigoId = bigoId.trim()
            val cleanTrx = transactionId.trim().uppercase()
            val cleanSender = senderNumber.trim()
            require(cleanBigoId.length in 2..64) { "Enter a valid BIGO ID (2–64 characters)." }
            require(pkg.id.isNotBlank()) { "Select a valid diamond package." }

            val basePrice = pkg.botxCustomerPriceBdt.coerceAtLeast(0L)
            val margin = pkg.effectiveMarginBdt(globalMarginBdt)
            val finalPrice = basePrice + margin
            require(finalPrice >= 1L) { "Package price is not configured yet." }

            val orderStatus = if (submitPaymentNow) {
                require(cleanTrx.length in 4..64) { "Transaction ID must be 4–64 characters." }
                require(cleanSender.length in 6..20) { "Sender number must be 6–20 digits." }
                require(paidAmountBdt in 1L..10_000_000L) { "Paid amount must be greater than 0." }
                DiamondOrderStatus.PAYMENT_SUBMITTED
            } else {
                DiamondOrderStatus.PENDING_PAYMENT
            }

            val ref = db.collection("diamond_orders").document()
            val payload = mapOf(
                "userId" to uid,
                "userName" to user.fullName.ifBlank { user.email.substringBefore("@") }.take(80),
                "userEmail" to user.email.take(120),
                "packageId" to pkg.id.take(128),
                "packageName" to pkg.name.take(80),
                "diamondQuantity" to pkg.diamondQuantity,
                "baseCustomerPriceBdt" to basePrice,
                "marginBdt" to margin,
                "finalPriceBdt" to finalPrice,
                "bigoId" to cleanBigoId,
                "bigoAccountName" to "",
                "bigoVerificationStatus" to BigoVerificationStatus.UNVERIFIED_API_PENDING.name,
                "paymentMethod" to paymentMethod.name,
                "transactionId" to if (submitPaymentNow) cleanTrx else "",
                "senderNumber" to if (submitPaymentNow) cleanSender else user.mobileNumber.take(20),
                "paidAmountBdt" to if (submitPaymentNow) paidAmountBdt else 0L,
                "status" to orderStatus.name,
                "adminNote" to "",
                "rejectionReason" to "",
                "reviewedBy" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitOrderPaymentProof(
        orderId: String,
        paymentMethod: PaymentProvider,
        transactionId: String,
        senderNumber: String,
        paidAmountBdt: Long
    ): Result<Unit> {
        val docPath = "diamond_orders/$orderId"
        return try {
            requireUserId()
            val cleanTrx = transactionId.trim().uppercase()
            val cleanSender = senderNumber.trim()
            require(orderId.isNotBlank()) { "Invalid order ID." }
            require(cleanTrx.length in 4..64) { "Transaction ID must be 4–64 characters." }
            require(cleanSender.length in 6..20) { "Sender number must be 6–20 digits." }
            require(paidAmountBdt in 1L..10_000_000L) { "Paid amount must be greater than 0." }

            db.collection("diamond_orders").document(orderId).update(
                mapOf(
                    "paymentMethod" to paymentMethod.name,
                    "transactionId" to cleanTrx,
                    "senderNumber" to cleanSender,
                    "paidAmountBdt" to paidAmountBdt,
                    "status" to DiamondOrderStatus.PAYMENT_SUBMITTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
