package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class BigoLookupResult(
    val configured: Boolean,
    val verified: Boolean,
    val bigoId: String,
    val accountName: String,
    val message: String
)

data class BotxSyncResult(
    val configured: Boolean,
    val synced: Boolean,
    val updatedCount: Int,
    val importedCount: Int,
    val message: String
)

data class VerifiedOrderResult(
    val orderId: String,
    val status: String,
    val finalPriceBdt: Long,
    val bigoAccountName: String
)

/**
 * Calls trusted Firebase Cloud Functions (Gen 2) over HTTPS with the signed-in user's
 * Firebase ID Token. Zero VertexBazaar API keys exist inside the Android app.
 *
 * Cloud Functions strictly enforce:
 * - Only VertexBazaar read-only catalog & player-id-check endpoints (no order/wallet calls).
 * - Only normal customer-facing `price` field (never `reseller_price`).
 * - Manual admin delivery only.
 */
object BotxCloudFunctionClient {
    private const val REGION = "asia-south1"
    private const val PROJECT_ID = "gen-lang-client-0125384767"

    private fun functionUrl(name: String): String =
        "https://$REGION-$PROJECT_ID.cloudfunctions.net/$name"

    private suspend fun callCallable(name: String, data: JSONObject): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            try {
                val user = Firebase.auth.currentUser
                    ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
                val tokenResult = user.getIdToken(false).await()
                val idToken = tokenResult.token
                    ?: return@withContext Result.failure(IllegalStateException("Authentication token unavailable."))

                val conn = (URL(functionUrl(name)).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Authorization", "Bearer $idToken")
                }
                val body = JSONObject().put("data", data).toString()
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }

                val code = conn.responseCode
                val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                conn.disconnect()

                if (code !in 200..299) {
                    val serverMsg = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")
                    return@withContext Result.failure(
                        IllegalStateException(
                            when {
                                serverMsg.isNotBlank() -> serverMsg
                                code == 404 -> "Cloud Function '$name' is not deployed yet. Set VERTEXBAZAAR_API_KEY in Secret Manager and deploy functions."
                                else -> "Verification service unavailable (HTTP $code)."
                            }
                        )
                    )
                }

                val json = JSONObject(raw)
                val result = json.optJSONObject("result") ?: json
                Result.success(result)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun verifyBigoId(bigoId: String, productId: String = ""): BigoLookupResult {
        val cleanId = bigoId.trim()
        val payload = JSONObject().put("bigoId", cleanId)
        if (productId.isNotBlank()) payload.put("productId", productId.trim())
        val res = callCallable("verifyBigoAccount", payload)
        return res.fold(
            onSuccess = { json ->
                val verified = json.optBoolean("verified", false)
                val nickname = if (verified) json.optString("accountName", "").trim() else ""
                BigoLookupResult(
                    configured = json.optBoolean("configured", false),
                    verified = verified && nickname.isNotBlank(),
                    bigoId = cleanId,
                    accountName = nickname,
                    message = json.optString("message", "Unable to verify BIGO ID right now.")
                )
            },
            onFailure = { err ->
                BigoLookupResult(
                    configured = false,
                    verified = false,
                    bigoId = cleanId,
                    accountName = "",
                    message = err.message ?: "VertexBazaar verification service is unavailable. Deploy Cloud Functions with VERTEXBAZAAR_API_KEY first."
                )
            }
        )
    }

    suspend fun createVerifiedDiamondOrder(
        packageId: String,
        bigoId: String,
        paymentMethod: PaymentProvider,
        transactionId: String,
        senderNumber: String,
        paidAmountBdt: Long,
        submitPaymentNow: Boolean
    ): Result<VerifiedOrderResult> {
        val payload = JSONObject()
            .put("packageId", packageId)
            .put("bigoId", bigoId.trim())
            .put("paymentMethod", paymentMethod.name)
            .put("submitPaymentNow", submitPaymentNow)
            .put("transactionId", transactionId.trim().uppercase())
            .put("senderNumber", senderNumber.trim())
            .put("paidAmountBdt", paidAmountBdt)
        return callCallable("createVerifiedDiamondOrder", payload).map { json ->
            VerifiedOrderResult(
                orderId = json.optString("orderId", ""),
                status = json.optString("status", if (submitPaymentNow) "PAYMENT_SUBMITTED" else "PENDING_PAYMENT"),
                finalPriceBdt = json.optLong("finalPriceBdt", 0L),
                bigoAccountName = json.optString("bigoAccountName", "")
            )
        }
    }

    suspend fun syncBotxPrices(): BotxSyncResult {
        val res = callCallable("syncBotxDiamondPrices", JSONObject())
        return res.fold(
            onSuccess = { json ->
                BotxSyncResult(
                    configured = json.optBoolean("configured", false),
                    synced = json.optBoolean("synced", false),
                    updatedCount = json.optInt("updatedCount", 0),
                    importedCount = json.optInt("importedCount", 0),
                    message = json.optString("message", "Sync finished.")
                )
            },
            onFailure = { err ->
                BotxSyncResult(
                    configured = false,
                    synced = false,
                    updatedCount = 0,
                    importedCount = 0,
                    message = err.message ?: "Cloud Function not deployed yet. Set VERTEXBAZAAR_API_KEY & deploy functions first."
                )
            }
        )
    }
}
