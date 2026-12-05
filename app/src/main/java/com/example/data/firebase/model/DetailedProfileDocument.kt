package com.example.data.firebase.model

import androidx.annotation.Keep
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Firestore model for `detailed_profiles/{uid}`.
 * Detailed matrimonial information intended for authenticated candidate viewing.
 * Contains deep background, family values, horoscope details, and partner preferences.
 */
@Keep
data class DetailedProfileDocument(
    @get:PropertyName("uid")
    @set:PropertyName("uid")
    var uid: String = "",

    @get:PropertyName("aboutMe")
    @set:PropertyName("aboutMe")
    var aboutMe: String = "",

    @get:PropertyName("familyValues")
    @set:PropertyName("familyValues")
    var familyValues: String = "", // Traditional, Moderate, Liberal

    @get:PropertyName("familyType")
    @set:PropertyName("familyType")
    var familyType: String = "", // Joint, Nuclear

    @get:PropertyName("familyStatus")
    @set:PropertyName("familyStatus")
    var familyStatus: String = "", // Middle Class, Upper Middle, Affluent

    @get:PropertyName("fatherOccupation")
    @set:PropertyName("fatherOccupation")
    var fatherOccupation: String = "",

    @get:PropertyName("motherOccupation")
    @set:PropertyName("motherOccupation")
    var motherOccupation: String = "",

    @get:PropertyName("siblingsInfo")
    @set:PropertyName("siblingsInfo")
    var siblingsInfo: String = "",

    @get:PropertyName("ancestralOrigin")
    @set:PropertyName("ancestralOrigin")
    var ancestralOrigin: String = "",

    @get:PropertyName("college")
    @set:PropertyName("college")
    var college: String = "",

    @get:PropertyName("highestQualification")
    @set:PropertyName("highestQualification")
    var highestQualification: String = "",

    @get:PropertyName("company")
    @set:PropertyName("company")
    var company: String = "",

    @get:PropertyName("designation")
    @set:PropertyName("designation")
    var designation: String = "",

    @get:PropertyName("annualIncomeLakhs")
    @set:PropertyName("annualIncomeLakhs")
    var annualIncomeLakhs: Double = 0.0,

    @get:PropertyName("diet")
    @set:PropertyName("diet")
    var diet: String = "", // Vegetarian, Non-Vegetarian, Jain, Eggetarian

    @get:PropertyName("drinking")
    @set:PropertyName("drinking")
    var drinking: String = "",

    @get:PropertyName("smoking")
    @set:PropertyName("smoking")
    var smoking: String = "",

    @get:PropertyName("gotra")
    @set:PropertyName("gotra")
    var gotra: String = "",

    @get:PropertyName("rashi")
    @set:PropertyName("rashi")
    var rashi: String = "",

    @get:PropertyName("nakshatra")
    @set:PropertyName("nakshatra")
    var nakshatra: String = "",

    @get:PropertyName("manglik")
    @set:PropertyName("manglik")
    var manglik: String = "", // No, Yes, Anshik

    @get:PropertyName("partnerAgeMin")
    @set:PropertyName("partnerAgeMin")
    var partnerAgeMin: Int = 0,

    @get:PropertyName("partnerAgeMax")
    @set:PropertyName("partnerAgeMax")
    var partnerAgeMax: Int = 0,

    @get:PropertyName("partnerHeightMinCm")
    @set:PropertyName("partnerHeightMinCm")
    var partnerHeightMinCm: Int = 0,

    @get:PropertyName("partnerHeightMaxCm")
    @set:PropertyName("partnerHeightMaxCm")
    var partnerHeightMaxCm: Int = 0,

    @get:PropertyName("partnerReligion")
    @set:PropertyName("partnerReligion")
    var partnerReligion: String = "",

    @get:PropertyName("partnerCommunity")
    @set:PropertyName("partnerCommunity")
    var partnerCommunity: String = "",

    @get:PropertyName("partnerEducation")
    @set:PropertyName("partnerEducation")
    var partnerEducation: String = "",

    @get:PropertyName("partnerCity")
    @set:PropertyName("partnerCity")
    var partnerCity: String = "",

    @get:PropertyName("partnerDiet")
    @set:PropertyName("partnerDiet")
    var partnerDiet: String = "",

    @get:PropertyName("hobbies")
    @set:PropertyName("hobbies")
    var hobbies: List<String> = emptyList(),

    @get:PropertyName("interests")
    @set:PropertyName("interests")
    var interests: List<String> = emptyList(),

    @get:PropertyName("photoUrls")
    @set:PropertyName("photoUrls")
    var photoUrls: List<String> = emptyList(),

    @get:PropertyName("shieldedPhotoUrls")
    @set:PropertyName("shieldedPhotoUrls")
    var shieldedPhotoUrls: List<String> = emptyList(),

    @ServerTimestamp
    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    var createdAt: Date? = null,

    @ServerTimestamp
    @get:PropertyName("updatedAt")
    @set:PropertyName("updatedAt")
    var updatedAt: Date? = null
)
