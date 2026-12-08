package com.example.model

data class AgroProductCatalogItem(
    val name: String,
    val company: String,
    val moa: String,
    val category: String,
    val defaultDose: String,
    val defaultUnit: String
)

data class DealerPreset(
    val shopName: String,
    val ownerName: String,
    val phone: String,
    val location: String
)

object AgriCatalog {
    val maharashtraDistricts = listOf(
        "Ahmednagar", "Akola", "Amravati", "Beed", "Bhandara", "Buldhana",
        "Chandrapur", "Chhatrapati Sambhajinagar (Aurangabad)", "Dhule", "Gadchiroli",
        "Gondia", "Hingoli", "Jalgaon", "Jalna", "Kolhapur", "Latur",
        "Mumbai City", "Mumbai Suburban", "Nagpur", "Nanded", "Nandurbar",
        "Nashik", "Osmanabad (Dharashiv)", "Palghar", "Parbhani", "Pune",
        "Raigad", "Ratnagiri", "Sangli", "Satara", "Sindhudurg", "Solapur",
        "Thane", "Wardha", "Washim", "Yavatmal"
    )

    private val talukasByDistrict = mapOf(
        "Ahmednagar" to listOf(
            "Akole", "Jamkhed", "Karjat", "Kopargaon", "Nagar", "Nevasa",
            "Parner", "Pathardi", "Rahata", "Rahuri", "Sangamner", "Shevgaon", "Shrigonda", "Shrirampur"
        ),
        "Chhatrapati Sambhajinagar (Aurangabad)" to listOf(
            "Aurangabad", "Gangapur", "Kannad", "Khuldabad", "Paithan", "Phulambri",
            "Sillod", "Soegaon", "Vaijapur"
        ),
        "Beed" to listOf(
            "Ambejogai", "Ashti", "Beed", "Dharur", "Georai", "Kaij", "Majalgaon",
            "Parli", "Patoda", "Shirur Kasar", "Wadwani"
        ),
        "Jalgaon" to listOf(
            "Amalner", "Bhadgaon", "Bhusawal", "Bodwad", "Chalisgaon", "Chopda", "Dharangaon",
            "Erandol", "Jalgaon", "Jamner", "Muktainagar", "Pachora", "Parola", "Raver", "Yawal"
        ),
        "Kolhapur" to listOf(
            "Ajra", "Bhudargad", "Chandgad", "Gadhinglaj", "Gaganbawada",
            "Hatkanangle", "Kagal", "Karveer", "Panhala", "Radhanagari", "Shahuwadi", "Shirol"
        ),
        "Latur" to listOf(
            "Ahmadpur", "Ausa", "Chakur", "Deoni", "Jalkot", "Latur", "Nilanga", "Renapur", "Shirur Anantpal", "Udgir"
        ),
        "Nashik" to listOf(
            "Baglan", "Chandwad", "Deola", "Dindori", "Igatpuri", "Kalwan",
            "Malegaon", "Nandgaon", "Nashik", "Niphad", "Peint", "Sinnar", "Surgana", "Trimbakeshwar", "Yeola"
        ),
        "Osmanabad (Dharashiv)" to listOf(
            "Bhum", "Kalamb", "Lohara", "Osmanabad", "Paranda", "Tuljapur", "Umarga", "Washi"
        ),
        "Pune" to listOf(
            "Ambegaon", "Baramati", "Bhor", "Daund", "Haveli", "Indapur",
            "Junnar", "Khed", "Maval", "Mulshi", "Pune City", "Purandhar", "Shirur", "Velhe"
        ),
        "Sangli" to listOf(
            "Atpadi", "Jat", "Kadegaon", "Kavathemahankal", "Khanapur (Vita)",
            "Miraj", "Palus", "Shirala", "Tasgaon", "Walwa"
        ),
        "Satara" to listOf(
            "Jaoli", "Karad", "Khandala", "Khatav", "Koregaon", "Mahabaleshwar",
            "Man", "Patan", "Phaltan", "Satara", "Wai"
        ),
        "Solapur" to listOf(
            "Akkalkot", "Barshi", "Karmala", "Madha", "Malshiras", "Mangalvedhe",
            "Mohol", "Pandharpur", "Sangole", "Solapur North", "Solapur South"
        )
    )

    private val villagesByTaluka = mapOf(
        "Miraj" to listOf(
            "Ankali", "Arag", "Bamani", "Bamnoli", "Bedag", "Belanki", "Bhose",
            "Bisur", "Bolwad", "Chabukswarwadi", "Dhavali", "Dongarwadi", "Dudhgav",
            "Karoli (M)", "Kavlapur", "Khanderajuri", "Malgaon", "Manerajuri",
            "Mhaishal", "Miraj", "Narwad", "Salgare", "Soni", "Takali"
        ),
        "Tasgaon" to listOf(
            "Anjani", "Bastawade", "Borgaon", "Chincholi", "Dongarsoni", "Kavathe Ekand",
            "Kumathe", "Manjarde", "Nagaon", "Nimani", "Padali", "Savalaj",
            "Shirgaon", "Tasgaon", "Visapur", "Waifale", "Yelavi"
        ),
        "Kadegaon" to listOf(
            "Ambegaon", "Chikhali", "Devrashtre", "Hingangaon", "Kadegaon",
            "Kadepur", "Shelakbav", "Shivani", "Sonsal", "Tadsar", "Vangi"
        ),
        "Khanapur (Vita)" to listOf(
            "Bhalavani", "Chikhalhol", "Ghanwad", "Karve", "Lengare", "Mahuli",
            "Nagewadi", "Pare", "Revangaon", "Vita"
        ),
        "Palus" to listOf(
            "Andhali", "Ankalkhop", "Audumbar", "Bramhanal", "Burli", "Dudhani",
            "Ghogaon", "Kirloskarwadi", "Kundal", "Palus", "Ramanandnagar", "Tupari"
        ),
        "Walwa" to listOf(
            "Ashta", "Bagani", "Bavchi", "Borgaon", "Islampur", "Kasegaon",
            "Nerle", "Peth", "Rethare Harnaksha", "Takari", "Walwa"
        )
    )

    fun talukasForDistrict(district: String): List<String> =
        talukasByDistrict[district].orEmpty()

    fun villagesForTaluka(taluka: String): List<String> =
        villagesByTaluka[taluka].orEmpty()

    val consultantRoles = listOf(
        "Agronomist",
        "Horticulture Expert",
        "Crop Advisor",
        "Field Officer",
        "Soil & Water Specialist",
        "Plant Pathologist"
    )

    private val districtAliases = mapOf(
        "aurangabad" to "Chhatrapati Sambhajinagar (Aurangabad)",
        "sambhajinagar" to "Chhatrapati Sambhajinagar (Aurangabad)",
        "chhatrapati sambhajinagar" to "Chhatrapati Sambhajinagar (Aurangabad)",
        "osmanabad" to "Osmanabad (Dharashiv)",
        "dharashiv" to "Osmanabad (Dharashiv)",
        "ahmadnagar" to "Ahmednagar",
        "ahilyanagar" to "Ahmednagar",
        "raigarh" to "Raigad",
        "buldana" to "Buldhana",
        "gondiya" to "Gondia",
        "mumbai suburban" to "Mumbai Suburban",
        "mumbai city" to "Mumbai City",
        "pandharpur" to "Solapur",
        "baramati" to "Pune",
        "islampur" to "Sangli",
        "miraj" to "Sangli",
        "tasgaon" to "Sangli",
        "karad" to "Satara"
    )

    fun findDistrictInText(raw: String): String? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        if (cleaned.contains("division", ignoreCase = true)) return null
        val lower = cleaned.lowercase()
        districtAliases.entries.firstOrNull { (alias, _) ->
            Regex("\\b${Regex.escape(alias)}\\b").containsMatchIn(lower)
        }?.let { return it.value }
        return maharashtraDistricts.firstOrNull { dist ->
            val shortName = dist.substringBefore("(").trim().lowercase()
            Regex("\\b${Regex.escape(shortName)}\\b").containsMatchIn(lower)
        }
    }

    fun findTalukaInText(district: String, raw: String): String? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        val lower = cleaned.lowercase()
        val candidates = if (district.isNotBlank()) talukasForDistrict(district)
        else talukasByDistrict.values.flatten()
        return candidates.firstOrNull { tal ->
            val tShort = tal.substringBefore("(").trim().lowercase()
            Regex("\\b${Regex.escape(tShort)}\\b").containsMatchIn(lower)
        }
    }

    fun districtForTaluka(rawTaluka: String): String? {
        val lower = rawTaluka.trim().lowercase()
        if (lower.isEmpty()) return null
        talukasByDistrict.forEach { (dist, talukas) ->
            if (talukas.any { tal ->
                    val tShort = tal.substringBefore("(").trim().lowercase()
                    tal.lowercase() == lower || Regex("\\b${Regex.escape(tShort)}\\b").containsMatchIn(lower)
                }
            ) {
                return dist
            }
        }
        return when {
            Regex("\\b(islampur|ashta|vita|kupwad|sangli)\\b").containsMatchIn(lower) -> "Sangli"
            Regex("\\b(ichalkaranji|jaysingpur)\\b").containsMatchIn(lower) -> "Kolhapur"
            else -> null
        }
    }

    val crops = listOf(
        "🍇 Grapes - ग्रेप्स - द्राक्ष",
        "🎋 Sugarcane - शुगरकेन - ऊस",
        "🌾 Wheat - व्हीट - गहू",
        "🌽 Maize - मेझ - मका",
        "🧅 Onion - ऑनियन - कांदा",
        "🍎 Pomegranate - पोमोग्रॅनेट - डाळिंब",
        "🍌 Banana - बनाना - केळी",
        "☁️ Cotton - कॉटन - कापूस",
        "🌱 Soybean - सोयाबीन - सोयाबीन",
        "🍅 Tomato - टोमॅटो - टोमॅटो",
        "🌿 Bajra - बाजरी - बाजरी",
        "🌾 Sorghum - ज्वारी - ज्वारी",
        "🌾 Rice - राइस - भात / धान"
    )

    fun stripEmoji(cropLabel: String): String =
        cropLabel.dropWhile { !it.isLetterOrDigit() }.trim()

    fun varietiesForCrop(cropLabel: String): List<String> {
        val clean = stripEmoji(cropLabel)
        return when {
            clean.contains("Grapes", ignoreCase = true) -> listOf(
                "थॉमसन सीडलेस", "सोनाका", "शरद सीडलेस", "माणिक चमन",
                "तास-ए-गणेश", "क्रिमसन", "सुपर सोनाका", "जंबो", "अनुष्का"
            )
            clean.contains("Pomegranate", ignoreCase = true) -> listOf(
                "भगवा", "मृदुला", "गणेश", "अर्कता", "सुपर भगवा"
            )
            clean.contains("Sugarcane", ignoreCase = true) -> listOf(
                "Co 86032", "CoM 0265", "Phule 10001", "VSI 8005", "Co 92005"
            )
            clean.contains("Onion", ignoreCase = true) -> listOf(
                "भीमा शक्ती", "भीमा किरण", "फुले समर्थ", "पुणे फुरसुंगी", "एन-५३"
            )
            clean.contains("Tomato", ignoreCase = true) -> listOf(
                "अभिनव", "सहो", "अर्का रक्षक", "सिजेंटा ६२४२", "नाम्धारी"
            )
            clean.contains("Banana", ignoreCase = true) -> listOf(
                "जी-९ (G9)", "श्रीमंती", "बसरई", "येलक्की"
            )
            else -> listOf("लोकल वाण", "सुधारित वाण", "हायब्रिड (Hybrid)")
        }
    }

    fun seasonsForCrop(cropLabel: String): List<String> {
        val clean = stripEmoji(cropLabel)
        return when {
            clean.contains("Grapes", ignoreCase = true) -> listOf(
                "ऑक्टोबर छाटणी", "एप्रिल छाटणी", "गोड छाटणी", "खोड छाटणी"
            )
            clean.contains("Pomegranate", ignoreCase = true) -> listOf(
                "मृग बहार (जून-जुलै)", "हस्त बहार (सप्टेंबर-ऑक्टोबर)", "आंबे बहार (जानेवारी-फेब्रुवारी)"
            )
            clean.contains("Sugarcane", ignoreCase = true) -> listOf(
                "आडसाली (जुलै-ऑगस्ट)", "पूर्व हंगामी (ऑक्टोबर-नोव्हेंबर)", "सुरू (जानेवारी-फेब्रुवारी)", "खोडवा"
            )
            else -> listOf(
                "खरीप (जून ते ऑक्टोबर)", "रब्बी (नोव्हेंबर ते मार्च)", "उन्हाळी (एप्रिल ते मे)"
            )
        }
    }

    val scheduleMethods = listOf(
        "फवारणी (Spray)",
        "ड्रीप (Drip)",
        "आळवणी / ड्रिंचिंग (Drenching)",
        "गॅप / विश्रांतीचा दिवस (Gap Day)",
        "Mix Dose",
        "मॅन्युअल/इतर (Manual/Other)"
    )

    val productCategories = listOf(
        "सर्व", "कीटकनाशक", "बुरशीनाशक", "तणनाशक", "संजीवके", "खते"
    )

    val doseUnits = listOf("ml/ltr", "gm/ltr", "kg/acre", "ml/acre", "gm/acre", "ppm")

    val products = listOf(
        AgroProductCatalogItem("Infinito (इन्फिनिटो)", "Bayer", "Systemic + Translaminar", "बुरशीनाशक", "2.5 - 3", "ml/ltr"),
        AgroProductCatalogItem("Calcium Nitrate (कॅल्शियम नायट्रेट)", "Mahafeed Speciality Fertilizers India Pvt. Ltd.", "Water Soluble Fertilizer", "खते", "5", "gm/ltr"),
        AgroProductCatalogItem("Mahafeed 13:00:45", "Mahafeed Speciality Fertilizers India Pvt. Ltd.", "Water Soluble NPK", "खते", "5", "kg/acre"),
        AgroProductCatalogItem("M-45 (एम-४५)", "Indofil Industries Limited", "Contact", "बुरशीनाशक", "2", "gm/ltr"),
        AgroProductCatalogItem("Acrobat (ॲक्रोबॅट)", "BASF", "Systemic", "बुरशीनाशक", "200", "gm/acre"),
        AgroProductCatalogItem("Score (स्कोअर)", "Syngenta India Limited", "Systemic", "बुरशीनाशक", "0.5", "ml/ltr"),
        AgroProductCatalogItem("Confidor Super (कॉन्फिडोर सुपर)", "Bayer", "Systemic", "कीटकनाशक", "0.3", "ml/ltr"),
        AgroProductCatalogItem("Antracol (ॲन्ट्राकॉल)", "Bayer", "Contact", "बुरशीनाशक", "2.5", "gm/ltr"),
        AgroProductCatalogItem("Coragen (कोराजन)", "FMC", "Systemic", "कीटकनाशक", "0.4", "ml/ltr"),
        AgroProductCatalogItem("Airawat 00 : 33 : 65", "Blackworm Agritech Pvt Ltd", "Contact + Systemic", "खते", "2.5", "kg/acre"),
        AgroProductCatalogItem("Dormex (डॉरमेक्स)", "Biostadt India Pvt Ltd", "Growth Regulator", "संजीवके", "40", "ml/ltr"),
        AgroProductCatalogItem("Curacron (क्युरॅक्रॉन)", "Syngenta", "Contact + Stomach", "कीटकनाशक", "1.25", "ml/ltr"),
        AgroProductCatalogItem("Hamia 550 (हमीया ५५०)", "Gharda Chemical", "Contact + Systemic", "कीटकनाशक", "1.25", "ml/ltr"),
        AgroProductCatalogItem("Ranman (रॅनमन)", "UPL Limited", "Contact + Systemic", "बुरशीनाशक", "80", "ml/acre"),
        AgroProductCatalogItem("Luna Experience (लुना एक्सपरियन्स)", "Bayer", "Systemic", "बुरशीनाशक", "1", "ml/ltr"),
        AgroProductCatalogItem("Vinin (विनिन)", "Phytotron Agro", "Organic Bio-Stimulant", "संजीवके", "2", "ml/ltr"),
        AgroProductCatalogItem("Gibberellic Acid (जीए)", "Standard PGR", "Growth Regulator", "संजीवके", "35", "ppm"),
        AgroProductCatalogItem("Captaf (कॅप्टाफ)", "Tata Rallis", "Contact", "बुरशीनाशक", "0.75", "gm/ltr"),
        AgroProductCatalogItem("CPPU - Paraakram", "Aries Agro Limited", "Growth Regulator", "संजीवके", "0.40", "ml/ltr"),
        AgroProductCatalogItem("Solomon (सोलोमन)", "Bayer", "Contact + Systemic", "कीटकनाशक", "0.80", "ml/ltr"),
        AgroProductCatalogItem("Curzate (करझेट)", "Corteva Agriscience", "Contact + Translaminar", "बुरशीनाशक", "2", "gm/ltr"),
        AgroProductCatalogItem("Glo-IT (ग्लो-इट)", "Corteva Agriscience", "Micro-Nutrient", "खते", "0.25", "ml/ltr"),
        AgroProductCatalogItem("BLOW - B Boron 20%", "Blackworm Agritech Pvt Ltd", "Contact + Systemic", "खते", "500", "gm/acre"),
        AgroProductCatalogItem("Polyram (पॉलीराम)", "BASF India Limited", "Contact", "बुरशीनाशक", "2", "gm/ltr"),
        AgroProductCatalogItem("Imunit (इम्युनिट)", "BASF India Limited", "Contact + Systemic", "संजीवके", "120", "ml/acre")
    )

    val dealers = listOf(
        DealerPreset(
            shopName = "Shri Ganesh Sheti Seva Kendra Manerajuri",
            ownerName = "Prop. Umesh Todakar",
            phone = "9970758865",
            location = "Manerajuri, Tasgaon"
        ),
        DealerPreset(
            shopName = "Shri Balaji Agro Agency Shirgaon",
            ownerName = "Sambhaji Devkar",
            phone = "9822445511",
            location = "Shirgaon, Kadegaon"
        ),
        DealerPreset(
            shopName = "Shivsai Krushi Seva Kendra Savalaj",
            ownerName = "Sachin Sambhaji Patil",
            phone = "9765332211",
            location = "Savalaj, Tasgaon"
        ),
        DealerPreset(
            shopName = "Revansiddh Agro Vita",
            ownerName = "Shubham Ghadage",
            phone = "9850112233",
            location = "Vita, Khanapur"
        ),
        DealerPreset(
            shopName = "Krishiraj Agro Agency Wangi",
            ownerName = "Kadam Agro Group",
            phone = "9823778899",
            location = "Wangi, Kadegaon"
        )
    )
}
