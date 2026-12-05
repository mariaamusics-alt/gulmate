package com.example.data.repository

import com.example.data.local.dao.MatrimonyProfileDao
import com.example.data.local.dao.MessageDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.MessageEntity
import com.example.data.local.entity.UserProfileEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MatrimonyRepository(
    private val userProfileDao: UserProfileDao,
    private val matrimonyProfileDao: MatrimonyProfileDao,
    private val messageDao: MessageDao
) {
    val userProfile: Flow<UserProfileEntity?> = userProfileDao.getUserProfile()
    val allProfiles: Flow<List<MatrimonyProfileEntity>> = matrimonyProfileDao.getAllProfiles()
    val shortlistedProfiles: Flow<List<MatrimonyProfileEntity>> = matrimonyProfileDao.getShortlistedProfiles()
    val sentInterests: Flow<List<MatrimonyProfileEntity>> = matrimonyProfileDao.getSentInterestProfiles()
    val receivedInterests: Flow<List<MatrimonyProfileEntity>> = matrimonyProfileDao.getReceivedInterestProfiles()
    val acceptedMatches: Flow<List<MatrimonyProfileEntity>> = matrimonyProfileDao.getAcceptedProfiles()
    val recentConversations: Flow<List<MessageEntity>> = messageDao.getRecentConversations()

    fun getProfileById(profileId: String): Flow<MatrimonyProfileEntity?> = matrimonyProfileDao.getProfileById(profileId)

    suspend fun insertProfiles(profiles: List<MatrimonyProfileEntity>) {
        matrimonyProfileDao.insertProfiles(profiles)
    }

    suspend fun clearAllProfiles() {
        matrimonyProfileDao.clearAllProfiles()
    }

    fun getMessagesForProfile(profileId: String): Flow<List<MessageEntity>> {
        return messageDao.getMessagesForProfile(profileId).map { messages ->
            deduplicateMessages(messages)
        }
    }

    companion object {
        private fun statusRank(status: String): Int = when (status.trim().uppercase()) {
            "READ" -> 3
            "DELIVERED" -> 2
            "SENT" -> 1
            "FAILED" -> 0
            else -> -1
        }

        private fun isNetworkUrl(url: String?): Boolean {
            val trimmed = url?.trim().orEmpty()
            return trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true)
        }

        private fun isRealCloudId(id: String?): Boolean {
            val trimmed = id?.trim().orEmpty()
            return trimmed.isNotBlank() && !trimmed.startsWith("preview_")
        }

        private fun mergeDuplicateMessages(existing: MessageEntity, incoming: MessageEntity): MessageEntity {
            val keepIncomingPrimary = isRealCloudId(incoming.cloudMessageId) || !isRealCloudId(existing.cloudMessageId)
            val base = if (keepIncomingPrimary) incoming else existing
            val mergedStatus = if (statusRank(incoming.status) >= statusRank(existing.status)) {
                incoming.status
            } else {
                existing.status
            }
            val mergedCloudId = incoming.cloudMessageId?.trim()?.takeIf { isRealCloudId(it) }
                ?: existing.cloudMessageId?.trim()?.takeIf { isRealCloudId(it) }
                ?: base.cloudMessageId
            val mergedMediaUrl = incoming.mediaUrl?.takeIf { isNetworkUrl(it) }
                ?: existing.mediaUrl?.takeIf { isNetworkUrl(it) }
                ?: incoming.mediaUrl?.takeIf { it.isNotBlank() }
                ?: existing.mediaUrl?.takeIf { it.isNotBlank() }

            return base.copy(
                status = mergedStatus,
                cloudMessageId = mergedCloudId,
                mediaUrl = mergedMediaUrl,
                deliveredAt = incoming.deliveredAt ?: existing.deliveredAt,
                readAt = incoming.readAt ?: existing.readAt
            )
        }

        fun deduplicateMessages(messages: List<MessageEntity>): List<MessageEntity> {
            if (messages.size <= 1) return messages
            val result = ArrayList<MessageEntity>(messages.size)

            for (msg in messages) {
                val cleanCloudId = msg.cloudMessageId?.trim()?.ifBlank { null }
                val duplicateIndex = result.indexOfFirst { existing ->
                    val existingCloudId = existing.cloudMessageId?.trim()?.ifBlank { null }
                    if (cleanCloudId != null && !cleanCloudId.startsWith("preview_") &&
                        existingCloudId != null && !existingCloudId.startsWith("preview_") &&
                        cleanCloudId == existingCloudId
                    ) {
                        return@indexOfFirst true
                    }
                    val textMatches = existing.text == msg.text && existing.isFromUser == msg.isFromUser
                    val timeClose = kotlin.math.abs(existing.timestamp - msg.timestamp) <= 10000L
                    textMatches && timeClose
                }

                if (duplicateIndex == -1) {
                    result.add(msg)
                } else {
                    result[duplicateIndex] = mergeDuplicateMessages(result[duplicateIndex], msg)
                }
            }
            return result
        }
    }

    suspend fun toggleShortlist(profileId: String, currentStatus: Boolean) {
        val newStatus = !currentStatus
        matrimonyProfileDao.updateShortlistStatus(profileId, newStatus)
    }

    suspend fun toggleLike(profileId: String, currentStatus: Boolean) {
        val newStatus = !currentStatus
        matrimonyProfileDao.updateLikedStatus(profileId, newStatus)
    }

    suspend fun sendInterest(profileId: String, customNote: String = "") {
        matrimonyProfileDao.updateInterestStatus(profileId, "SENT", true)
    }

    suspend fun cancelInterest(profileId: String) {
        matrimonyProfileDao.updateInterestStatus(profileId, "NONE", false)
    }

    suspend fun acceptInterest(profileId: String) {
        matrimonyProfileDao.updateInterestStatus(profileId, "ACCEPTED", true)
        val profile = matrimonyProfileDao.getProfileByIdSync(profileId)
        val name = profile?.name ?: "Match"

        val msg = MessageEntity(
            profileId = profileId,
            senderName = name,
            text = "Namaste! Thank you for accepting my interest. Excited to get to know you better!",
            isFromUser = false
        )
        messageDao.insertMessage(msg)
    }

    suspend fun declineInterest(profileId: String) {
        matrimonyProfileDao.updateInterestStatus(profileId, "DECLINED", false)
    }

    suspend fun sendMessage(
        profileId: String,
        text: String,
        senderName: String = "You",
        cloudMessageId: String = "",
        conversationId: String = "",
        senderUid: String = "",
        receiverUid: String = "",
        status: String = "SENT"
    ) {
        val msg = MessageEntity(
            profileId = profileId,
            senderName = senderName,
            text = text,
            isFromUser = true,
            cloudMessageId = cloudMessageId,
            conversationId = conversationId,
            senderUid = senderUid,
            receiverUid = receiverUid,
            status = status
        )
        messageDao.insertMessage(msg)
    }

    fun generateContextualReply(userMessage: String, profileName: String): String {
        val lower = userMessage.lowercase()
        return when {
            lower.contains("namaste") || lower.contains("hello") || lower.contains("hi") || lower.contains("hey") ->
                "Namaste! Wonderful connecting with you. How is your day going?"
            lower.contains("how are you") || lower.contains("how r u") ->
                "I am doing great! busy with work and family today. How about you?"
            lower.contains("job") || lower.contains("work") || lower.contains("profession") ->
                "I really enjoy my career and learning new things every day. How do you find your work?"
            lower.contains("family") || lower.contains("home") || lower.contains("parents") ->
                "Family is my top priority! We have very strong traditional and modern values. Tell me about your family!"
            lower.contains("photo") || lower.contains("verif") || lower.contains("kundali") ->
                "Yes, my profile and photos are 100% verified on Gulmate. So glad you checked!"
            else ->
                "Thank you for your message! I appreciate your warmth and look forward to knowing more about you."
        }
    }

    suspend fun clearUserProfile() {
        userProfileDao.clearUserProfile()
    }

    suspend fun clearAllMessages() {
        messageDao.clearAllMessages()
    }

    suspend fun updateUserProfile(profile: UserProfileEntity) {
        userProfileDao.insertOrUpdateProfile(profile)

        // Sync user created profile and photos into matrimony_profiles database table so other views display this profile
        val userCandidate = MatrimonyProfileEntity(
            id = "USER_MY_PROFILE_${profile.id}",
            name = profile.name,
            age = profile.age,
            height = profile.height,
            gender = profile.gender,
            religion = profile.religion,
            motherTongue = profile.motherTongue,
            caste = profile.caste,
            city = profile.city,
            state = profile.state,
            country = profile.country,
            education = profile.education,
            profession = profile.profession,
            company = profile.company,
            annualIncome = profile.annualIncome,
            familyType = profile.familyType,
            familyValues = profile.familyValues,
            diet = "Vegetarian",
            manglik = profile.manglik,
            bio = profile.bio,
            dateOfBirth = profile.dateOfBirth,
            timeOfBirth = profile.timeOfBirth,
            placeOfBirth = profile.placeOfBirth,
            rashi = profile.rashi,
            nakshatra = profile.nakshatra,
            gotra = profile.gotra,
            attireStyle = profile.attireStyle,
            dressingSense = profile.dressingPreference,
            matchScore = 100,
            kundaliGunaScore = 36,
            attireMatchScore = 100,
            requirementMatchScore = 100,
            algorithmMatchReason = "⭐ Your Registered Account Profile (${if (profile.isPhotoVerified) "Verified 4 Photos" else "Photos Saved"})",
            verificationStatus = if (profile.isPhotoVerified || profile.isVerified) "ID & Photo Verified" else "Pending Verification",
            avatarColorHex = if (profile.gender == "GROOM") "#1E88E5" else "#E91E63",
            initials = profile.name.split(" ").mapNotNull { it.firstOrNull()?.toString() }.take(2).joinToString("").ifEmpty { "ME" },
            lastActive = "Online Now (Your Account)",
            photoUrl = profile.photo1.ifBlank { profile.allPhotosList.firstOrNull() ?: "" },
            additionalPhotoUrls = profile.allPhotosList.drop(1).joinToString(","),
            shieldedPhotoUrls = profile.shieldedPhotoUrls,
            isPhotoLocked = profile.isPhotoLocked,
            allowedViewerUids = profile.allowedViewerUids
        )
        matrimonyProfileDao.insertProfiles(listOf(userCandidate))
    }

    private suspend fun seedInitialMessages() {
        // No-op: Only real messages exchanged between real users are shown.
    }

    suspend fun seedInitialDataIfNeeded() {
        // Production mode: Purge any legacy simulated/mock profiles so only genuine Firestore users appear
        matrimonyProfileDao.deleteSimulatedProfiles()
    }

    fun getInitialProfilesList(): List<MatrimonyProfileEntity> = emptyList()

    private fun getInitialProfiles(): List<MatrimonyProfileEntity> = emptyList()

    private fun unusedProfiles(): List<MatrimonyProfileEntity> = emptyList()

}
