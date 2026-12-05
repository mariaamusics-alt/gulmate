package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.MatrimonyProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MatrimonyProfileDao {
    @Query("SELECT * FROM matrimony_profiles ORDER BY matchScore DESC")
    fun getAllProfiles(): Flow<List<MatrimonyProfileEntity>>

    @Query("SELECT * FROM matrimony_profiles ORDER BY matchScore DESC")
    suspend fun getAllProfilesSync(): List<MatrimonyProfileEntity>

    @Query("SELECT * FROM matrimony_profiles WHERE id = :profileId LIMIT 1")
    fun getProfileById(profileId: String): Flow<MatrimonyProfileEntity?>

    @Query("SELECT * FROM matrimony_profiles WHERE id = :profileId LIMIT 1")
    suspend fun getProfileByIdSync(profileId: String): MatrimonyProfileEntity?

    @Query("SELECT * FROM matrimony_profiles WHERE isShortlisted = 1 ORDER BY matchScore DESC")
    fun getShortlistedProfiles(): Flow<List<MatrimonyProfileEntity>>

    @Query("SELECT * FROM matrimony_profiles WHERE interestStatus = 'SENT' ORDER BY matchScore DESC")
    fun getSentInterestProfiles(): Flow<List<MatrimonyProfileEntity>>

    @Query("SELECT * FROM matrimony_profiles WHERE interestStatus = 'RECEIVED' ORDER BY matchScore DESC")
    fun getReceivedInterestProfiles(): Flow<List<MatrimonyProfileEntity>>

    @Query("SELECT * FROM matrimony_profiles WHERE interestStatus = 'RECEIVED' ORDER BY matchScore DESC")
    suspend fun getReceivedInterestProfilesSync(): List<MatrimonyProfileEntity>

    @Query("SELECT * FROM matrimony_profiles WHERE interestStatus = 'ACCEPTED' ORDER BY matchScore DESC")
    fun getAcceptedProfiles(): Flow<List<MatrimonyProfileEntity>>

    @Query("SELECT * FROM matrimony_profiles WHERE isLiked = 1 ORDER BY matchScore DESC")
    fun getLikedProfiles(): Flow<List<MatrimonyProfileEntity>>

    @Query("SELECT COUNT(*) FROM matrimony_profiles")
    suspend fun getProfileCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfiles(profiles: List<MatrimonyProfileEntity>)

    @Query("DELETE FROM matrimony_profiles")
    suspend fun clearAllProfiles()

    @Query("DELETE FROM matrimony_profiles WHERE interestStatus = 'NONE' AND isShortlisted = 0 AND isLiked = 0")
    suspend fun clearDiscoveryProfilesOnly()

    @Query("DELETE FROM matrimony_profiles WHERE id LIKE 'BR_%' OR id LIKE 'GR_%' OR id = 'SH10892' OR photoUrl LIKE '%unsplash.com%'")
    suspend fun deleteSimulatedProfiles()

    @Query("UPDATE matrimony_profiles SET isShortlisted = :isShortlisted WHERE id = :profileId")
    suspend fun updateShortlistStatus(profileId: String, isShortlisted: Boolean)

    @Query("UPDATE matrimony_profiles SET isLiked = :isLiked WHERE id = :profileId")
    suspend fun updateLikedStatus(profileId: String, isLiked: Boolean)

    @Query("UPDATE matrimony_profiles SET interestStatus = :status, isInterestSent = :isSent WHERE id = :profileId")
    suspend fun updateInterestStatus(profileId: String, status: String, isSent: Boolean)

    @androidx.room.Transaction
    suspend fun upsertDiscoveryProfilesPreservingInteractionState(profiles: List<MatrimonyProfileEntity>) {
        val safeProfiles = profiles.map { candidate ->
            val existing = getProfileByIdSync(candidate.id)
            if (existing != null) {
                val hasActiveInteraction = existing.interestStatus == "RECEIVED" ||
                    existing.interestStatus == "SENT" ||
                    existing.interestStatus == "ACCEPTED"

                val preservedStatus = if (hasActiveInteraction) existing.interestStatus else candidate.interestStatus
                val preservedIsSent = if (hasActiveInteraction) existing.isInterestSent else candidate.isInterestSent
                val preservedIsLiked = existing.isLiked
                val preservedIsShortlisted = existing.isShortlisted

                // Preserve existing valid photos if incoming candidate has blank photo fields,
                // but ALWAYS apply authoritative Firestore privacy lock / shield / viewer changes
                // (so unhiding or revoking lock state clears stale Room values).
                val preservedPhotoUrl = if (candidate.photoUrl.isNotBlank()) candidate.photoUrl else existing.photoUrl
                val preservedAdditional = if (candidate.additionalPhotoUrls.isNotBlank()) candidate.additionalPhotoUrls else existing.additionalPhotoUrls

                candidate.copy(
                    interestStatus = preservedStatus,
                    isInterestSent = preservedIsSent,
                    isLiked = preservedIsLiked,
                    isShortlisted = preservedIsShortlisted,
                    photoUrl = preservedPhotoUrl,
                    additionalPhotoUrls = preservedAdditional,
                    shieldedPhotoUrls = candidate.shieldedPhotoUrls,
                    allowedViewerUids = candidate.allowedViewerUids,
                    isPhotoLocked = candidate.isPhotoLocked
                )
            } else {
                candidate
            }
        }
        insertProfiles(safeProfiles)
    }
}
