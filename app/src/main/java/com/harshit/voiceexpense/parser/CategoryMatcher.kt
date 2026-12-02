package com.harshit.voiceexpense.parser

/**
 * Maps title words to one of the app's categories.
 * Short keywords (4 letters or fewer) must match a whole word; longer ones may be a word prefix
 * (so "samosas" matches "samosa" but "hotel" never matches "tel"). Phrases beat single words,
 * longer matches beat shorter ones, so "mobile recharge" is Bills, not Shopping.
 */
object CategoryMatcher {

    private val dictionary: List<Pair<String, List<String>>> = listOf(
        "Groceries" to listOf(
            "aata", "daal", "chawal", "rice", "sabzi", "doodh", "milk", "paneer", "dahi", "curd", "oil", "tel",
            "masale", "masala", "kirana", "ration", "fruits", "fruit", "phal", "bread", "eggs", "egg", "ande",
            "blinkit", "zepto", "instamart", "bigbasket", "dmart", "grocery", "groceries", "vegetables",
            "veggies", "sugar", "cheeni", "namak", "salt", "aloo", "pyaaz", "tamatar", "onion", "tomato", "water"
        ),
        "Food" to listOf(
            "chai", "tea", "coffee", "samosa", "poha", "nashta", "breakfast", "lunch", "dinner", "khana",
            "biryani", "pizza", "burger", "thali", "zomato", "swiggy", "restaurant", "hotel", "mithai",
            "sweets", "ice cream", "juice", "snacks", "snack", "dosa", "paratha", "momos", "maggi", "chaat",
            "lassi", "cake", "canteen", "mess", "vada pav", "food"
        ),
        "Fuel" to listOf(
            "petrol", "diesel", "cng", "fuel", "pump", "hp", "indian oil", "bharat petroleum", "gas station"
        ),
        "Transport" to listOf(
            "auto", "rickshaw", "cab", "ola", "uber", "rapido", "metro", "bus", "train", "irctc", "ticket",
            "toll", "parking", "puncture", "taxi", "flight", "fastag"
        ),
        "Bills" to listOf(
            "recharge", "jio", "airtel", "vi", "wifi", "broadband", "electricity", "bijli", "light bill",
            "water bill", "gas", "cylinder", "lpg", "rent", "maintenance", "emi", "bill", "postpaid",
            "prepaid", "dth", "insurance"
        ),
        "Health" to listOf(
            "medicine", "dawai", "dawa", "pharmacy", "medical", "doctor", "clinic", "hospital", "lab",
            "test", "checkup", "tablet", "dentist"
        ),
        "Shopping" to listOf(
            "amazon", "flipkart", "myntra", "kapde", "clothes", "shoes", "gift", "mobile", "charger",
            "shirt", "jeans", "kapda", "chappal", "bag", "watch"
        ),
        "Fun" to listOf(
            "movie", "netflix", "game", "party", "outing", "trip", "concert", "cinema", "film", "hotstar"
        )
    )

    private fun matchScore(key: String, words: List<String>): Int {
        val parts = key.split(" ")
        if (parts.size > 1) {
            for (s in 0..words.size - parts.size) {
                if (parts.indices.all { words[s + it] == parts[it] }) return key.length + 10
            }
            return 0
        }
        val hit = if (key.length <= 4) words.any { it == key } else words.any { it == key || it.startsWith(key) }
        return if (hit) key.length else 0
    }

    /** [words] must be lower-case single words. Returns "Other" when nothing matches. */
    fun guess(words: List<String>): String {
        var best = "Other"
        var bestScore = 0
        for ((category, keys) in dictionary) {
            for (k in keys) {
                val sc = matchScore(k, words)
                if (sc > bestScore) {
                    bestScore = sc
                    best = category
                }
            }
        }
        return best
    }

    /** Free text, e.g. what the user typed in the add form. */
    fun guess(text: String): String {
        val words = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() }
            .map { Lexicon.phonetic[it] ?: it }
        return guess(words)
    }
}
