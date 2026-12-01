package com.harshit.voiceexpense

object Parser {
    private val number = Regex("""\d+(?:\.\d+)?""")
    private val thousands = Regex("""(?<=\d),(?=\d{3})""")
    private val afterKeyword = Regex("""\b(?:on|for|to|in)\b\s+(.*)""", RegexOption.IGNORE_CASE)
    private val filler = Regex(
        """\b(?:rs|rupees?|rupaye|inr|spent|spend|paid|add|expense)\b\.?|₹""",
        RegexOption.IGNORE_CASE
    )

    /** "100 rs on petrol" -> (100.0, "Petrol"). Returns null if no amount is found. */
    fun parse(raw: String): Pair<Double, String>? {
        val t = raw.trim().replace(thousands, "")
        val m = number.find(t) ?: return null
        val amount = m.value.toDoubleOrNull() ?: return null
        if (amount <= 0) return null

        val before = t.substring(0, m.range.first)
        val after = t.substring(m.range.last + 1)
        var note = afterKeyword.find(after)?.groupValues?.get(1) ?: "$before $after"
        note = note.replace(filler, " ").replace(Regex("\\s+"), " ").trim()
        if (note.isEmpty()) note = "Misc"
        return Pair(amount, note.replaceFirstChar { it.uppercase() })
    }
}
