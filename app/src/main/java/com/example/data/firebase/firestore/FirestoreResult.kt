package com.example.data.firebase.firestore

/**
 * Type-safe result wrapper for Cloud Firestore asynchronous operations.
 */
sealed class FirestoreResult<out T> {
    data class Success<out T>(val data: T) : FirestoreResult<T>()
    data class Error(val exception: Throwable, val message: String = exception.localizedMessage ?: "Unknown error") : FirestoreResult<Nothing>()

    val isSuccess: Boolean get() = this is Success
    val isError: Boolean get() = this is Error

    fun getOrNull(): T? = when (this) {
        is Success -> data
        is Error -> null
    }
}
