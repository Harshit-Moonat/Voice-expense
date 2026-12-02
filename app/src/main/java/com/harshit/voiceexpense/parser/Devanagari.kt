package com.harshit.voiceexpense.parser

import java.text.Normalizer

/** Turns common Hindi (Devanagari) words into the Latin Hinglish the parser understands. */
internal object Devanagari {

    private fun norm(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace("\u093C", "")

    private val table: Map<String, String> = listOf(
        // numbers
        "एक" to "ek", "दो" to "do", "तीन" to "teen", "चार" to "char", "पांच" to "paanch", "पाँच" to "paanch",
        "छह" to "chhe", "छः" to "chhe", "सात" to "saat", "आठ" to "aath", "नौ" to "nau", "दस" to "das",
        "ग्यारह" to "gyarah", "बारह" to "barah", "तेरह" to "terah", "चौदह" to "chaudah",
        "पंद्रह" to "pandrah", "पन्द्रह" to "pandrah", "सोलह" to "solah", "सत्रह" to "satrah",
        "अठारह" to "atharah", "उन्नीस" to "unnis", "बीस" to "bees", "पच्चीस" to "pachchis", "तीस" to "tees",
        "पैंतीस" to "paintees", "चालीस" to "chalis", "पैंतालीस" to "paintalis", "पचास" to "pachas",
        "साठ" to "saath", "सत्तर" to "sattar", "अस्सी" to "assi", "नब्बे" to "nabbe",
        "सौ" to "sau", "हजार" to "hazaar", "लाख" to "lakh",
        "डेढ़" to "dedh", "डेढ" to "dedh", "ढाई" to "dhai", "सवा" to "sava", "साढ़े" to "saade", "साढे" to "saade",
        "पौने" to "paune",
        // fillers / connectors / dates
        "रुपये" to "rupees", "रुपए" to "rupees", "रुपया" to "rupees", "रूपये" to "rupees", "रु" to "rupees",
        "का" to "ka", "की" to "ki", "के" to "ke", "को" to "ko", "में" to "mein", "पर" to "par",
        "लिए" to "liye", "वाला" to "wala", "वाली" to "wali", "दिया" to "diya", "खर्च" to "kharcha",
        "खरीदी" to "kharidi", "खरीदा" to "kharida", "खरीदे" to "kharide", "खरीद" to "kharid",
        "लिया" to "liya", "ली" to "li", "लिये" to "liye", "भरवाया" to "bharwaya", "भरवाई" to "bharwai",
        "भराया" to "bharwaya", "डलवाया" to "dalwaya", "डलवाई" to "dalwai", "डाला" to "dala", "डाली" to "dala",
        "भरा" to "bhara", "भरी" to "bhari", "किया" to "kiya", "दी" to "di", "दिए" to "diye", "दिये" to "diye",
        "लगे" to "lage", "लगा" to "laga", "लगी" to "lagi", "गया" to "gaya", "गई" to "gayi", "गए" to "gaye",
        "हुआ" to "hua", "हुई" to "hui", "हुए" to "hue", "है" to "hai", "हैं" to "hain", "था" to "tha", "थी" to "thi",
        "मैंने" to "maine", "हमने" to "humne", "मुझे" to "mujhe", "रुपयों" to "rupees", "रुपैया" to "rupees",
        "रुपे" to "rupees", "परसो" to "parso",
        "और" to "aur", "फिर" to "phir", "प्लस" to "plus", "कल" to "kal", "आज" to "aaj", "परसों" to "parso",
        // items
        "पेट्रोल" to "petrol", "डीजल" to "diesel", "चाय" to "chai", "दूध" to "doodh", "दाल" to "daal",
        "आटा" to "aata", "सब्जी" to "sabzi", "चावल" to "chawal", "पनीर" to "paneer", "दही" to "dahi",
        "तेल" to "tel", "किराना" to "kirana", "राशन" to "ration", "दवा" to "dawa", "दवाई" to "dawai",
        "डॉक्टर" to "doctor", "ऑटो" to "auto", "रिक्शा" to "rickshaw", "बिजली" to "bijli", "खाना" to "khana",
        "नाश्ता" to "nashta", "समोसा" to "samosa", "पानी" to "pani", "कपड़े" to "kapde", "जूते" to "shoes",
        "मोबाइल" to "mobile", "रिचार्ज" to "recharge", "किराया" to "kiraya", "बिल" to "bill",
        "टिकट" to "ticket", "बस" to "bus", "मेट्रो" to "metro", "ट्रेन" to "train", "चीनी" to "cheeni",
        "नमक" to "namak", "आलू" to "aloo", "प्याज" to "pyaaz", "टमाटर" to "tamatar", "फल" to "phal",
        "ब्रेड" to "bread", "अंडे" to "ande", "पिज़्ज़ा" to "pizza", "बर्गर" to "burger", "कॉफी" to "coffee",
        "लंच" to "lunch", "डिनर" to "dinner"
    ).associate { norm(it.first) to it.second }

    private fun hasDevanagari(s: String) = s.any { it in '\u0900'..'\u097F' }

    fun toLatin(s: String): String {
        if (!hasDevanagari(s)) return s
        val digitsFixed = StringBuilder()
        for (ch in norm(s)) {
            digitsFixed.append(if (ch in '\u0966'..'\u096F') ('0' + (ch - '\u0966')) else ch)
        }
        return digitsFixed.toString()
            .replace("।", " ")
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ") { w ->
                val bare = w.trim(',', '.', '!', '?')
                table[bare] ?: w
            }
    }
}
