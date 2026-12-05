package com.example.data.firebase.account

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Result representing the outcome of a server-authoritative account deletion request.
 */
sealed class AccountDeletionResult {
    data class Success(val uid: String, val timestamp: Long) : AccountDeletionResult()
    data class Error(val message: String, val cause: Throwable? = null) : AccountDeletionResult()
}

/**
 * Contract for executing server-authoritative account deletion.
 */
interface AccountDeletionService {
    suspend fun executeAccountDeletion(): AccountDeletionResult
}

/**
 * Production implementation invoking the trusted server-side Cloud Function `deleteAccount`.
 * Validates authenticated session before dispatching and extracts server confirmation.
 */
class DefaultAccountDeletionService(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : AccountDeletionService {

    override suspend fun executeAccountDeletion(): AccountDeletionResult = withContext(Dispatchers.IO) {
        val currentUser = auth.currentUser
        val uid = currentUser?.uid
        if (currentUser == null || uid.isNullOrBlank()) {
            return@withContext AccountDeletionResult.Error("Authentication is required to delete an account.")
        }

        try {
            val callable = functions.getHttpsCallable("deleteAccount")
            val result = callable.call().await()
            val data = result.data as? Map<*, *>
            val returnedUid = data?.get("uid") as? String ?: uid
            val timestamp = (data?.get("timestamp") as? Number)?.toLong() ?: System.currentTimeMillis()
            AccountDeletionResult.Success(returnedUid, timestamp)
        } catch (e: FirebaseFunctionsException) {
            val userMsg = when (e.code) {
                FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Session expired. Please log in again to delete your account."
                FirebaseFunctionsException.Code.PERMISSION_DENIED -> "You do not have permission to delete this account."
                FirebaseFunctionsException.Code.NOT_FOUND -> "Account deletion service is currently unavailable. Please try again later."
                else -> e.message ?: "Account deletion failed."
            }
            AccountDeletionResult.Error(userMsg, e)
        } catch (e: Exception) {
            AccountDeletionResult.Error(e.message ?: "Account deletion failed.", e)
        }
    }
}
