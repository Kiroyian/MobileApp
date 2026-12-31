package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.max

private const val TAG = "ReceiptScanner"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIM = 1280

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class ReceiptScannerRepository {

    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "merchant" to Schema.string(description = "Store, vendor, or merchant name on the receipt"),
            "amount" to Schema.double(description = "Final total amount charged as a positive number"),
            "dateIso" to Schema.string(description = "Receipt date in YYYY-MM-DD format if visible, otherwise empty string"),
            "category" to Schema.enumeration(
                values = FinanceCategory.entries.map { it.id },
                description = "Best matching finance category for this receipt"
            ),
            "entryType" to Schema.enumeration(
                values = listOf("EXPENSE", "INCOME"),
                description = "EXPENSE for purchases/bills, INCOME for payouts/refunds"
            ),
            "notes" to Schema.string(description = "Brief summary of up to 4 main line items or payment method"),
            "confidence" to Schema.enumeration(
                values = listOf("high", "medium", "low"),
                description = "Confidence level of extraction"
            )
        ),
        optionalProperties = listOf("dateIso", "notes")
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = receiptSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun scanReceipt(context: Context, imageUri: Uri): Result<ScannedReceipt> {
        return try {
            val bitmap = withContext(Dispatchers.IO) {
                decodeAndScaleBitmap(context, imageUri)
            } ?: return Result.failure(IllegalArgumentException("Unable to read the selected image."))

            val promptContent = content {
                image(bitmap)
                text(
                    "Analyze this receipt or invoice image and extract the merchant name, final total amount, " +
                        "purchase date (YYYY-MM-DD), best category, entry type, concise item summary notes, and confidence. " +
                        "Use the final total after tax and tip."
                )
            }

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Receipt scanner returned an empty response."))
            }

            val json = JSONObject(jsonString)
            val merchant = json.optString("merchant", "").trim().ifEmpty { "Scanned Merchant" }
            val rawAmount = json.optDouble("amount", 0.0)
            val amount = if (rawAmount.isFinite() && rawAmount > 0.0) rawAmount else 0.0
            val dateIso = json.optString("dateIso", "").trim()
            val dateMillis = parseIsoDate(dateIso) ?: System.currentTimeMillis()
            val (monthKey, dayOfMonth) = dateToParts(dateMillis)
            val category = FinanceCategory.fromRaw(json.optString("category", "Other"))
            val type = TransactionType.fromRaw(json.optString("entryType", "EXPENSE"))
            val notes = json.optString("notes", "").trim()
            val confidence = json.optString("confidence", "medium").trim()

            Result.success(
                ScannedReceipt(
                    merchant = merchant.take(120),
                    amount = amount,
                    dateMillis = dateMillis,
                    monthKey = monthKey,
                    dayOfMonth = dayOfMonth,
                    category = category,
                    notes = notes.take(500),
                    confidence = confidence,
                    type = type
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Receipt scan timed out", e)
            Result.failure(Exception("Receipt scanning timed out. Please try a clearer photo or try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Receipt scan failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to scan receipt."))
        }
    }

    private fun parseIsoDate(dateIso: String): Long? {
        if (dateIso.isBlank()) return null
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            sdf.parse(dateIso)?.time
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeAndScaleBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (maxSide / sampleSize > MAX_IMAGE_DIM * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val scaled = scaleIfNeeded(decoded)
        // Re-compress softly into JPEG stream to guarantee payload stays well below inline limits
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        val bytes = out.toByteArray()
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: scaled
    }

    private fun scaleIfNeeded(source: Bitmap): Bitmap {
        val maxSide = max(source.width, source.height)
        if (maxSide <= MAX_IMAGE_DIM) return source
        val scale = MAX_IMAGE_DIM.toFloat() / maxSide.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}
