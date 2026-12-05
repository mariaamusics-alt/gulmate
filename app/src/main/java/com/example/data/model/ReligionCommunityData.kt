package com.example.data.model

/**
 * Master Religion and Community/Caste datasets for Indian Matrimonial onboarding.
 * Communities are dynamically bound to the selected Religion.
 */
object ReligionCommunityData {

    val RELIGIONS: List<String> = listOf(
        "Hindu",
        "Muslim",
        "Sikh",
        "Christian",
        "Jain",
        "Buddhist",
        "Parsi",
        "Jewish",
        "Other"
    )

    private val COMMUNITIES_MAP: Map<String, List<String>> = mapOf(
        "Hindu" to listOf(
            "Brahmin",
            "Brahmin - Gaur",
            "Brahmin - Kanyakubj",
            "Brahmin - Saryupareen",
            "Brahmin - Maithil",
            "Brahmin - Bengali",
            "Brahmin - Mohyal",
            "Brahmin - Saraswat",
            "Brahmin - Iyer",
            "Brahmin - Iyengar",
            "Brahmin - Smartha",
            "Brahmin - Deshastha",
            "Brahmin - Kokanastha",
            "Brahmin - Karhade",
            "Brahmin - Havyaka",
            "Kshatriya",
            "Rajput",
            "Maratha",
            "Reddy",
            "Nair",
            "Kayastha",
            "Yadav",
            "Jat",
            "Agarwal",
            "Gupta",
            "Bania",
            "Khatri",
            "Arora",
            "Lingayat",
            "Vokkaliga",
            "Patel / Patidar",
            "Lohana",
            "Maheshwari",
            "Khandelwal",
            "Oswal",
            "Mathur",
            "Bhatia",
            "Saini",
            "Gujjar",
            "Meena",
            "Bishnoi",
            "Vishwakarma",
            "Mudaliar",
            "Chettiar",
            "Pillai",
            "Nadar",
            "Thevar",
            "Ezhava",
            "Thiyya",
            "Kamma",
            "Kapu",
            "Velama",
            "Balija",
            "Kuruba",
            "Gowda",
            "Vanniyar",
            "Gounder",
            "SC / ST",
            "Other"
        ),
        "Muslim" to listOf(
            "Sunni",
            "Shia",
            "Hanafi",
            "Shafi",
            "Maliki",
            "Hanbali",
            "Syed",
            "Sheikh",
            "Pathan",
            "Mughal",
            "Ansari",
            "Qureshi",
            "Siddiqui",
            "Farooqi",
            "Usmani",
            "Abbasi",
            "Alvi",
            "Malik",
            "Mansoori",
            "Memon",
            "Bohra",
            "Dawoodi Bohra",
            "Khoja",
            "Arain",
            "Rayeen",
            "Saifi",
            "Shah",
            "Khan",
            "Other"
        ),
        "Sikh" to listOf(
            "Jat Sikh",
            "Ramgarhia",
            "Khatri",
            "Arora",
            "Ramdasia",
            "Ahluwalia",
            "Mazhabi",
            "Saini",
            "Kamboj",
            "Labana",
            "Ravidasia",
            "Bhatra",
            "Mahton",
            "Chhimba",
            "Nai",
            "Other"
        ),
        "Christian" to listOf(
            "Roman Catholic",
            "Catholic",
            "Protestant",
            "Syrian Catholic",
            "Pentecostal",
            "Baptist",
            "Mar Thoma",
            "CSI (Church of South India)",
            "CNI (Church of North India)",
            "Jacobite",
            "Orthodox",
            "Methodist",
            "Presbyterian",
            "Adventist",
            "Lutheran",
            "Evangelical",
            "Knanaya",
            "Anglo-Indian",
            "Other"
        ),
        "Jain" to listOf(
            "Digambar",
            "Shwetambar",
            "Oswal",
            "Porwal",
            "Khandelwal",
            "Agarwal Jain",
            "Shrimal",
            "Terapanthi",
            "Murtipujak",
            "Sthanakvasi",
            "Bisa Agarwal",
            "Parwar",
            "Jaiswal",
            "Saitwal",
            "Other"
        ),
        "Buddhist" to listOf(
            "Navayana (Neo-Buddhist)",
            "Mahayana",
            "Theravada",
            "Tibetan",
            "Nichiren",
            "Other"
        ),
        "Parsi" to listOf(
            "Parsi",
            "Irani",
            "Zoroastrian",
            "Other"
        ),
        "Jewish" to listOf(
            "Bene Israel",
            "Baghdadi",
            "Cochin",
            "Ephraim",
            "Other"
        ),
        "Other" to listOf(
            "Other"
        )
    )

    fun getCommunitiesForReligion(religion: String): List<String> {
        val trimmed = religion.trim()
        val matchedKey = COMMUNITIES_MAP.keys.firstOrNull { it.equals(trimmed, ignoreCase = true) }
        return COMMUNITIES_MAP[matchedKey] ?: listOf("Other")
    }

    fun searchCommunities(religion: String, query: String): List<String> {
        val list = getCommunitiesForReligion(religion)
        if (query.isBlank()) return list
        return list.filter { it.contains(query, ignoreCase = true) }
    }
}
