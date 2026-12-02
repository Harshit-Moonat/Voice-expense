package com.harshit.voiceexpense.parser

/**
 * Deterministic, offline parser for spoken expenses (English + Hinglish, as heard by Google en-IN).
 * Pure Kotlin: no Android classes, so it can be unit-tested on a normal JVM.
 */
object ExpenseParser {

    private sealed class Tok {
        data class Num(val value: Double, val text: String) : Tok()
        data class Word(val text: String) : Tok()
        data class Fill(val text: String, val currency: Boolean) : Tok()
        object Sep : Tok()
    }

    private val dateRules = listOf(
        Regex("\\bday before yesterday\\b") to -2,
        Regex("\\b(parso|parson|parsho)\\b") to -2,
        Regex("\\byesterday\\b") to -1,
        Regex("\\b(kal|cal|kaal)\\b") to -1
    )
    private val daysAgo = Regex("(\\d+)\\s+days?\\s+ago")
    private val today = Regex("\\b(today|aaj)\\b")
    private val thousandsComma = Regex("(?<=\\d),(?=\\d{3})")
    private val kSuffix = Regex("(\\d+(?:\\.\\d+)?)\\s?k\\b")
    private val digitLetter = Regex("(?<=\\d)(?=[a-z])")
    private val letterDigit = Regex("(?<=[a-z])(?=\\d)")
    private val spaces = Regex("\\s+")
    private val attaWord = Regex("\\b(atta|aata|ata|aatta)\\b")

    private fun fmt(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()

    /** Parses one transcript. Returns null when no amount is found. */
    fun parse(raw: String, groceryHint: Boolean = false): ParseResult? {
        var t = Devanagari.toLatin(raw).lowercase().trim()
        if (t.isEmpty()) return null

        t = t.replace(thousandsComma, "")
            .replace("₹", " rs ")
            .replace("&", " and ")
            .replace("-", " ")
        t = t.replace(kSuffix) { m -> " " + fmt(m.groupValues[1].toDouble() * 1000) + " " }
        t = t.replace(digitLetter, " ").replace(letterDigit, " ")

        // spoken dates apply to the whole sentence
        var dayOffset = 0
        val ago = daysAgo.find(t)
        if (ago != null) {
            dayOffset = -(ago.groupValues[1].toIntOrNull() ?: 0).coerceIn(0, 365)
            t = t.replace(daysAgo, " ")
        }
        for ((re, off) in dateRules) {
            if (re.containsMatchIn(t)) {
                if (dayOffset == 0) dayOffset = off
                t = t.replace(re, " ")
            }
        }
        t = t.replace(today, " ")

        t = t.replace(",", " , ")
        val words = t.split(spaces)
            .map { w -> w.trim { c -> c in ".!?;:\"'()" } }
            .filter { it.isNotEmpty() }

        val toks = tokenize(words)

        // a mis-heard "auto" next to staples (daal, doodh ...) is really "aata"
        val grocery = groceryHint || toks.any { it is Tok.Word && it.text in Lexicon.staples }
        if (grocery) {
            for (k in toks.indices) {
                val tk = toks[k]
                if (tk is Tok.Word && tk.text == "auto") toks[k] = Tok.Word("aata")
            }
        }

        val segments = merge(split(toks))
        if (segments.isEmpty()) return null

        val items = ArrayList<ExpenseItem>()
        for (seg in segments) {
            val nums = seg.filterIsInstance<Tok.Num>()
            val chosen = pickAmount(seg, nums)
            val titleWords = ArrayList<String>()
            for (tk in seg) {
                val w = when (tk) {
                    is Tok.Word -> tk.text
                    is Tok.Num -> if (tk === chosen) null else tk.text
                    else -> null
                }
                if (w != null && (titleWords.isEmpty() || titleWords.last() != w)) titleWords.add(w)
            }
            if (chosen.value <= 0) continue
            if (titleWords.isEmpty()) {
                items.add(ExpenseItem("Quick Expense", chosen.value, "Other"))
            } else {
                val title = titleWords.joinToString(" ").replaceFirstChar { it.uppercase() }
                items.add(ExpenseItem(title, chosen.value, CategoryMatcher.guess(titleWords)))
            }
        }
        if (items.isEmpty()) return null
        return ParseResult(items, dayOffset)
    }

    /**
     * Parses Google's alternative transcripts and keeps the most plausible one
     * (known words, categories found, first guess preferred on ties).
     */
    fun parseBest(alternatives: List<String>): ParseResult? {
        val hint = alternatives.any { attaWord.containsMatchIn(it.lowercase()) }
        var best: ParseResult? = null
        var bestScore = Int.MIN_VALUE
        for ((index, alt) in alternatives.withIndex()) {
            val r = parse(alt, hint) ?: continue
            var score = if (index == 0) 4 else 0
            for (item in r.items) {
                score += when {
                    item.title == "Quick Expense" -> -2
                    item.category != "Other" -> 6
                    else -> 3
                }
            }
            if (score > bestScore) {
                bestScore = score
                best = r
            }
        }
        return best
    }

    private fun tokenize(words: List<String>): MutableList<Tok> {
        val out = ArrayList<Tok>()
        var i = 0
        while (i < words.size) {
            val w = words[i]
            if (w == "," || w in Lexicon.conjunctions) {
                out.add(Tok.Sep); i++; continue
            }
            val n = Numbers.parseAt(words, i)
            if (n != null) {
                out.add(Tok.Num(n.first, words.subList(i, n.second).joinToString(" ")))
                i = n.second
                continue
            }
            when {
                w in Lexicon.currency -> out.add(Tok.Fill(w, true))
                w in Lexicon.fillers -> out.add(Tok.Fill(w, false))
                else -> out.add(Tok.Word(Lexicon.phonetic[w] ?: w))
            }
            i++
        }
        return out
    }

    /** Splits on conjunctions/commas, then on "item amount item amount" boundaries. */
    private fun split(toks: List<Tok>): List<MutableList<Tok>> {
        val chunks = ArrayList<MutableList<Tok>>()
        var cur = ArrayList<Tok>()
        for (tk in toks) {
            if (tk is Tok.Sep) {
                if (cur.isNotEmpty()) chunks.add(cur)
                cur = ArrayList()
            } else {
                cur.add(tk)
            }
        }
        if (cur.isNotEmpty()) chunks.add(cur)

        val out = ArrayList<MutableList<Tok>>()
        for (c in chunks) out.addAll(splitChunk(c))
        return out
    }

    private fun splitChunk(chunk: MutableList<Tok>): List<MutableList<Tok>> {
        val nums = chunk.count { it is Tok.Num }
        if (nums < 2) return listOf(chunk)
        val firstSig = chunk.indexOfFirst { it !is Tok.Fill }

        // "2 samose 40": a small leading count is a quantity, not an amount
        if (nums == 2 && firstSig >= 0 && firstSig + 1 < chunk.size && chunk[firstSig + 1] is Tok.Word) {
            val a = chunk[firstSig]
            if (a is Tok.Num) {
                val isDigits = a.text.all { it.isDigit() || it == '.' }
                if ((isDigits && a.value <= 5) || (!isDigits && a.value <= 10)) {
                    chunk[firstSig] = Tok.Word(a.text)
                    return listOf(chunk)
                }
            }
        }

        val amountFirst = firstSig >= 0 && chunk[firstSig] is Tok.Num
        val out = ArrayList<MutableList<Tok>>()
        var cur = ArrayList<Tok>()
        if (amountFirst) {
            // "200 petrol 100 chai": every later number starts a new item
            var seenNum = false
            for (tk in chunk) {
                if (tk is Tok.Num) {
                    if (seenNum) {
                        out.add(cur)
                        cur = ArrayList()
                    }
                    seenNum = true
                }
                cur.add(tk)
            }
        } else {
            // "petrol 100 chai 20": after an amount, the next word starts a new item
            var hasNum = false
            for (tk in chunk) {
                if (hasNum && (tk is Tok.Word || tk is Tok.Num)) {
                    out.add(cur)
                    cur = ArrayList()
                    hasNum = false
                }
                cur.add(tk)
                if (tk is Tok.Num) hasNum = true
            }
        }
        if (cur.isNotEmpty()) out.add(cur)
        return out
    }

    /** Pieces with no amount ("chai" in "chai aur samosa 50") join the neighbouring item. */
    private fun merge(segs: List<MutableList<Tok>>): List<MutableList<Tok>> {
        val hasAmount = segs.map { s -> s.any { it is Tok.Num } }
        if (hasAmount.none { it }) return emptyList()
        val merged = ArrayList<MutableList<Tok>>()
        var pending = ArrayList<Tok>()
        for ((idx, s) in segs.withIndex()) {
            if (hasAmount[idx]) {
                val m = ArrayList<Tok>()
                m.addAll(pending)
                m.addAll(s)
                merged.add(m)
                pending = ArrayList()
            } else {
                pending.addAll(s)
            }
        }
        if (pending.isNotEmpty()) merged.last().addAll(pending)
        return merged
    }

    private fun pickAmount(seg: List<Tok>, nums: List<Tok.Num>): Tok.Num {
        if (nums.size == 1) return nums[0]
        // prefer the number right next to a currency word, else the largest
        for ((i, tk) in seg.withIndex()) {
            if (tk is Tok.Num) {
                val before = seg.getOrNull(i - 1)
                val after = seg.getOrNull(i + 1)
                if ((before is Tok.Fill && before.currency) || (after is Tok.Fill && after.currency)) return tk
            }
        }
        return nums.maxByOrNull { it.value }!!
    }
}
