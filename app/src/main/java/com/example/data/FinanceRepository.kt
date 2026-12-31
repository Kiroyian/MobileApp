package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val MAX_AMOUNT = 100_000_000.0
private const val MAX_TITLE_LENGTH = 120
private const val MAX_NOTES_LENGTH = 500
private const val MAX_DATE_MILLIS = 4_102_444_800_000L

class FinanceRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing your finances.")

    fun observeTransactions(): Flow<List<FinanceTransaction>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("transactions")
                .orderBy("dateMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FinanceTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBudgets(): Flow<List<MonthlyBudget>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/budgets"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("budgets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MonthlyBudget::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(): Flow<UserSettings?> = flow {
        val uid = requireUserId()
        val path = "users/$uid/settings/prefs"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("settings")
                .document("prefs")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTransaction(
        title: String,
        amount: Double,
        type: TransactionType,
        category: FinanceCategory,
        dateMillis: Long,
        notes: String,
        source: TransactionSource
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(MAX_TITLE_LENGTH)
            require(cleanTitle.isNotEmpty()) { "Merchant or title cannot be empty." }
            require(amount > 0.0 && amount <= MAX_AMOUNT) { "Amount must be between 0.01 and 100,000,000." }
            val safeDateMillis = dateMillis.coerceIn(1L, MAX_DATE_MILLIS)
            val (monthKey, dayOfMonth) = dateToParts(safeDateMillis)
            val cleanNotes = notes.trim().take(MAX_NOTES_LENGTH)

            val docRef = db.collection("users").document(uid).collection("transactions").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.name,
                "category" to category.id,
                "monthKey" to monthKey,
                "dayOfMonth" to dayOfMonth,
                "dateMillis" to safeDateMillis,
                "source" to source.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNotes.isNotEmpty()) {
                payload["notes"] = cleanNotes
            }
            docRef.set(payload.filterValues { it != null }).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        transactionId: String,
        title: String,
        amount: Double,
        type: TransactionType,
        category: FinanceCategory,
        dateMillis: Long,
        notes: String,
        source: TransactionSource
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "Transaction ID is required." }
            val cleanTitle = title.trim().take(MAX_TITLE_LENGTH)
            require(cleanTitle.isNotEmpty()) { "Merchant or title cannot be empty." }
            require(amount > 0.0 && amount <= MAX_AMOUNT) { "Amount must be between 0.01 and 100,000,000." }
            val safeDateMillis = dateMillis.coerceIn(1L, MAX_DATE_MILLIS)
            val (monthKey, dayOfMonth) = dateToParts(safeDateMillis)
            val cleanNotes = notes.trim().take(MAX_NOTES_LENGTH)

            val docRef = db.collection("users").document(uid).collection("transactions").document(transactionId)
            docPath = docRef.path

            val updates = mapOf<String, Any>(
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.name,
                "category" to category.id,
                "monthKey" to monthKey,
                "dayOfMonth" to dayOfMonth,
                "dateMillis" to safeDateMillis,
                "notes" to cleanNotes,
                "source" to source.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("transactions").document(transactionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertBudget(
        monthKey: String,
        category: String,
        limitAmount: Double,
        alertPercent: Int,
        alertsEnabled: Boolean,
        exists: Boolean
    ): Result<Unit> {
        val docId = buildBudgetDocumentId(monthKey, category)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/budgets/$docId"
        return try {
            val uid = requireUserId()
            require(limitAmount > 0.0 && limitAmount <= MAX_AMOUNT) { "Budget limit must be greater than 0." }
            val safeAlertPercent = alertPercent.coerceIn(50, 100)
            val docRef = db.collection("users").document(uid).collection("budgets").document(docId)
            docPath = docRef.path

            if (exists) {
                docRef.update(
                    mapOf(
                        "limitAmount" to limitAmount,
                        "alertPercent" to safeAlertPercent,
                        "alertsEnabled" to alertsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "monthKey" to monthKey,
                    "category" to category,
                    "limitAmount" to limitAmount,
                    "alertPercent" to safeAlertPercent,
                    "alertsEnabled" to alertsEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(budgetId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/budgets/$budgetId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("budgets").document(budgetId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertSettings(
        displayName: String,
        currencyCode: CurrencyOption,
        overallAlertsEnabled: Boolean,
        exists: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/prefs"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(100)
            val docRef = db.collection("users").document(uid).collection("settings").document("prefs")
            docPath = docRef.path

            if (exists) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "currencyCode" to currencyCode.code,
                        "overallAlertsEnabled" to overallAlertsEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "currencyCode" to currencyCode.code,
                        "overallAlertsEnabled" to overallAlertsEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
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
}
