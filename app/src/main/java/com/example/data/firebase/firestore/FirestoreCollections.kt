package com.example.data.firebase.firestore

/**
 * Canonical Cloud Firestore collection names for Bandhan Matrimony.
 * Strictly partitioned according to locked privacy and access-control architecture.
 */
object FirestoreCollections {
    /** Account-level metadata, phone number, verification and activity state */
    const val USERS = "users"

    /** Public-facing candidate discovery fields (Zero private contact info) */
    const val PUBLIC_PROFILES = "public_profiles"

    /** Detailed matrimonial profile for authenticated candidate view */
    const val DETAILED_PROFILES = "detailed_profiles"

    /** Strictly private contact and identity information (Default deny) */
    const val PRIVATE_DETAILS = "private_details"

    /** Directional Express Interest requests */
    const val REQUESTS = "requests"

    /** Authoritative mutual matches */
    const val MATCHES = "matches"

    /** 1-to-1 conversation metadata */
    const val CONVERSATIONS = "conversations"

    /** Messages subcollection within a conversation */
    const val MESSAGES = "messages"

    /** Persistent user blocks */
    const val BLOCKS = "blocks"

    /** User notifications for likes, shortlists, requests, matches, and messages */
    const val NOTIFICATIONS = "notifications"
}
