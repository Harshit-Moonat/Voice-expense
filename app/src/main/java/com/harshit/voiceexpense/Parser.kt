package com.harshit.voiceexpense

data class Parsed(val amount: Double, val note: String, val category: String, val dayOffset: Int)

object Parser {
    private const val CUR = "(?:rs\\.?|rupees?|rupaye|rupay|inr|₹|रुपये|रुपए|रु)"
    private val thousands = Regex("""(?<=\d),(?=\d{3})""")
    private val currAfter = Regex("(\\d+(?:\\.\\d+)?)\\s*$CUR", RegexOption.IGNORE_CASE)
    private val currBefore = Regex("$CUR\\s*(\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)
    private val anyNumber = Regex("""\d+(?:\.\d+)?""")

    private val dayBefore = Regex("day before yesterday", RegexOption.IGNORE_CASE)
    private val yesterday = Regex("yesterday", RegexOption.IGNORE_CASE)
    private val daysAgo = Regex("""(\d+)\s+days?\s+ago""", RegexOption.IGNORE_CASE)
    private val today = Regex("""\btoday\b""", RegexOption.IGNORE_CASE)

    private val filler = setOf(
        "rs", "rs.", "rupee", "rupees", "rupaye", "rupay", "inr", "₹", "रुपये", "रुपए", "रु",
        "spent", "spend", "paid", "pay", "add", "expense", "for", "on", "to", "in", "of", "at",
        "the", "a", "an", "par", "pe", "mein", "me", "ka", "ki", "ke", "liye", "ko", "kharcha",
        "खर्च", "का", "की", "के", "में", "पर", "लिए", "को", "से"
    )

    private val units = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19, "twenty" to 20, "thirty" to 30, "forty" to 40,
        "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
    )
    private val scales = mapOf("hundred" to 100L, "thousand" to 1000L, "lakh" to 100000L, "lac" to 100000L)

    /**
     * "100 rs on petrol"            -> 100, Petrol, Fuel
     * "spent two hundred on lunch yesterday" -> 200, Lunch, Food, dayOffset -1
     * Returns null when no amount is found.
     */
    fun parse(raw: String): Parsed? {
        var t = raw.trim().replace(thousands, "").replace("₹", " ₹ ")

        var dayOffset = 0
        if (dayBefore.containsMatchIn(t)) {
            dayOffset = -2
            t = t.replace(dayBefore, " ")
        } else if (yesterday.containsMatchIn(t)) {
            dayOffset = -1
            t = t.replace(yesterday, " ")
        }
        val ago = daysAgo.find(t)
        if (ago != null) {
            dayOffset = -(ago.groupValues[1].toIntOrNull() ?: 0).coerceAtMost(365)
            t = t.replace(daysAgo, " ")
        }
        t = t.replace(today, " ")

        if (!t.any { it.isDigit() }) t = replaceNumberWords(t.lowercase())

        val range: IntRange
        val amount: Double
        val m = currAfter.find(t) ?: currBefore.find(t)
        if (m != null) {
            range = m.groups[1]!!.range
            amount = m.groupValues[1].toDouble()
        } else {
            val best = anyNumber.findAll(t).maxByOrNull { it.value.toDouble() } ?: return null
            range = best.range
            amount = best.value.toDouble()
        }
        if (amount <= 0) return null

        val rest = t.removeRange(range)
        val words = rest.split(Regex("\\s+"))
            .map { w -> w.trim { c -> c in ".,!?;:\"'" } }
            .filter { w -> w.isNotEmpty() && w.lowercase() !in filler }
        var note = words.joinToString(" ")
        if (note.isEmpty()) note = "Misc"
        note = note.replaceFirstChar { it.uppercase() }
        return Parsed(amount, note, Categories.guess(note), dayOffset)
    }

    private fun replaceNumberWords(s: String): String {
        val tokens = s.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val out = ArrayList<String>()
        var i = 0
        while (i < tokens.size) {
            if (!units.containsKey(tokens[i]) && !scales.containsKey(tokens[i])) {
                out.add(tokens[i]); i++; continue
            }
            var total = 0L
            var cur = 0L
            var j = i
            while (j < tokens.size) {
                val t = tokens[j]
                val u = units[t]
                val sc = scales[t]
                if (u != null) {
                    cur += u
                } else if (sc != null) {
                    if (sc == 100L) {
                        cur = (if (cur == 0L) 1L else cur) * 100L
                    } else {
                        total += (if (cur == 0L) 1L else cur) * sc
                        cur = 0L
                    }
                } else if (t == "and" && j + 1 < tokens.size && units.containsKey(tokens[j + 1])) {
                    // skip the "and" in "one hundred and fifty"
                } else {
                    break
                }
                j++
            }
            out.add((total + cur).toString())
            i = j
        }
        return out.joinToString(" ")
    }
}
