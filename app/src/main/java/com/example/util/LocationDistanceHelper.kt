package com.example.util

import com.example.data.local.entity.MatrimonyProfileEntity
import com.example.data.local.entity.UserProfileEntity
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Calculates geographic distance (km) between users using explicit latitude/longitude
 * coordinates when available, with automatic city/district/state coordinate fallback.
 */
object LocationDistanceHelper {

    data class GeoPoint(val lat: Double, val lon: Double)

    private val runtimeCoordinates = ConcurrentHashMap<String, GeoPoint>()

    fun registerCoordinates(uid: String, latitude: Double, longitude: Double) {
        if (uid.isBlank()) return
        if (latitude == 0.0 && longitude == 0.0) return
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return
        runtimeCoordinates[uid.trim()] = GeoPoint(latitude, longitude)
    }

    fun clearRuntimeCoordinates() {
        runtimeCoordinates.clear()
    }

    fun getRegisteredCoordinates(uid: String): GeoPoint? {
        if (uid.isBlank()) return null
        return runtimeCoordinates[uid.trim()]
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val originLat = Math.toRadians(lat1)
        val destLat = Math.toRadians(lat2)

        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(originLat) * cos(destLat) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun distanceKm(
        user: UserProfileEntity?,
        candidate: MatrimonyProfileEntity,
        userOverrideCoords: GeoPoint? = null,
        candidateOverrideCoords: GeoPoint? = null
    ): Double? {
        if (user == null && userOverrideCoords == null) return null

        val userUid = user?.authUserId?.trim().orEmpty()
        val userCoords = userOverrideCoords
            ?: getRegisteredCoordinates(userUid)
            ?: resolveLocationCoordinates(user?.city.orEmpty(), user?.district.orEmpty(), user?.state.orEmpty())

        val candCoords = candidateOverrideCoords
            ?: getRegisteredCoordinates(candidate.id)
            ?: resolveLocationCoordinates(candidate.city, "", candidate.state)

        // Exact same city/town check even if smaller town is absent from lookup table
        val normUserCity = normalizePlaceName(user?.city.orEmpty())
        val normCandCity = normalizePlaceName(candidate.city)
        if (normUserCity.isNotBlank() && normUserCity == normCandCity) {
            return if (userCoords != null && candCoords != null) {
                haversineKm(userCoords.lat, userCoords.lon, candCoords.lat, candCoords.lon)
            } else {
                0.0
            }
        }

        if (userCoords == null || candCoords == null) return null
        return haversineKm(userCoords.lat, userCoords.lon, candCoords.lat, candCoords.lon)
    }

    fun formatDistanceBadge(distanceKm: Double?): String? {
        if (distanceKm == null) return null
        val rounded = distanceKm.roundToInt().coerceAtLeast(0)
        return when {
            rounded <= 2 -> "Same City"
            else -> "$rounded km away"
        }
    }

    fun resolveLocationCoordinates(
        city: String,
        district: String = "",
        state: String = ""
    ): GeoPoint? {
        val candidates = listOf(city, district, state)
            .map { normalizePlaceName(it) }
            .filter { it.isNotBlank() }

        for (place in candidates) {
            CITY_COORDINATES[place]?.let { return it }
            // Split composite names like "aurangabad / chhatrapati sambhajinagar"
            val slashParts = place.split("/", ",", "-").map { normalizePlaceName(it) }.filter { it.isNotBlank() }
            for (part in slashParts) {
                CITY_COORDINATES[part]?.let { return it }
            }
            // Partial token match for district/city variants like "mumbai suburban" -> "mumbai"
            val matchedKey = CITY_COORDINATES.keys.firstOrNull { key ->
                place.contains(key) || (place.length >= 4 && key.contains(place))
            }
            if (matchedKey != null) return CITY_COORDINATES[matchedKey]
        }

        val normState = normalizePlaceName(state)
        if (normState.isNotBlank()) {
            STATE_CENTER_COORDINATES[normState]?.let { return it }
            val stateKey = STATE_CENTER_COORDINATES.keys.firstOrNull { normState.contains(it) || it.contains(normState) }
            if (stateKey != null) return STATE_CENTER_COORDINATES[stateKey]
        }
        return null
    }

    private fun normalizePlaceName(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private val CITY_COORDINATES: Map<String, GeoPoint> = mapOf(
        // Maharashtra
        "mumbai" to GeoPoint(19.0760, 72.8777),
        "mumbai city" to GeoPoint(19.0760, 72.8777),
        "mumbai suburban" to GeoPoint(19.1136, 72.8697),
        "navi mumbai" to GeoPoint(19.0330, 73.0297),
        "thane" to GeoPoint(19.2183, 72.9781),
        "kalyan" to GeoPoint(19.2403, 73.1305),
        "vasai" to GeoPoint(19.3919, 72.8397),
        "palghar" to GeoPoint(19.6967, 72.7699),
        "panvel" to GeoPoint(18.9894, 73.1175),
        "pune" to GeoPoint(18.5204, 73.8567),
        "pimpri chinchwad" to GeoPoint(18.6298, 73.7997),
        "nashik" to GeoPoint(19.9975, 73.7898),
        "nagpur" to GeoPoint(21.1458, 79.0882),
        "aurangabad" to GeoPoint(19.8762, 75.3433),
        "chhatrapati sambhajinagar" to GeoPoint(19.8762, 75.3433),
        "solapur" to GeoPoint(17.6599, 75.9064),
        "kolhapur" to GeoPoint(16.7050, 74.2433),
        "amravati" to GeoPoint(20.9320, 77.7523),
        "nanded" to GeoPoint(19.1383, 77.3210),
        "jalgaon" to GeoPoint(21.0077, 75.5626),
        "akola" to GeoPoint(20.7002, 77.0082),
        "ahmednagar" to GeoPoint(19.0948, 74.7480),
        "satara" to GeoPoint(17.6805, 74.0183),
        "sangli" to GeoPoint(16.8524, 74.5815),
        // Delhi NCR & North
        "delhi" to GeoPoint(28.6139, 77.2090),
        "new delhi" to GeoPoint(28.6139, 77.2090),
        "gurugram" to GeoPoint(28.4595, 77.0266),
        "gurgaon" to GeoPoint(28.4595, 77.0266),
        "noida" to GeoPoint(28.5355, 77.3910),
        "greater noida" to GeoPoint(28.4744, 77.5040),
        "faridabad" to GeoPoint(28.4089, 77.3178),
        "ghaziabad" to GeoPoint(28.6692, 77.4538),
        "chandigarh" to GeoPoint(30.7333, 76.7794),
        "mohali" to GeoPoint(30.7046, 76.7179),
        "panchkula" to GeoPoint(30.6942, 76.8606),
        "ludhiana" to GeoPoint(30.9010, 75.8573),
        "amritsar" to GeoPoint(31.6340, 74.8723),
        "jalandhar" to GeoPoint(31.3260, 75.5762),
        "patiala" to GeoPoint(30.3398, 76.3869),
        "jaipur" to GeoPoint(26.9124, 75.7873),
        "jodhpur" to GeoPoint(26.2389, 73.0243),
        "udaipur" to GeoPoint(24.5854, 73.7125),
        "kota" to GeoPoint(25.2138, 75.8648),
        "ajmer" to GeoPoint(26.4499, 74.6399),
        "bikaner" to GeoPoint(28.0229, 73.3119),
        "alwar" to GeoPoint(27.5530, 76.6346),
        "lucknow" to GeoPoint(26.8467, 80.9462),
        "kanpur" to GeoPoint(26.4499, 80.3319),
        "agra" to GeoPoint(27.1767, 78.0081),
        "varanasi" to GeoPoint(25.3176, 82.9739),
        "prayagraj" to GeoPoint(25.4358, 81.8463),
        "allahabad" to GeoPoint(25.4358, 81.8463),
        "meerut" to GeoPoint(28.9845, 77.7064),
        "bareilly" to GeoPoint(28.3670, 79.4304),
        "aligarh" to GeoPoint(27.8974, 78.0880),
        "moradabad" to GeoPoint(28.8386, 78.7733),
        "gorakhpur" to GeoPoint(26.7606, 83.3732),
        "mathura" to GeoPoint(27.4924, 77.6737),
        "dehradun" to GeoPoint(30.3165, 78.0322),
        "haridwar" to GeoPoint(29.9457, 78.1642),
        "shimla" to GeoPoint(31.1048, 77.1734),
        "jammu" to GeoPoint(32.7266, 74.8570),
        "srinagar" to GeoPoint(34.0837, 74.7973),
        // Karnataka
        "bengaluru" to GeoPoint(12.9716, 77.5946),
        "bangalore" to GeoPoint(12.9716, 77.5946),
        "mysuru" to GeoPoint(12.2958, 76.6394),
        "mysore" to GeoPoint(12.2958, 76.6394),
        "mangaluru" to GeoPoint(12.9141, 74.8560),
        "mangalore" to GeoPoint(12.9141, 74.8560),
        "hubballi" to GeoPoint(15.3647, 75.1240),
        "hubli" to GeoPoint(15.3647, 75.1240),
        "belagavi" to GeoPoint(15.8497, 74.4977),
        "udupi" to GeoPoint(13.3409, 74.7421),
        // Telangana & Andhra Pradesh
        "hyderabad" to GeoPoint(17.3850, 78.4867),
        "secunderabad" to GeoPoint(17.4399, 78.4983),
        "warangal" to GeoPoint(17.9689, 79.5941),
        "visakhapatnam" to GeoPoint(17.6868, 83.2185),
        "vijayawada" to GeoPoint(16.5062, 80.6480),
        "tirupati" to GeoPoint(13.6288, 79.4192),
        "guntur" to GeoPoint(16.3067, 80.4365),
        // Tamil Nadu & Kerala
        "chennai" to GeoPoint(13.0827, 80.2707),
        "coimbatore" to GeoPoint(11.0168, 76.9558),
        "madurai" to GeoPoint(9.9252, 78.1198),
        "tiruchirappalli" to GeoPoint(10.7905, 78.7047),
        "trichy" to GeoPoint(10.7905, 78.7047),
        "salem" to GeoPoint(11.6643, 78.1460),
        "vellore" to GeoPoint(12.9165, 79.1325),
        "puducherry" to GeoPoint(11.9416, 79.8083),
        "kochi" to GeoPoint(9.9312, 76.2673),
        "ernakulam" to GeoPoint(9.9816, 76.2999),
        "thiruvananthapuram" to GeoPoint(8.5241, 76.9366),
        "trivandrum" to GeoPoint(8.5241, 76.9366),
        "kozhikode" to GeoPoint(11.2588, 75.7804),
        "thrissur" to GeoPoint(10.5276, 76.2144),
        // West Bengal & East
        "kolkata" to GeoPoint(22.5726, 88.3639),
        "howrah" to GeoPoint(22.5958, 88.2636),
        "siliguri" to GeoPoint(26.7271, 88.3953),
        "durgapur" to GeoPoint(23.5204, 87.3119),
        "asansol" to GeoPoint(23.6739, 86.9524),
        "bhubaneswar" to GeoPoint(20.2961, 85.8245),
        "cuttack" to GeoPoint(20.4625, 85.8830),
        "patna" to GeoPoint(25.5941, 85.1376),
        "ranchi" to GeoPoint(23.3441, 85.3096),
        "jamshedpur" to GeoPoint(22.8046, 86.2029),
        "guwahati" to GeoPoint(26.1445, 91.7362),
        // Gujarat & Central
        "ahmedabad" to GeoPoint(23.0225, 72.5714),
        "gandhinagar" to GeoPoint(23.2156, 72.6369),
        "surat" to GeoPoint(21.1702, 72.8311),
        "vadodara" to GeoPoint(22.3072, 73.1812),
        "rajkot" to GeoPoint(22.3039, 70.8022),
        "bhavnagar" to GeoPoint(21.7645, 72.1519),
        "jamnagar" to GeoPoint(22.4707, 70.0577),
        "bhopal" to GeoPoint(23.2599, 77.4126),
        "indore" to GeoPoint(22.7196, 75.8577),
        "jabalpur" to GeoPoint(23.1815, 79.9864),
        "gwalior" to GeoPoint(26.2183, 78.1828),
        "raipur" to GeoPoint(21.2514, 81.6296),
        "bilaspur" to GeoPoint(22.0797, 82.1409),
        "panaji" to GeoPoint(15.4909, 73.8278),
        "goa" to GeoPoint(15.2993, 74.1240),
        // Major NRI hubs
        "dubai" to GeoPoint(25.2048, 55.2708),
        "abu dhabi" to GeoPoint(24.4539, 54.3773),
        "london" to GeoPoint(51.5072, -0.1276),
        "singapore" to GeoPoint(1.3521, 103.8198),
        "toronto" to GeoPoint(43.6532, -79.3832),
        "new york" to GeoPoint(40.7128, -74.0060),
        "san francisco" to GeoPoint(37.7749, -122.4194),
        "sydney" to GeoPoint(-33.8688, 151.2093)
    )

    private val STATE_CENTER_COORDINATES: Map<String, GeoPoint> = mapOf(
        "maharashtra" to GeoPoint(19.0760, 72.8777),
        "delhi" to GeoPoint(28.6139, 77.2090),
        "delhi ncr" to GeoPoint(28.6139, 77.2090),
        "karnataka" to GeoPoint(12.9716, 77.5946),
        "tamil nadu" to GeoPoint(13.0827, 80.2707),
        "telangana" to GeoPoint(17.3850, 78.4867),
        "andhra pradesh" to GeoPoint(16.5062, 80.6480),
        "kerala" to GeoPoint(9.9312, 76.2673),
        "gujarat" to GeoPoint(23.0225, 72.5714),
        "rajasthan" to GeoPoint(26.9124, 75.7873),
        "uttar pradesh" to GeoPoint(26.8467, 80.9462),
        "uttarakhand" to GeoPoint(30.3165, 78.0322),
        "punjab" to GeoPoint(30.9010, 75.8573),
        "haryana" to GeoPoint(28.4595, 77.0266),
        "west bengal" to GeoPoint(22.5726, 88.3639),
        "madhya pradesh" to GeoPoint(23.2599, 77.4126),
        "bihar" to GeoPoint(25.5941, 85.1376),
        "jharkhand" to GeoPoint(23.3441, 85.3096),
        "odisha" to GeoPoint(20.2961, 85.8245),
        "chhattisgarh" to GeoPoint(21.2514, 81.6296),
        "assam" to GeoPoint(26.1445, 91.7362),
        "goa" to GeoPoint(15.2993, 74.1240),
        "himachal pradesh" to GeoPoint(31.1048, 77.1734),
        "jammu & kashmir" to GeoPoint(34.0837, 74.7973),
        "jammu and kashmir" to GeoPoint(34.0837, 74.7973),
        "chandigarh" to GeoPoint(30.7333, 76.7794),
        "puducherry" to GeoPoint(11.9416, 79.8083)
    )
}
