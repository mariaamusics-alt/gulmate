package com.example.data.firebase.util

import com.google.firebase.Timestamp
import java.util.Date

/**
 * Robust parsing utility for Firestore timestamps.
 * Cloud Firestore documents can contain timestamps represented as [Timestamp],
 * [Number] (epoch millis), [Date], or string timestamps.
 */
object FirestoreTimestampParser {
    fun toEpochMillis(value: Any?): Long {
        return when (value) {
            is Number -> value.toLong()
            is Timestamp -> value.toDate().time
            is Date -> value.time
            is String -> value.toLongOrNull() ?: 0L
            else -> 0L
        }
    }

    fun toEpochMillisOrNull(value: Any?): Long? {
        return when (value) {
            is Number -> value.toLong()
            is Timestamp -> value.toDate().time
            is Date -> value.time
            is String -> value.toLongOrNull()
            else -> null
        }
    }

    fun toDateOrNull(value: Any?): Date? {
        return when (value) {
            is Date -> value
            is Timestamp -> value.toDate()
            is Number -> Date(value.toLong())
            is String -> value.toLongOrNull()?.let { Date(it) }
            else -> null
        }
    }
}
