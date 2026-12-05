package com.example.data.model

/**
 * Comprehensive master dataset of all 28 States, 8 Union Territories,
 * their official districts, and associated major cities & towns across India.
 */
object IndiaLocationData {

    const val DEFAULT_COUNTRY = "India"

    val ALL_STATES_AND_UTS: List<String> = listOf(
        "Andhra Pradesh",
        "Arunachal Pradesh",
        "Assam",
        "Bihar",
        "Chhattisgarh",
        "Goa",
        "Gujarat",
        "Haryana",
        "Himachal Pradesh",
        "Jharkhand",
        "Karnataka",
        "Kerala",
        "Madhya Pradesh",
        "Maharashtra",
        "Manipur",
        "Meghalaya",
        "Mizoram",
        "Nagaland",
        "Odisha",
        "Punjab",
        "Rajasthan",
        "Sikkim",
        "Tamil Nadu",
        "Telangana",
        "Tripura",
        "Uttar Pradesh",
        "Uttarakhand",
        "West Bengal",
        "Andaman & Nicobar Islands",
        "Chandigarh",
        "Dadra & Nagar Haveli and Daman & Diu",
        "Delhi (NCR)",
        "Jammu & Kashmir",
        "Ladakh",
        "Lakshadweep",
        "Puducherry"
    )

    val STATE_DISTRICTS_MAP: Map<String, List<String>> = mapOf(
        "Maharashtra" to listOf(
            "Mumbai City", "Mumbai Suburban", "Pune", "Thane", "Nagpur", "Nashik",
            "Aurangabad / Chhatrapati Sambhajinagar", "Solapur", "Kolhapur", "Amravati",
            "Nanded", "Jalgaon", "Akola", "Latur", "Dhule", "Ahmednagar", "Chandrapur",
            "Parbhani", "Jalna", "Satara", "Beed", "Yavatmal", "Wardha", "Raigad",
            "Ratnagiri", "Sindhudurg", "Palghar", "Sangli", "Buldhana", "Bhandara",
            "Gondia", "Gadchiroli", "Hingoli", "Osmanabad / Dharashiv", "Nandurbar", "Washim"
        ),
        "Delhi (NCR)" to listOf(
            "New Delhi", "Central Delhi", "North Delhi", "South Delhi", "South West Delhi",
            "South East Delhi", "West Delhi", "North West Delhi", "North East Delhi",
            "East Delhi", "Shahdara", "Gurugram (NCR)", "Noida (NCR)", "Faridabad (NCR)", "Ghaziabad (NCR)"
        ),
        "Karnataka" to listOf(
            "Bengaluru Urban", "Bengaluru Rural", "Mysuru", "Hubballi-Dharwad", "Dakshina Kannada (Mangaluru)",
            "Belagavi", "Kalaburagi", "Davanagere", "Ballari", "Vijayapura", "Shivamogga",
            "Tumakuru", "Raichur", "Bidar", "Hassan", "Udupi", "Mandya", "Kolar",
            "Chikkamagaluru", "Bagalkot", "Gadag", "Chamarajanagar", "Chitradurga", "Haveri",
            "Kodagu", "Koppal", "Ramanagara", "Uttara Kannada", "Yadgir", "Vijayanagara"
        ),
        "Tamil Nadu" to listOf(
            "Chennai", "Coimbatore", "Madurai", "Tiruchirappalli", "Salem", "Tiruppur",
            "Erode", "Tirunelveli", "Vellore", "Thoothukudi", "Dindigul", "Thanjavur",
            "Ranipet", "Sivaganga", "Karur", "The Nilgiris", "Chengalpattu", "Cuddalore",
            "Dharmapuri", "Kallakurichi", "Kanchipuram", "Kanyakumari", "Krishnagiri",
            "Mayiladuthurai", "Nagapattinam", "Namakkal", "Perambalur", "Pudukkottai",
            "Ramanathapuram", "Tenkasi", "Theni", "Thiruvallur", "Thiruvarur", "Tirupathur",
            "Tiruvannamalai", "Villupuram", "Virudhunagar"
        ),
        "Uttar Pradesh" to listOf(
            "Lucknow", "Kanpur Nagar", "Gautam Buddha Nagar (Noida)", "Ghaziabad", "Agra",
            "Varanasi", "Meerut", "Prayagraj (Allahabad)", "Bareilly", "Aligarh", "Moradabad",
            "Saharanpur", "Gorakhpur", "Firozabad", "Jhansi", "Muzaffarnagar", "Mathura",
            "Ayodhya", "Rampur", "Shahjahanpur", "Farrukhabad", "Mau", "Hapur", "Etawah",
            "Mirzapur", "Bulandshahr", "Sambhal", "Amroha", "Hardoi", "Fatehpur", "Raebareli",
            "Jalaun", "Sitapur", "Bahraich", "Badaun", "Ballia", "Barabanki", "Basti", "Bijnor",
            "Chandauli", "Chitrakoot", "Deoria", "Etah", "Gonda", "Hamirpur", "Hathras", "Jaunpur",
            "Kannauj", "Kasganj", "Kaushambi", "Kushinagar", "Lalitpur", "Maharajganj", "Mahoba",
            "Mainpuri", "Pilibhit", "Pratapgarh", "Sant Kabir Nagar", "Shamli", "Siddharthnagar",
            "Sonbhadra", "Sultanpur", "Unnao"
        ),
        "Gujarat" to listOf(
            "Ahmedabad", "Surat", "Vadodara", "Rajkot", "Bhavnagar", "Jamnagar", "Junagadh",
            "Gandhinagar", "Anand", "Navsari", "Morbi", "Kheda (Nadiad)", "Surendranagar",
            "Bharuch", "Mehsana", "Kutch (Bhuj)", "Porbandar", "Valsad", "Panchmahal (Godhra)",
            "Patan", "Amreli", "Aravalli", "Banaskantha", "Botad", "Chhota Udaipur", "Dahod",
            "Dang", "Devbhumi Dwarka", "Gir Somnath", "Mahisagar", "Narmada", "Sabarkantha", "Tapi"
        ),
        "Telangana" to listOf(
            "Hyderabad", "Medchal-Malkajgiri", "Ranga Reddy", "Warangal", "Hanamkonda",
            "Nizamabad", "Khammam", "Karimnagar", "Peddapalli (Ramagundam)", "Mahbubnagar",
            "Nalgonda", "Adilabad", "Suryapet", "Siddipet", "Jagtial", "Nirmal",
            "Bhadradri Kothagudem", "Jayashankar Bhupalpally", "Jangaon", "Kamareddy",
            "Komaram Bheem", "Mahabubabad", "Mancherial", "Medak", "Mulugu", "Nagarkurnool",
            "Narayanpet", "Rajanna Sircilla", "Sangareddy", "Vikarabad", "Wanaparthy", "Yadadri Bhuvanagiri"
        ),
        "Kerala" to listOf(
            "Thiruvananthapuram", "Ernakulam (Kochi)", "Kozhikode", "Kollam", "Thrissur",
            "Kannur", "Alappuzha", "Kottayam", "Palakkad", "Malappuram", "Kasaragod",
            "Pathanamthitta", "Idukki", "Wayanad"
        ),
        "West Bengal" to listOf(
            "Kolkata", "North 24 Parganas", "South 24 Parganas", "Howrah", "Hooghly",
            "Paschim Bardhaman (Asansol/Durgapur)", "Purba Bardhaman", "Darjeeling",
            "Jalpaiguri", "Siliguri", "Malda", "Murshidabad", "Nadia", "Paschim Medinipur",
            "Purba Medinipur", "Birbhum", "Bankura", "Purulia", "Cooch Behar", "Uttar Dinajpur",
            "Dakshin Dinajpur", "Alipurduar", "Jhargram", "Kalimpong"
        ),
        "Rajasthan" to listOf(
            "Jaipur", "Jodhpur", "Kota", "Bikaner", "Ajmer", "Udaipur", "Bhilwara", "Alwar",
            "Bharatpur", "Sikar", "Pali", "Sri Ganganagar", "Barmer", "Chittorgarh", "Churu",
            "Dausa", "Dholpur", "Dungarpur", "Hanumangarh", "Jaisalmer", "Jalore", "Jhalawar",
            "Jhunjhunu", "Karauli", "Nagaur", "Pratapgarh", "Rajsamand", "Sawai Madhopur",
            "Sirohi", "Tonk"
        ),
        "Punjab" to listOf(
            "Ludhiana", "Amritsar", "Jalandhar", "Patiala", "Bathinda", "SAS Nagar (Mohali)",
            "Hoshiarpur", "Pathankot", "Moga", "Firozpur", "Kapurthala", "Barnala", "Faridkot",
            "Fatehgarh Sahib", "Fazilka", "Gurdaspur", "Malerkotla", "Mansa", "Muktsar",
            "Rupnagar", "Sangrur", "SBS Nagar", "Tarn Taran"
        ),
        "Madhya Pradesh" to listOf(
            "Indore", "Bhopal", "Jabalpur", "Gwalior", "Ujjain", "Sagar", "Dewas", "Satna",
            "Ratlam", "Rewa", "Chhindwara", "Singrauli", "Burhanpur", "Khandwa", "Bhind",
            "Shivpuri", "Vidisha", "Damoh", "Balaghat", "Betul", "Datia", "Dhar", "Hoshangabad",
            "Katni", "Khargone", "Mandla", "Mandsaur", "Morena", "Narsinghpur", "Neemuch",
            "Panna", "Raisen", "Rajgarh", "Sehore", "Seoni", "Shahdol", "Shajapur", "Tikamgarh"
        ),
        "Bihar" to listOf(
            "Patna", "Gaya", "Bhagalpur", "Muzaffarpur", "Purnia", "Darbhanga",
            "Nalanda (Bihar Sharif)", "Bhojpur (Arrah)", "Begusarai", "Katihar", "Munger",
            "Saran (Chhapra)", "East Champaran (Motihari)", "West Champaran (Bettiah)",
            "Saharsa", "Rohtas (Sasaram)", "Vaishali (Hajipur)", "Siwan", "Samastipur",
            "Araria", "Aurangabad", "Banka", "Buxar", "Gopalganj", "Jamui", "Jehanabad",
            "Kaimur", "Khagaria", "Kishanganj", "Lakhisarai", "Madhepura", "Madhubani",
            "Nawada", "Sheikhpura", "Sheohar", "Sitamarhi", "Supaul"
        ),
        "Andhra Pradesh" to listOf(
            "Visakhapatnam", "Krishna (Vijayawada)", "Guntur", "SPS Nellore", "Tirupati",
            "Kurnool", "Kakinada", "East Godavari (Rajahmundry)", "YSR Kadapa", "Ananthapuramu",
            "Chittoor", "Srikakulam", "Vizianagaram", "Prakasam (Ongole)", "Eluru",
            "West Godavari", "Nandyal", "Anakapalli", "Bapatla", "Konaseema", "Palnadu",
            "Sri Sathya Sai", "Annamayya"
        ),
        "Haryana" to listOf(
            "Gurugram", "Faridabad", "Panipat", "Ambala", "Yamunanagar", "Rohtak", "Hisar",
            "Karnal", "Sonipat", "Panchkula", "Sirsa", "Bhiwani", "Jhajjar (Bahadurgarh)",
            "Jind", "Kurukshetra", "Kaithal", "Rewari", "Palwal", "Charkhi Dadri", "Fatehabad",
            "Mahendragarh", "Nuh"
        ),
        "Odisha" to listOf(
            "Khordha (Bhubaneswar)", "Cuttack", "Sundargarh (Rourkela)", "Ganjam (Berhampur)",
            "Sambalpur", "Puri", "Balasore", "Bhadrak", "Mayurbhanj (Baripada)", "Jharsuguda",
            "Koraput", "Bargarh", "Rayagada", "Angul", "Balangir", "Dhenkanal", "Jagatsinghpur",
            "Jajpur", "Kalahandi", "Kendrapara", "Kendujhar"
        ),
        "Assam" to listOf(
            "Kamrup Metropolitan (Guwahati)", "Dibrugarh", "Cachar (Silchar)", "Jorhat",
            "Nagaon", "Tinsukia", "Sonitpur (Tezpur)", "Bongaigaon", "Karimganj", "Sivasagar",
            "Goalpara", "Barpeta", "Dhubri", "Lakhimpur", "Darrang", "Golaghat", "Kokrajhar"
        ),
        "Jharkhand" to listOf(
            "Ranchi", "East Singhbhum (Jamshedpur)", "Dhanbad", "Bokaro", "Deoghar",
            "Hazaribagh", "Giridih", "Ramgarh", "Palamu (Medininagar)", "West Singhbhum",
            "Dumka", "Chatra", "Garhwa", "Godda", "Gumla", "Koderma", "Latehar", "Sahibganj"
        ),
        "Uttarakhand" to listOf(
            "Dehradun", "Haridwar", "Nainital (Haldwani)", "Udham Singh Nagar (Rudrapur/Kashipur)",
            "Almora", "Pauri Garhwal", "Tehri Garhwal", "Pithoragarh", "Chamoli", "Uttarkashi",
            "Bageshwar", "Champawat", "Rudraprayag"
        ),
        "Himachal Pradesh" to listOf(
            "Shimla", "Kangra (Dharamshala)", "Solan", "Mandi", "Kullu", "Bilaspur",
            "Hamirpur", "Una", "Chamba", "Sirmaur", "Kinnaur", "Lahaul & Spiti"
        ),
        "Chhattisgarh" to listOf(
            "Raipur", "Durg (Bhilai)", "Bilaspur", "Korba", "Rajnandgaon", "Bastar (Jagdalpur)",
            "Surguja (Ambikapur)", "Raigarh", "Dhamtari", "Mahasamund", "Janjgir-Champa", "Kanker"
        ),
        "Goa" to listOf(
            "North Goa (Panaji/Mapusa)", "South Goa (Margao/Vasco da Gama)"
        ),
        "Jammu & Kashmir" to listOf(
            "Srinagar", "Jammu", "Anantnag", "Baramulla", "Kathua", "Udhampur", "Budgam",
            "Kupwara", "Pulwama", "Poonch", "Rajouri", "Bandipora", "Doda", "Ganderbal", "Kulgam"
        ),
        "Ladakh" to listOf(
            "Leh", "Kargil"
        ),
        "Chandigarh" to listOf(
            "Chandigarh"
        ),
        "Puducherry" to listOf(
            "Puducherry", "Karaikal", "Mahe", "Yanam"
        ),
        "Tripura" to listOf(
            "West Tripura (Agartala)", "Gomati (Udaipur)", "North Tripura (Dharmanagar)", "Unakoti", "South Tripura"
        ),
        "Meghalaya" to listOf(
            "East Khasi Hills (Shillong)", "West Garo Hills (Tura)", "West Jaintia Hills (Jowai)", "Ri-Bhoi (Nongpoh)"
        ),
        "Manipur" to listOf(
            "Imphal West", "Imphal East", "Thoubal", "Bishnupur", "Churachandpur", "Ukhrul", "Senapati"
        ),
        "Nagaland" to listOf(
            "Kohima", "Dimapur", "Mokokchung", "Tuensang", "Wokha", "Zunheboto", "Mon", "Chümoukedima"
        ),
        "Mizoram" to listOf(
            "Aizawl", "Lunglei", "Champhai", "Serchhip", "Kolasib", "Lawngtlai", "Saiha"
        ),
        "Arunachal Pradesh" to listOf(
            "Papum Pare (Itanagar)", "Tawang", "West Kameng (Bomdila)", "East Siang (Pasighat)", "Lohit (Tezu)", "Changlang"
        ),
        "Sikkim" to listOf(
            "East Sikkim (Gangtok)", "South Sikkim (Namchi)", "West Sikkim (Geyzing)", "North Sikkim (Mangan)", "Pakyong"
        ),
        "Andaman & Nicobar Islands" to listOf(
            "South Andaman (Port Blair)", "North & Middle Andaman", "Nicobar"
        ),
        "Dadra & Nagar Haveli and Daman & Diu" to listOf(
            "Daman", "Diu", "Dadra & Nagar Haveli (Silvassa)"
        ),
        "Lakshadweep" to listOf(
            "Lakshadweep (Kavaratti)", "Agatti", "Amini", "Andrott"
        )
    )

    val DISTRICT_CITIES_MAP: Map<String, List<String>> = mapOf(
        // Maharashtra
        "Mumbai City" to listOf("Mumbai", "South Mumbai", "Colaba", "Dadar", "Fort", "Worli", "Byculla", "Marine Lines"),
        "Mumbai Suburban" to listOf("Andheri", "Bandra", "Borivali", "Goregaon", "Malad", "Juhu", "Kandivali", "Ghatkopar", "Kurla", "Mulund", "Powai", "Vile Parle", "Chembur", "Santacruz"),
        "Pune" to listOf("Pune", "Pimpri-Chinchwad", "Hinjawadi", "Kothrud", "Wakad", "Baner", "Viman Nagar", "Hadapsar", "Kalyani Nagar", "Aundh", "Shivajinagar", "Baramati", "Talegaon", "Lonavala"),
        "Thane" to listOf("Thane", "Kalyan", "Dombivli", "Ulhasnagar", "Bhiwandi", "Badlapur", "Ambernath", "Mumbra", "Diva"),
        "Palghar" to listOf("Vasai", "Virar", "Palghar", "Nallasopara", "Dahanu", "Boisar", "Jawhar"),
        "Nagpur" to listOf("Nagpur", "Kamptee", "Ramtek", "Umred", "Katol", "Kalameshwar"),
        "Nashik" to listOf("Nashik", "Malegaon", "Sinnar", "Deolali", "Ozar", "Igatpuri", "Trimbak"),
        "Aurangabad / Chhatrapati Sambhajinagar" to listOf("Chhatrapati Sambhajinagar", "Aurangabad", "Paithan", "Vaijapur", "Gangapur", "Kannad", "Sillod"),
        "Solapur" to listOf("Solapur", "Pandharpur", "Barshi", "Akkalkot", "Mohol", "Karmala"),
        "Kolhapur" to listOf("Kolhapur", "Ichalkaranji", "Jaysingpur", "Gadhinglaj", "Kagal"),
        "Amravati" to listOf("Amravati", "Achalpur", "Anjangaon", "Warud", "Morshi"),
        "Nanded" to listOf("Nanded", "Loha", "Degloor", "Mudkhed", "Kinwat"),
        "Jalgaon" to listOf("Jalgaon", "Bhusawal", "Chalisgaon", "Amalner", "Pachora"),
        "Akola" to listOf("Akola", "Akot", "Balapur", "Murtizapur"),
        "Latur" to listOf("Latur", "Udgir", "Ahmedpur", "Ausa", "Nilanga"),
        "Raigad" to listOf("Navi Mumbai (Panvel)", "Panvel", "Kharghar", "Alibaug", "Khopoli", "Mahad", "Karjat", "Pen", "Roha"),

        // Delhi (NCR)
        "New Delhi" to listOf("Connaught Place", "Chanakyapuri", "Barakhamba", "Gole Market"),
        "South Delhi" to listOf("Hauz Khas", "Saket", "Greater Kailash", "Vasant Kunj", "Lajpat Nagar", "Malviya Nagar", "Defence Colony", "Green Park"),
        "South West Delhi" to listOf("Dwarka", "Vasant Vihar", "Najafgarh", "Palam", "Janakpuri"),
        "West Delhi" to listOf("Rajouri Garden", "Punjabi Bagh", "Patel Nagar", "Tilak Nagar", "Paschim Vihar"),
        "North West Delhi" to listOf("Rohini", "Pitampura", "Shalimar Bagh", "Ashok Vihar", "Prashant Vihar"),
        "Central Delhi" to listOf("Karol Bagh", "Pahar Ganj", "Daryaganj", "Rajender Nagar"),
        "Gurugram (NCR)" to listOf("Gurugram", "DLF Cyber City", "Golf Course Road", "Sohna Road", "Udyog Vihar", "Palam Vihar", "Manesar"),
        "Noida (NCR)" to listOf("Noida", "Greater Noida", "Noida Expressway", "Sector 62", "Sector 18", "Sector 137"),
        "Faridabad (NCR)" to listOf("Faridabad", "Ballabhgarh", "NIT Faridabad", "Neharpar"),
        "Ghaziabad (NCR)" to listOf("Ghaziabad", "Indirapuram", "Vaishali", "Vasundhara", "Raj Nagar Extension", "Crossings Republik"),

        // Karnataka
        "Bengaluru Urban" to listOf("Bengaluru", "Whitefield", "Koramangala", "Indiranagar", "HSR Layout", "Electronic City", "Jayanagar", "JP Nagar", "Marathahalli", "Bellandur", "BTM Layout", "Hebbal", "Malleshwaram", "Yelahanka", "Banashankari", "Rajajinagar"),
        "Mysuru" to listOf("Mysuru", "Nanjangud", "Hunsur", "T. Narasipura", "K.R. Nagar"),
        "Dakshina Kannada (Mangaluru)" to listOf("Mangaluru", "Surathkal", "Bantwal", "Puttur", "Belthangady", "Moodabidri"),
        "Hubballi-Dharwad" to listOf("Hubballi", "Dharwad", "Navanagar", "Vidyanagar"),
        "Belagavi" to listOf("Belagavi", "Gokak", "Chikodi", "Bailhongal", "Athani"),

        // Tamil Nadu
        "Chennai" to listOf("Chennai", "Adyar", "T. Nagar", "Anna Nagar", "Velachery", "Mylapore", "Guindy", "Tambaram", "OMR", "Porur", "Nungambakkam", "Alwarpet", "Besant Nagar", "Chromepet"),
        "Coimbatore" to listOf("Coimbatore", "RS Puram", "Gandhipuram", "Peelamedu", "Saravanampatti", "Pollachi", "Mettupalayam"),
        "Madurai" to listOf("Madurai", "KK Nagar", "Anna Nagar (Madurai)", "Melur", "Thirumangalam"),
        "Tiruchirappalli" to listOf("Tiruchirappalli (Trichy)", "Srirangam", "Thillai Nagar", "KK Nagar (Trichy)", "Manapparai"),
        "Salem" to listOf("Salem", "Suramangalam", "Fairlands", "Hasthampatti", "Attur"),

        // Telangana
        "Hyderabad" to listOf("Hyderabad", "Secunderabad", "Gachibowli", "Hitec City", "Madhapur", "Banjara Hills", "Jubilee Hills", "Kondapur", "Kukatpally", "Ameerpet", "Dilsukhnagar", "Begumpet", "Miyapur", "Manikonda", "Toli Chowki"),
        "Medchal-Malkajgiri" to listOf("Kompally", "Malkajgiri", "Alwal", "Medchal", "Quthbullapur", "Bowenpally"),
        "Ranga Reddy" to listOf("Shamshabad", "Rajendranagar", "Serilingampally", "LB Nagar", "Hayathnagar", "Maheshwaram"),
        "Warangal" to listOf("Warangal", "Kazipet", "Hanamkonda"),

        // Gujarat
        "Ahmedabad" to listOf("Ahmedabad", "Satellite", "SG Highway", "Bodakdev", "Vastrapur", "Navrangpura", "Maninagar", "Prahlad Nagar", "Chandkheda", "Bopal", "Gota", "Thaltej"),
        "Surat" to listOf("Surat", "Adajan", "Vesu", "Varachha", "Piplod", "Katargam", "Rander", "Udhna"),
        "Vadodara" to listOf("Vadodara", "Alkapuri", "Akota", "Manjalpur", "Fatehgunj", "Karelibaug", "Sayajigunj", "Gotri"),
        "Rajkot" to listOf("Rajkot", "Kalawad Road", "University Road", "Yagnik Road", "150 Feet Ring Road"),

        // West Bengal
        "Kolkata" to listOf("Kolkata", "Salt Lake (Bidhannagar)", "New Town", "Ballygunge", "Alipore", "Park Street", "Dum Dum", "Behala", "Garia", "Jadavpur", "Shyambazar", "Tollygunge", "Howrah"),
        "Paschim Bardhaman (Asansol/Durgapur)" to listOf("Asansol", "Durgapur", "Raniganj", "Kulti", "Jamuria"),
        "Darjeeling" to listOf("Siliguri", "Darjeeling", "Kurseong", "Mirik"),

        // Kerala
        "Ernakulam (Kochi)" to listOf("Kochi", "Ernakulam", "Kakkanad (Infopark)", "Edappally", "Fort Kochi", "Aluva", "Tripunithura", "Palarivattom", "Vyttila"),
        "Thiruvananthapuram" to listOf("Thiruvananthapuram", "Technopark", "Kazhakkoottam", "Kowdiar", "Pattom", "Vellayambalam", "Neyyattinkara"),
        "Kozhikode" to listOf("Kozhikode (Calicut)", "Feroke", "Koyilandy", "Vadakara"),

        // Uttar Pradesh
        "Lucknow" to listOf("Lucknow", "Gomti Nagar", "Hazratganj", "Aliganj", "Indira Nagar", "Mahanagar", "Vikas Nagar", "Jankipuram", "Aashiana"),
        "Kanpur Nagar" to listOf("Kanpur", "Civil Lines", "Swaroop Nagar", "Kakadeo", "Kidwai Nagar", "Govind Nagar"),
        "Varanasi" to listOf("Varanasi", "Bhelupur", "Lanka", "Sigra", "Cantonment", "Shivpur"),
        "Agra" to listOf("Agra", "Tajganj", "Sanjay Place", "Dayalbagh", "Kamla Nagar", "Sikandra"),
        "Prayagraj (Allahabad)" to listOf("Prayagraj", "Civil Lines", "Georgetown", "Allahpur", "Tagore Town", "Naini")
    )

    fun getStates(): List<String> = ALL_STATES_AND_UTS

    fun getDistrictsForState(state: String): List<String> {
        val matchedKey = STATE_DISTRICTS_MAP.keys.firstOrNull { it.equals(state.trim(), ignoreCase = true) }
        return if (matchedKey != null) {
            STATE_DISTRICTS_MAP[matchedKey] ?: emptyList()
        } else {
            // General default districts if state is not matched
            listOf("Central District", "North District", "South District", "East District", "West District")
        }
    }

    fun getCitiesForDistrict(state: String, district: String): List<String> {
        val trimmedDistrict = district.trim()
        val matchedKey = DISTRICT_CITIES_MAP.keys.firstOrNull { it.equals(trimmedDistrict, ignoreCase = true) }
        if (matchedKey != null) {
            return DISTRICT_CITIES_MAP[matchedKey] ?: emptyList()
        }

        // If not in direct district map, check if the district name itself can be the city name
        val baseName = trimmedDistrict.substringBefore(" (").substringBefore(" /")
        val stateDistricts = getDistrictsForState(state)
        val fallbackCities = stateDistricts.map { it.substringBefore(" (").substringBefore(" /") }.distinct()

        return if (baseName.isNotBlank() && !fallbackCities.contains(baseName)) {
            listOf(baseName) + fallbackCities
        } else {
            fallbackCities
        }
    }
}
