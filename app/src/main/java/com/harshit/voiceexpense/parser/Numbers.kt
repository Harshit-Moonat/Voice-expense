package com.harshit.voiceexpense.parser

/** Spoken-number reader for English and Hinglish: "fifty five", "dhai sau", "saade teen sau", "2 hazaar". */
internal object Numbers {
    private val digits = Regex("""\d+(?:\.\d+)?""")

    private val englishTensWords = setOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
    private val englishUnitWords = setOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine")

    private val units: Map<String, Int> = mapOf(
        // English
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19, "twenty" to 20, "thirty" to 30, "forty" to 40,
        "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
        // Hinglish
        "ek" to 1, "do" to 2, "teen" to 3, "char" to 4, "chaar" to 4, "paanch" to 5, "panch" to 5,
        "paach" to 5, "chhe" to 6, "chhah" to 6, "chheh" to 6, "saat" to 7, "aath" to 8, "nau" to 9,
        "das" to 10, "gyarah" to 11, "barah" to 12, "terah" to 13, "chaudah" to 14, "pandrah" to 15,
        "solah" to 16, "satrah" to 17, "atharah" to 18, "unnis" to 19, "bees" to 20, "ikkis" to 21,
        "bais" to 22, "teis" to 23, "chaubis" to 24, "pachchis" to 25, "pachis" to 25, "chhabbis" to 26,
        "sattais" to 27, "atthais" to 28, "unatis" to 29, "tees" to 30, "paintis" to 35, "paintees" to 35,
        "chalis" to 40, "paintalis" to 45, "pachas" to 50, "pachaas" to 50, "saath" to 60,
        "sattar" to 70, "assi" to 80, "nabbe" to 90
    )

    private val scales: Map<String, Double> = mapOf(
        "hundred" to 100.0, "sau" to 100.0,
        "thousand" to 1000.0, "hazaar" to 1000.0, "hazar" to 1000.0, "hajar" to 1000.0,
        "lakh" to 100000.0, "lac" to 100000.0, "lakhs" to 100000.0,
        "crore" to 10000000.0, "karod" to 10000000.0
    )

    private val fractions = mapOf(
        "dedh" to 1.5, "dhai" to 2.5, "dhaai" to 2.5, "adhai" to 2.5, "sava" to 1.25, "sawa" to 1.25
    )
    private val halves = setOf("saade", "sade", "sadhe")
    private val paune = setOf("paune", "pone")

    /** Reads a number starting at [start]. Returns (value, indexAfterNumber) or null. */
    fun parseAt(t: List<String>, start: Int): Pair<Double, Int>? {
        val first = t[start]
        if (digits.matches(first)) {
            var v = first.toDouble()
            var i = start + 1
            if (i < t.size) {
                val sc = scales[t[i]]
                if (sc != null) {
                    v *= sc
                    i++
                }
            }
            return Pair(v, i)
        }

        var i = start
        var total = 0.0
        var cur = 0.0
        var consumed = 0
        var half = false
        var minusQuarter = false
        var lastTens = false

        while (i < t.size) {
            val w = t[i]
            val next = if (i + 1 < t.size) t[i + 1] else ""

            if (w == "a" && consumed == 0 && scales.containsKey(next)) {
                cur = 1.0; consumed++; i++; continue
            }
            if (w == "and" && consumed > 0 && units.containsKey(next)) {
                i++; continue
            }
            if ((w in halves || w in paune) && units.containsKey(next)) {
                if (w in halves) half = true else minusQuarter = true
                i++; continue
            }
            val fr = fractions[w]
            if (fr != null) {
                if (!scales.containsKey(next)) break
                cur = fr; consumed++; i++; continue
            }
            val u = units[w]
            if (u != null) {
                // "do" is also an English verb: only a number if followed by a scale / currency, or mid-number
                if (w == "do" && consumed == 0 && !(scales.containsKey(next) || Lexicon.currency.contains(next))) break
                val fresh = cur % 100.0 == 0.0
                val tensThenUnit = lastTens && u < 10 && w in englishUnitWords
                if (!fresh && !tensThenUnit) break
                cur += u + (if (half) 0.5 else 0.0) - (if (minusQuarter) 0.25 else 0.0)
                half = false; minusQuarter = false
                lastTens = w in englishTensWords
                consumed++; i++; continue
            }
            val sc = scales[w]
            if (sc != null) {
                if (sc == 100.0) {
                    cur = (if (cur == 0.0) 1.0 else cur) * 100.0
                } else {
                    total += (if (cur == 0.0) 1.0 else cur) * sc
                    cur = 0.0
                }
                lastTens = false
                consumed++; i++; continue
            }
            break
        }
        if (consumed == 0) return null
        return Pair(total + cur, i)
    }
}
