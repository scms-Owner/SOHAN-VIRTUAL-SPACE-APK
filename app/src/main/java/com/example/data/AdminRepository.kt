package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

const val OWNER_EMAIL = "singer.sohanbd@gmail.com"

@Keep
@IgnoreExtraProperties
data class LoginSessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val deviceModel: String = "",
    val appVersion: String = "",
    val active: Boolean = false,
    @ServerTimestamp val startedAt: Timestamp? = null,
    @ServerTimestamp val lastHeartbeatAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminActivityLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private fun requireOwner(): Pair<String, String> {
        val user = auth.currentUser ?: throw IllegalStateException("Please sign in first.")
        val email = user.email.orEmpty()
        check(email.equals(OWNER_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            "Owner access required."
        }
        return user.uid to email
    }

    private fun safeId(raw: String, maxLen: Int = 60): String =
        raw.lowercase().replace(Regex("[^a-z0-9_\\-]"), "_").trim('_').ifBlank { "item" }.take(maxLen)

    private fun logStreamError(error: Throwable, op: OperationType, path: String) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) return
        if (auth.currentUser != null) {
            handleFirestoreError(fsErr ?: error, op, path)
        }
    }

    fun observeAllUsers(): Flow<List<UserRecord>> =
        db.collection("users").snapshots()
            .map { snap ->
                snap.toObjects(UserRecord::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "users"); throw e }

    fun observeAllPayments(): Flow<List<PaymentRecord>> =
        db.collection("payments").snapshots()
            .map { snap ->
                snap.toObjects(PaymentRecord::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "payments"); throw e }

    fun observeAllSessions(): Flow<List<LoginSessionRecord>> =
        db.collection("login_sessions").snapshots()
            .map { snap ->
                snap.toObjects(LoginSessionRecord::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.lastHeartbeatAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "login_sessions"); throw e }

    fun observeAllPlans(): Flow<List<SubscriptionPlan>> =
        db.collection("subscription_plans").snapshots()
            .map { snap ->
                snap.toObjects(SubscriptionPlan::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "subscription_plans"); throw e }

    fun observeAllPaymentMethods(): Flow<List<PaymentMethod>> =
        db.collection("payment_methods").snapshots()
            .map { snap ->
                snap.toObjects(PaymentMethod::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "payment_methods"); throw e }

    fun observeAllAnnouncements(): Flow<List<Announcement>> =
        db.collection("announcements").snapshots()
            .map { snap ->
                snap.toObjects(Announcement::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "announcements"); throw e }

    fun observeSettings(): Flow<AppSettings?> =
        db.collection("app_settings").document("global").snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(AppSettings::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { e -> logStreamError(e, OperationType.GET, "app_settings/global"); throw e }

    fun observeAuditLogs(): Flow<List<AdminActivityLog>> =
        db.collection("admin_activity_logs").snapshots()
            .map { snap ->
                snap.toObjects(AdminActivityLog::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .take(60)
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "admin_activity_logs"); throw e }

    fun observeAllDiamondPackages(): Flow<List<DiamondPackage>> =
        db.collection("diamond_packages").snapshots()
            .map { snap ->
                snap.toObjects(DiamondPackage::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "diamond_packages"); throw e }

    fun observeAllDiamondOrders(): Flow<List<DiamondOrder>> =
        db.collection("diamond_orders").snapshots()
            .map { snap ->
                snap.toObjects(DiamondOrder::class.java, com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { e -> logStreamError(e, OperationType.LIST, "diamond_orders"); throw e }

    private suspend fun writeLog(action: String, targetType: String, targetId: String, details: String) {
        runCatching {
            val (uid, email) = requireOwner()
            db.collection("admin_activity_logs").document().set(
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to email.take(120),
                    "action" to action.take(80),
                    "targetType" to targetType.take(60),
                    "targetId" to targetId.take(128),
                    "details" to details.take(800),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun initializeDefaults(): Result<Unit> = runAdminOp(OperationType.WRITE, "system/defaults") {
        val (_, email) = requireOwner()
        val batch = db.batch()
        val defaultPlans = listOf(
            Triple("plan_monthly", "Monthly", Pair(30L, 300L)) to Pair(1L, "30 days full Virtual Space companion access."),
            Triple("plan_3months", "3 Months", Pair(90L, 800L)) to Pair(2L, "90 days access with savings for active hosts."),
            Triple("plan_6months", "6 Months", Pair(180L, 1500L)) to Pair(3L, "180 days premium multi-account management."),
            Triple("plan_yearly", "Yearly", Pair(365L, 2800L)) to Pair(4L, "Best value full-year subscription access.")
        )
        defaultPlans.forEach { (idNamePrice, sortDesc) ->
            val (id, name, daysPrice) = idNamePrice
            val (days, price) = daysPrice
            val (sort, desc) = sortDesc
            batch.set(
                db.collection("subscription_plans").document(id),
                mapOf(
                    "name" to name,
                    "durationDays" to days,
                    "priceBdt" to price,
                    "currency" to "BDT",
                    "description" to desc,
                    "features" to listOf(
                        "BIGO LIVE & Lite Launcher",
                        "Dual Apps & Work Profile Setup",
                        "Custom Account Shortcuts",
                        "Priority Owner Support"
                    ),
                    "active" to true,
                    "sortOrder" to sort,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        val methods = listOf(
            listOf("bkash", "BKASH", "bKash Personal", "01700000000", 1L),
            listOf("nagad", "NAGAD", "Nagad Personal", "01800000000", 2L),
            listOf("rocket", "ROCKET", "Rocket Personal", "01900000000", 3L)
        )
        methods.forEach { row ->
            batch.set(
                db.collection("payment_methods").document(row[0] as String),
                mapOf(
                    "provider" to row[1],
                    "label" to row[2],
                    "accountNumber" to row[3],
                    "accountType" to "Personal",
                    "instructions" to "Send Money to this Personal number, then submit TrxID in the app.",
                    "active" to true,
                    "sortOrder" to row[4],
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.set(
            db.collection("app_settings").document("global"),
            mapOf(
                "appName" to "SOHAN DIAMOND STORE",
                "ownerName" to "MD SOHAN MONDOL",
                "supportContact" to "WhatsApp: $HELP_CENTER_WHATSAPP_LOCAL",
                "maintenanceMode" to false,
                "maintenanceMessage" to "Scheduled store maintenance in progress. Please check back soon.",
                "minAppVersionCode" to 1L,
                "latestAppVersionCode" to 1L,
                "latestAppVersionName" to "1.0",
                "updateDownloadUrl" to "",
                "heartbeatWindowSeconds" to 120L,
                "paymentInstructions" to "Send Money to our Personal bKash/Nagad/Rocket number, then submit your Transaction ID in your order.",
                "globalMarginBdt" to 0L,
                "botxApiConfigured" to false,
                "botxLastSyncStatus" to "Set VERTEXBAZAAR_API_KEY in Secret Manager & deploy functions",
                "botxPriceModeNote" to "VertexBazaar customer 'price' field only (never reseller_price)",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("announcements").document("notice_diamond_topup"),
            mapOf(
                "title" to DIAMOND_TOPUP_NOTICE_TITLE,
                "message" to DIAMOND_TOPUP_NOTICE_MESSAGE,
                "severity" to "INFO",
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        writeLog("INIT_DEFAULTS", "system", "global", "Initialized default plans, payment methods, settings, and Diamond Top-Up notice.")
    }

    private fun notificationPayload(title: String, message: String, category: NotificationCategory): Map<String, Any> =
        mapOf(
            "title" to title.trim().take(100),
            "message" to message.trim().take(800),
            "category" to category.name,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

    suspend fun approvePayment(
        payment: PaymentRecord,
        user: UserRecord?,
        note: String
    ): Result<Unit> = runAdminOp(OperationType.UPDATE, "payments/${payment.id}") {
        val (_, adminEmail) = requireOwner()
        val nowMs = System.currentTimeMillis()
        val existingExpMs = user?.subscriptionExpiryAt?.toDate()?.time ?: 0L
        val baseDate = if (existingExpMs > nowMs) Date(existingExpMs) else Date(nowMs)
        val newExpiry = Date(baseDate.time + payment.durationDays.coerceAtLeast(1L) * 86_400_000L)

        val batch = db.batch()
        batch.update(
            db.collection("payments").document(payment.id),
            mapOf(
                "status" to PaymentStatus.APPROVED.name,
                "adminNote" to note.trim().take(500),
                "reviewedBy" to adminEmail.take(120),
                "reviewedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (user != null) {
            batch.update(
                db.collection("users").document(user.uid.ifBlank { user.id }),
                mapOf(
                    "status" to AccountStatus.APPROVED.name,
                    "statusReason" to "",
                    "activePlanId" to payment.planId.take(128),
                    "activePlanName" to payment.planName.take(80),
                    "subscriptionStartAt" to (if (existingExpMs > nowMs && user.subscriptionStartAt != null) user.subscriptionStartAt else FieldValue.serverTimestamp()),
                    "subscriptionExpiryAt" to Timestamp(newExpiry),
                    "subscriptionStatus" to SubscriptionStatus.ACTIVE.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        val subRef = db.collection("subscriptions").document()
        batch.set(
            subRef,
            mapOf(
                "userId" to payment.userId,
                "userName" to payment.userName.take(80),
                "userEmail" to payment.userEmail.take(120),
                "planId" to payment.planId.take(128),
                "planName" to payment.planName.take(80),
                "paymentId" to payment.id.take(128),
                "amountBdt" to payment.amountBdt,
                "paymentStatus" to "PAID",
                "status" to "ACTIVE",
                "startAt" to Timestamp(baseDate),
                "expiryAt" to Timestamp(newExpiry),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (payment.userId.isNotBlank()) {
            val notifRef = db.collection("users").document(payment.userId).collection("notifications").document()
            batch.set(
                notifRef,
                notificationPayload(
                    title = "পেমেন্ট অ্যাপ্রুভ হয়েছে",
                    message = "${payment.planName} প্ল্যানের ৳${payment.amountBdt} পেমেন্ট (TrxID: ${payment.transactionId}) অ্যাপ্রুভ করা হয়েছে। আপনার সাবস্ক্রিপশন এখন চালু!",
                    category = NotificationCategory.PAYMENT
                )
            )
        }
        batch.commit().await()
        writeLog("APPROVE_PAYMENT", "payments", payment.id, "Approved ৳${payment.amountBdt} (${payment.transactionId}) for ${payment.userEmail}")
    }

    suspend fun rejectPayment(
        payment: PaymentRecord,
        user: UserRecord?,
        reason: String
    ): Result<Unit> = runAdminOp(OperationType.UPDATE, "payments/${payment.id}") {
        val (_, adminEmail) = requireOwner()
        val cleanReason = reason.trim().ifBlank { "Transaction ID could not be verified." }.take(500)
        val batch = db.batch()
        batch.update(
            db.collection("payments").document(payment.id),
            mapOf(
                "status" to PaymentStatus.REJECTED.name,
                "adminNote" to cleanReason,
                "reviewedBy" to adminEmail.take(120),
                "reviewedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (user != null && user.accountStatusEnum() == AccountStatus.PAYMENT_PENDING) {
            batch.update(
                db.collection("users").document(user.uid.ifBlank { user.id }),
                mapOf(
                    "status" to AccountStatus.REJECTED.name,
                    "statusReason" to cleanReason.take(300),
                    "subscriptionStatus" to SubscriptionStatus.NONE.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        if (payment.userId.isNotBlank()) {
            val notifRef = db.collection("users").document(payment.userId).collection("notifications").document()
            batch.set(
                notifRef,
                notificationPayload(
                    title = "পেমেন্ট বাতিল হয়েছে",
                    message = "TrxID: ${payment.transactionId} যাচাই করা যায়নি। কারণ: $cleanReason",
                    category = NotificationCategory.WARNING
                )
            )
        }
        batch.commit().await()
        writeLog("REJECT_PAYMENT", "payments", payment.id, "Rejected ${payment.transactionId}: $cleanReason")
    }

    suspend fun setUserStatus(uid: String, status: AccountStatus, reason: String): Result<Unit> =
        runAdminOp(OperationType.UPDATE, "users/$uid") {
            requireOwner()
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "status" to status.name,
                    "statusReason" to reason.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val (nTitle, nMsg, nCat) = when (status) {
                AccountStatus.APPROVED -> Triple("অ্যাকাউন্ট অ্যাপ্রুভ হয়েছে", "অ্যাডমিন আপনার অ্যাকাউন্ট অনুমোদন করেছেন।", NotificationCategory.SUBSCRIPTION)
                AccountStatus.SUSPENDED -> Triple("অ্যাকাউন্ট সাসপেন্ড করা হয়েছে", reason.trim().ifBlank { "অ্যাডমিন আপনার অ্যাকাউন্ট সাময়িকভাবে স্থগিত করেছেন।" }, NotificationCategory.CRITICAL)
                AccountStatus.REJECTED -> Triple("অ্যাকাউন্ট রিজেক্ট হয়েছে", reason.trim().ifBlank { "বিস্তারিত জানতে হেল্প সেন্টারে যোগাযোগ করুন।" }, NotificationCategory.WARNING)
                else -> Triple("অ্যাকাউন্ট স্ট্যাটাস আপডেট", "আপনার অ্যাকাউন্ট স্ট্যাটাস এখন: ${status.displayLabel}", NotificationCategory.INFO)
            }
            val notifRef = db.collection("users").document(uid).collection("notifications").document()
            batch.set(notifRef, notificationPayload(nTitle, nMsg, nCat))
            batch.commit().await()
            writeLog("USER_${status.name}", "users", uid, "Status set to ${status.name}. ${reason.trim()}")
        }

    suspend fun extendUserSubscription(user: UserRecord, days: Long): Result<Unit> =
        runAdminOp(OperationType.UPDATE, "users/${user.id}") {
            requireOwner()
            val uid = user.uid.ifBlank { user.id }
            val safeDays = days.coerceIn(1L, 3650L)
            val nowMs = System.currentTimeMillis()
            val baseMs = user.subscriptionExpiryAt?.toDate()?.time?.takeIf { it > nowMs } ?: nowMs
            val newExpiry = Date(baseMs + safeDays * 86_400_000L)
            val planName = user.activePlanName.ifBlank { "Manual (${safeDays}d)" }.take(80)

            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "status" to AccountStatus.APPROVED.name,
                    "statusReason" to "",
                    "activePlanId" to user.activePlanId.ifBlank { "manual" }.take(128),
                    "activePlanName" to planName,
                    "subscriptionStartAt" to (user.subscriptionStartAt ?: FieldValue.serverTimestamp()),
                    "subscriptionExpiryAt" to Timestamp(newExpiry),
                    "subscriptionStatus" to SubscriptionStatus.ACTIVE.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("subscriptions").document(),
                mapOf(
                    "userId" to uid,
                    "userName" to user.fullName.ifBlank { "Member" }.take(80),
                    "userEmail" to user.email.take(120),
                    "planId" to user.activePlanId.ifBlank { "manual" }.take(128),
                    "planName" to planName,
                    "paymentId" to "",
                    "amountBdt" to 0L,
                    "paymentStatus" to "MANUAL",
                    "status" to "ACTIVE",
                    "startAt" to Timestamp(Date(nowMs)),
                    "expiryAt" to Timestamp(newExpiry),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid).collection("notifications").document(),
                notificationPayload(
                    title = "সাবস্ক্রিপশন বাড়ানো হয়েছে",
                    message = "অ্যাডমিন আপনার সাবস্ক্রিপশনের মেয়াদ $safeDays দিন বৃদ্ধি করেছেন।",
                    category = NotificationCategory.SUBSCRIPTION
                )
            )
            batch.commit().await()
            writeLog("EXTEND_SUBSCRIPTION", "users", uid, "Extended by $safeDays days.")
        }

    suspend fun deleteUser(uid: String): Result<Unit> =
        runAdminOp(OperationType.DELETE, "users/$uid") {
            requireOwner()
            db.collection("users").document(uid).delete().await()
            writeLog("DELETE_USER", "users", uid, "User document deleted by owner.")
        }

    suspend fun savePlan(
        existingId: String?,
        name: String,
        durationDays: Long,
        priceBdt: Long,
        description: String,
        featuresCsv: String,
        active: Boolean,
        sortOrder: Long
    ): Result<Unit> {
        val docId = existingId?.takeIf { it.isNotBlank() } ?: "plan_${safeId(name, 24)}_${System.currentTimeMillis() % 10000}"
        return runAdminOp(OperationType.WRITE, "subscription_plans/$docId") {
            requireOwner()
            val features = featuresCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
            val ref = db.collection("subscription_plans").document(docId)
            val base = mutableMapOf<String, Any>(
                "name" to name.trim().take(80),
                "durationDays" to durationDays.coerceIn(1L, 3650L),
                "priceBdt" to priceBdt.coerceIn(0L, 1_000_000L),
                "currency" to "BDT",
                "description" to description.trim().take(400),
                "features" to features,
                "active" to active,
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base).await()
            } else {
                ref.update(base).await()
            }
            writeLog("SAVE_PLAN", "subscription_plans", docId, "$name (৳$priceBdt / ${durationDays}d)")
        }
    }

    suspend fun deletePlan(planId: String): Result<Unit> =
        runAdminOp(OperationType.DELETE, "subscription_plans/$planId") {
            requireOwner()
            db.collection("subscription_plans").document(planId).delete().await()
            writeLog("DELETE_PLAN", "subscription_plans", planId, "Deleted subscription plan.")
        }

    suspend fun savePaymentMethod(
        provider: PaymentProvider,
        label: String,
        accountNumber: String,
        accountType: String,
        instructions: String,
        active: Boolean,
        isExisting: Boolean
    ): Result<Unit> {
        val docId = provider.name.lowercase()
        val sort = when (provider) {
            PaymentProvider.BKASH -> 1L
            PaymentProvider.NAGAD -> 2L
            PaymentProvider.ROCKET -> 3L
        }
        return runAdminOp(OperationType.WRITE, "payment_methods/$docId") {
            requireOwner()
            val ref = db.collection("payment_methods").document(docId)
            val base = mutableMapOf<String, Any>(
                "provider" to provider.name,
                "label" to label.trim().ifBlank { provider.displayName }.take(60),
                "accountNumber" to accountNumber.trim().take(30),
                "accountType" to accountType.trim().ifBlank { "Personal" }.take(30),
                "instructions" to instructions.trim().take(600),
                "active" to active,
                "sortOrder" to sort,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isExisting) {
                ref.update(base).await()
            } else {
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base).await()
            }
            writeLog("SAVE_PAYMENT_METHOD", "payment_methods", docId, "${provider.name} $accountNumber")
        }
    }

    suspend fun publishAnnouncement(title: String, message: String, severity: String): Result<Unit> =
        runAdminOp(OperationType.CREATE, "announcements") {
            requireOwner()
            val ref = db.collection("announcements").document()
            ref.set(
                mapOf(
                    "title" to title.trim().take(100),
                    "message" to message.trim().take(800),
                    "severity" to (severity.uppercase().takeIf { it in listOf("INFO", "WARNING", "CRITICAL") } ?: "INFO"),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeLog("CREATE_ANNOUNCEMENT", "announcements", ref.id, title.trim())
        }

    suspend fun toggleAnnouncement(id: String, active: Boolean): Result<Unit> =
        runAdminOp(OperationType.UPDATE, "announcements/$id") {
            requireOwner()
            db.collection("announcements").document(id).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun deleteAnnouncement(id: String): Result<Unit> =
        runAdminOp(OperationType.DELETE, "announcements/$id") {
            requireOwner()
            db.collection("announcements").document(id).delete().await()
            writeLog("DELETE_ANNOUNCEMENT", "announcements", id, "Removed announcement.")
        }

    suspend fun saveDiamondPackage(
        existingId: String?,
        name: String,
        diamondQuantity: Long,
        botxCustomerPriceBdt: Long,
        useIndividualMargin: Boolean,
        individualMarginBdt: Long,
        globalMarginBdt: Long,
        botxProductCode: String,
        active: Boolean,
        sortOrder: Long
    ): Result<Unit> {
        val docId = existingId?.takeIf { it.isNotBlank() }
            ?: "pkg_${diamondQuantity}_${System.currentTimeMillis() % 10000}"
        return runAdminOp(OperationType.WRITE, "diamond_packages/$docId") {
            requireOwner()
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "Package name must be at least 2 characters." }
            require(diamondQuantity in 1L..10_000_000L) { "Enter a valid diamond quantity." }
            val safeBase = botxCustomerPriceBdt.coerceIn(0L, 10_000_000L)
            val safeIndMargin = individualMarginBdt.coerceIn(0L, 1_000_000L)
            val appliedMargin = if (useIndividualMargin) safeIndMargin else globalMarginBdt.coerceIn(0L, 1_000_000L)
            val finalPrice = (safeBase + appliedMargin).coerceAtLeast(1L)

            val ref = db.collection("diamond_packages").document(docId)
            val base = mutableMapOf<String, Any>(
                "name" to cleanName,
                "diamondQuantity" to diamondQuantity,
                "botxCustomerPriceBdt" to safeBase,
                "useIndividualMargin" to useIndividualMargin,
                "individualMarginBdt" to safeIndMargin,
                "finalSellingPriceBdt" to finalPrice,
                "botxProductCode" to botxProductCode.trim().take(80),
                "active" to active,
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingId.isNullOrBlank()) {
                base["createdAt"] = FieldValue.serverTimestamp()
                ref.set(base).await()
            } else {
                ref.update(base).await()
            }
            writeLog("SAVE_DIAMOND_PKG", "diamond_packages", docId, "$cleanName ($diamondQuantity💎) • Base ৳$safeBase + Margin ৳$appliedMargin = ৳$finalPrice")
        }
    }

    suspend fun toggleDiamondPackage(packageId: String, active: Boolean): Result<Unit> =
        runAdminOp(OperationType.UPDATE, "diamond_packages/$packageId") {
            requireOwner()
            db.collection("diamond_packages").document(packageId).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            writeLog("TOGGLE_DIAMOND_PKG", "diamond_packages", packageId, "Set active=$active")
        }

    suspend fun deleteDiamondPackage(packageId: String): Result<Unit> =
        runAdminOp(OperationType.DELETE, "diamond_packages/$packageId") {
            requireOwner()
            db.collection("diamond_packages").document(packageId).delete().await()
            writeLog("DELETE_DIAMOND_PKG", "diamond_packages", packageId, "Deleted diamond package.")
        }

    suspend fun updateGlobalMarginAndRecalculate(
        newGlobalMarginBdt: Long,
        existingPackages: List<DiamondPackage>,
        currentSettings: AppSettings?
    ): Result<Unit> = runAdminOp(OperationType.UPDATE, "app_settings/global") {
        requireOwner()
        val safeMargin = newGlobalMarginBdt.coerceIn(0L, 1_000_000L)
        val batch = db.batch()
        val settingsRef = db.collection("app_settings").document("global")
        if (currentSettings != null) {
            batch.update(
                settingsRef,
                mapOf(
                    "globalMarginBdt" to safeMargin,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.set(
                settingsRef,
                mapOf(
                    "appName" to "SOHAN DIAMOND STORE",
                    "ownerName" to "MD SOHAN MONDOL",
                    "supportContact" to "WhatsApp: $HELP_CENTER_WHATSAPP_LOCAL",
                    "maintenanceMode" to false,
                    "maintenanceMessage" to "",
                    "minAppVersionCode" to 1L,
                    "latestAppVersionCode" to 1L,
                    "latestAppVersionName" to "1.0",
                    "updateDownloadUrl" to "",
                    "heartbeatWindowSeconds" to 120L,
                    "paymentInstructions" to "",
                    "globalMarginBdt" to safeMargin,
                    "botxApiConfigured" to false,
                    "botxLastSyncStatus" to "Set VERTEXBAZAAR_API_KEY in Secret Manager & deploy functions",
                    "botxPriceModeNote" to "VertexBazaar customer 'price' field only (never reseller_price)",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        existingPackages.filter { !it.useIndividualMargin }.forEach { pkg ->
            val finalPrice = (pkg.botxCustomerPriceBdt.coerceAtLeast(0L) + safeMargin).coerceAtLeast(1L)
            batch.update(
                db.collection("diamond_packages").document(pkg.id),
                mapOf(
                    "finalSellingPriceBdt" to finalPrice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        writeLog("UPDATE_GLOBAL_MARGIN", "app_settings", "global", "Global margin set to ৳$safeMargin")
    }

    /**
     * Atomically updates a Diamond Order inside a Firestore Transaction to prevent duplicate
     * approvals and preserve immutable order snapshots. Sends a real-time notification to the buyer.
     */
    suspend fun updateDiamondOrderStatus(
        orderId: String,
        newStatus: DiamondOrderStatus,
        adminNote: String,
        rejectionReason: String
    ): Result<Unit> = runAdminOp(OperationType.UPDATE, "diamond_orders/$orderId") {
        val (_, adminEmail) = requireOwner()
        val orderRef = db.collection("diamond_orders").document(orderId)

        var targetUserId = ""
        var pkgName = ""
        var bigoId = ""
        var diamonds = 0L
        val cleanNote = adminNote.trim().take(500)
        val cleanReason = rejectionReason.trim().take(500)

        db.runTransaction { tx ->
            val snap = tx.get(orderRef)
            if (!snap.exists()) {
                throw IllegalStateException("Order not found.")
            }
            val currentStatus = DiamondOrderStatus.fromRaw(snap.getString("status"))
            if (currentStatus == DiamondOrderStatus.COMPLETED) {
                throw IllegalStateException("Order is already Completed — duplicate approval blocked.")
            }
            targetUserId = snap.getString("userId").orEmpty()
            pkgName = snap.getString("packageName").orEmpty()
            bigoId = snap.getString("bigoId").orEmpty()
            diamonds = (snap.get("diamondQuantity") as? Number)?.toLong() ?: 0L

            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "adminNote" to cleanNote,
                "rejectionReason" to (if (newStatus == DiamondOrderStatus.REJECTED) cleanReason.ifBlank { "Payment could not be verified." } else ""),
                "reviewedBy" to adminEmail.take(120),
                "reviewedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == DiamondOrderStatus.COMPLETED) {
                updates["completedAt"] = FieldValue.serverTimestamp()
            }
            tx.update(orderRef, updates)

            if (targetUserId.isNotBlank()) {
                val (nTitle, nMsg, nCat) = when (newStatus) {
                    DiamondOrderStatus.PROCESSING -> Triple(
                        "অর্ডার প্রসেসিং হচ্ছে",
                        "$pkgName ($diamonds💎) BIGO ID: $bigoId — আপনার পেমেন্ট যাচাই হয়েছে, ডায়মন্ড পাঠানো হচ্ছে।",
                        NotificationCategory.SUBSCRIPTION
                    )
                    DiamondOrderStatus.COMPLETED -> Triple(
                        "ডায়মন্ড অর্ডার সম্পন্ন ✅",
                        "$pkgName ($diamonds💎) BIGO ID: $bigoId সফলভাবে পাঠানো হয়েছে। ধন্যবাদ!",
                        NotificationCategory.TOPUP
                    )
                    DiamondOrderStatus.REJECTED -> Triple(
                        "অর্ডার বাতিল করা হয়েছে",
                        "$pkgName (BIGO ID: $bigoId) অর্ডার বাতিল হয়েছে। কারণ: ${cleanReason.ifBlank { "পেমেন্ট যাচাই করা যায়নি।" }}",
                        NotificationCategory.WARNING
                    )
                    else -> Triple(
                        "অর্ডার স্ট্যাটাস আপডেট",
                        "$pkgName অর্ডারের বর্তমান অবস্থা: ${newStatus.displayLabel}",
                        NotificationCategory.INFO
                    )
                }
                val notifRef = db.collection("users").document(targetUserId).collection("notifications").document()
                tx.set(notifRef, notificationPayload(nTitle, nMsg, nCat))
            }
        }.await()

        writeLog("ORDER_${newStatus.name}", "diamond_orders", orderId, "$pkgName ($diamonds💎) for BIGO ID $bigoId")
    }

    suspend fun sendUserNotification(
        targetUid: String,
        title: String,
        message: String,
        category: NotificationCategory
    ): Result<Unit> = runAdminOp(OperationType.CREATE, "users/$targetUid/notifications") {
        requireOwner()
        require(targetUid.isNotBlank()) { "Select a target user." }
        require(title.trim().length in 2..100) { "Title must be 2–100 characters." }
        require(message.trim().length in 2..800) { "Message must be 2–800 characters." }
        val ref = db.collection("users").document(targetUid).collection("notifications").document()
        ref.set(notificationPayload(title, message, category)).await()
        writeLog("SEND_NOTIFICATION", "users", targetUid, "Sent ${category.name} alert: ${title.trim()}")
    }

    suspend fun saveSettings(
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
    ): Result<Unit> = runAdminOp(OperationType.WRITE, "app_settings/global") {
        requireOwner()
        val ref = db.collection("app_settings").document("global")
        val existing = ref.get().await()
        val payload = mapOf(
            "appName" to appName.trim().ifBlank { "SOHAN DIAMOND STORE" }.take(60),
            "ownerName" to ownerName.trim().ifBlank { "MD SOHAN MONDOL" }.take(80),
            "supportContact" to supportContact.trim().take(120),
            "maintenanceMode" to maintenanceMode,
            "maintenanceMessage" to maintenanceMessage.trim().take(400),
            "minAppVersionCode" to minAppVersionCode.coerceIn(1L, 100000L),
            "latestAppVersionCode" to latestAppVersionCode.coerceIn(1L, 100000L),
            "latestAppVersionName" to latestAppVersionName.trim().ifBlank { "1.0" }.take(40),
            "updateDownloadUrl" to updateDownloadUrl.trim().take(500),
            "heartbeatWindowSeconds" to heartbeatWindowSeconds.coerceIn(30L, 3600L),
            "paymentInstructions" to paymentInstructions.trim().take(1000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing.exists()) {
            ref.update(payload).await()
        } else {
            ref.set(payload).await()
        }
        writeLog("UPDATE_SETTINGS", "app_settings", "global", "Updated global store settings.")
    }

    private suspend fun runAdminOp(
        op: OperationType,
        path: String,
        block: suspend () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
