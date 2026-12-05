package com.example.data.firebase.storage

/**
 * Result data model for successful Firebase Storage media upload.
 */
data class PhotoUploadResult(
    val storagePath: String,
    val downloadUrl: String,
    val fileId: String,
    val sizeBytes: Long,
    val isPublic: Boolean
)

/**
 * Result wrapper for Firebase Storage operations.
 */
sealed class FirebaseStorageResult<out T> {
    data class Success<out T>(val data: T) : FirebaseStorageResult<T>()
    data class Error(
        val exception: Throwable,
        val userFriendlyMessage: String = "Photo operation failed. Please try again."
    ) : FirebaseStorageResult<Nothing>()
}
