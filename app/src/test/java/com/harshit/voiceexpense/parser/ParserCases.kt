package com.harshit.voiceexpense.parser

/** Table of spoken phrases and what the parser must produce. Add a line here whenever it mishears something. */
object ParserCases {

    class Case(
        val input: String,
        val items: List<ExpenseItem>,
        val dayOffset: Int = 0,
        val alternatives: List<String>? = null   // when set, parseBest(alternatives) is tested instead
    )

    private fun i(title: String, amount: Int, category: String) = ExpenseItem(title, amount.toDouble(), category)
    private fun c(input: String, vararg items: ExpenseItem, day: Int = 0) = Case(input, items.toList(), day)

    val cases: List<Case> = listOf(
        // ---- the examples from the brief ----
        c("200 ka petrol", i("Petrol", 200, "Fuel")),
        c("Aata 250 aur daal 100", i("Aata", 250, "Groceries"), i("Daal", 100, "Groceries")),
        c("300 money", i("Quick Expense", 300, "Other")),
        c("chai samosa fifty rupees", i("Chai samosa", 50, "Food")),
        c("1.5k electricity bill", i("Electricity bill", 1500, "Bills")),
        c("Daal 100 aata 250 petrol 100", i("Daal", 100, "Groceries"), i("Aata", 250, "Groceries"), i("Petrol", 100, "Fuel")),
        c("150 for auto and 40 for chai", i("Auto", 150, "Transport"), i("Chai", 40, "Food")),

        // ---- word order ----
        c("Petrol 200", i("Petrol", 200, "Fuel")),
        c("Doodh 60 rupees", i("Doodh", 60, "Groceries")),
        c("Sabzi 120 ka", i("Sabzi", 120, "Groceries")),
        c("200 ke samose", i("Samosa", 200, "Food")),
        c("200 ki sabzi", i("Sabzi", 200, "Groceries")),
        c("200 for lunch", i("Lunch", 200, "Food")),
        c("200 rupees petrol", i("Petrol", 200, "Fuel")),
        c("rupees 200 petrol", i("Petrol", 200, "Fuel")),
        c("₹250 petrol", i("Petrol", 250, "Fuel")),
        c("petrol 250 rs", i("Petrol", 250, "Fuel")),
        c("petrol rs250", i("Petrol", 250, "Fuel")),

        // ---- verbs / Hinglish phrasing ----
        c("Paid 500 to electrician", i("Electrician", 500, "Other")),
        c("Spent 150 on Zomato", i("Zomato", 150, "Food")),
        c("500 diya plumber ko", i("Plumber", 500, "Other")),
        c("Maine 200 ka petrol dalwaya", i("Petrol", 200, "Fuel")),
        c("chai wala 20", i("Chai", 20, "Food")),
        c("100 rupees for chai and 200 rupees for lunch", i("Chai", 100, "Food"), i("Lunch", 200, "Food")),

        // ---- amount only ----
        c("300", i("Quick Expense", 300, "Other")),
        c("500 rupees", i("Quick Expense", 500, "Other")),
        c("rs 250", i("Quick Expense", 250, "Other")),

        // ---- numbers ----
        c("hundred rupees petrol", i("Petrol", 100, "Fuel")),
        c("sau rupaye ka petrol", i("Petrol", 100, "Fuel")),
        c("dhai sau ka petrol", i("Petrol", 250, "Fuel")),
        c("paanch sau electrician", i("Electrician", 500, "Other")),
        c("hazaar rupees rent", i("Rent", 1000, "Bills")),
        c("dedh sau ka doodh", i("Doodh", 150, "Groceries")),
        c("dedh hazaar ka rent", i("Rent", 1500, "Bills")),
        c("2k rent", i("Rent", 2000, "Bills")),
        c("1,500 rent", i("Rent", 1500, "Bills")),
        c("2 thousand rent", i("Rent", 2000, "Bills")),
        c("two thousand five hundred rent", i("Rent", 2500, "Bills")),
        c("do hazaar paanch sau rent", i("Rent", 2500, "Bills")),
        c("saade teen sau ka petrol", i("Petrol", 350, "Fuel")),
        c("ek sau pachas ka petrol", i("Petrol", 150, "Fuel")),
        c("fifty five chai", i("Chai", 55, "Food")),
        c("three hundred rupees auto", i("Auto", 300, "Transport")),
        c("1.5 lakh car", i("Car", 150000, "Other")),

        // ---- Google mishearings ----
        c("60 dude", i("Doodh", 60, "Groceries")),
        c("dude 60", i("Doodh", 60, "Groceries")),
        c("20 shy", i("Chai", 20, "Food")),
        c("doll 100", i("Daal", 100, "Groceries")),
        c("atta 250 aur doll 100", i("Aata", 250, "Groceries"), i("Daal", 100, "Groceries")),
        c("500 corona", i("Kirana", 500, "Groceries")),
        c("20 paani", i("Water", 20, "Groceries")),
        c("auto 250 aur daal 100", i("Aata", 250, "Groceries"), i("Daal", 100, "Groceries")),
        c("150 for auto", i("Auto", 150, "Transport")),

        // ---- several items in one breath ----
        c("chai 20 samosa 30 aur petrol 100", i("Chai", 20, "Food"), i("Samosa", 30, "Food"), i("Petrol", 100, "Fuel")),
        c("petrol 100, chai 20", i("Petrol", 100, "Fuel"), i("Chai", 20, "Food")),
        c("200 petrol 100 chai", i("Petrol", 200, "Fuel"), i("Chai", 100, "Food")),
        c("chai aur samosa 50", i("Chai samosa", 50, "Food")),
        c("tea 20 coffee 30", i("Tea", 20, "Food"), i("Coffee", 30, "Food")),
        c("electricity bill 1500 aur wifi 800", i("Electricity bill", 1500, "Bills"), i("Wifi", 800, "Bills")),
        c("ek chai 20 aur ek samosa 30", i("Ek chai", 20, "Food"), i("Ek samosa", 30, "Food")),
        c("2 samose 40", i("2 samosa", 40, "Food")),

        // ---- categories that must not misfire ----
        c("mobile recharge 299", i("Mobile recharge", 299, "Bills")),
        c("recharge 299 jio", i("Recharge jio", 299, "Bills")),
        c("hotel 450", i("Hotel", 450, "Food")),
        c("flight ticket 5000", i("Flight ticket", 5000, "Transport")),
        c("cola 40", i("Cola", 40, "Other")),
        c("water bill 300", i("Water bill", 300, "Bills")),
        c("gas cylinder 1100", i("Gas cylinder", 1100, "Bills")),
        c("cng 500", i("Cng", 500, "Fuel")),
        c("uber 250", i("Uber", 250, "Transport")),
        c("medicine 250", i("Medicine", 250, "Health")),
        c("doctor fees 500", i("Doctor fees", 500, "Health")),
        c("daal chawal 120", i("Daal chawal", 120, "Groceries")),
        c("bijli bill 1200", i("Bijli bill", 1200, "Bills")),
        c("pizza 300 zomato", i("Pizza zomato", 300, "Food")),
        c("amazon 799", i("Amazon", 799, "Shopping")),

        // ---- dates ----
        c("yesterday 200 petrol", i("Petrol", 200, "Fuel"), day = -1),
        c("kal 100 ka chai", i("Chai", 100, "Food"), day = -1),
        c("200 petrol 2 days ago", i("Petrol", 200, "Fuel"), day = -2),
        c("petrol 200 day before yesterday", i("Petrol", 200, "Fuel"), day = -2),

        // ---- found while testing on the phone ----
        c("200 ka petrol 100 ki sabji", i("Petrol", 200, "Fuel"), i("Sabzi", 100, "Groceries")),
        c("200 ka petrol 50 ki sabji", i("Petrol", 200, "Fuel"), i("Sabzi", 50, "Groceries")),
        c("Cal sabji 50 rs", i("Sabzi", 50, "Groceries"), day = -1),
        c("kaal 100 ka doodh", i("Doodh", 100, "Groceries"), day = -1),
        c("parson 100 ka doodh", i("Doodh", 100, "Groceries"), day = -2),
        c("kal 50 rs ki sabji kharidi", i("Sabzi", 50, "Groceries"), day = -1),
        c("kal 50 rs ki sabji खरीदी", i("Sabzi", 50, "Groceries"), day = -1),
        c("कल 50 रुपये की सब्जी खरीदी", i("Sabzi", 50, "Groceries"), day = -1),
        c("maine sabji kharidi 80 ki", i("Sabzi", 80, "Groceries")),
        c("petrol 200 ka bharwaya", i("Petrol", 200, "Fuel")),
        c("पेट्रोल 200 का भरवाया", i("Petrol", 200, "Fuel")),
        c("मैंने 150 का दूध लिया", i("Doodh", 150, "Groceries")),
        c("100 rupaye lage petrol mein", i("Petrol", 100, "Fuel")),

        // ---- Hindi script (when the recogniser answers in Devanagari) ----
        c("२०० का पेट्रोल", i("Petrol", 200, "Fuel")),
        c("दो सौ रुपये पेट्रोल", i("Petrol", 200, "Fuel")),
        c("आटा 250 और दाल 100", i("Aata", 250, "Groceries"), i("Daal", 100, "Groceries")),
        c("डेढ़ सौ का दूध", i("Doodh", 150, "Groceries")),
        c("कल 100 की चाय", i("Chai", 100, "Food"), day = -1),

        // ---- Google's alternative guesses: pick the most plausible ----
        Case("", listOf(i("Kirana", 500, "Groceries")), alternatives = listOf("500 corona", "500 kirana")),
        Case("", listOf(i("Aata", 250, "Groceries")), alternatives = listOf("auto 250", "atta 250")),
        Case("", listOf(i("Petrol", 200, "Fuel")), alternatives = listOf("200 petrol", "200 patrol roll")),
        Case("", listOf(i("Petrol", 200, "Fuel")), alternatives = listOf("petrol", "200 petrol"))
    )

    /** Inputs that must produce no result at all. */
    val noResult: List<String> = listOf("", "   ", "petrol", "chai aur samosa", "hello how are you")

    /** Runs everything and returns a list of human-readable failures (empty = all good). */
    fun runAll(): List<String> {
        val failures = ArrayList<String>()
        for (case in cases) {
            val got = if (case.alternatives != null) ExpenseParser.parseBest(case.alternatives)
            else ExpenseParser.parse(case.input)
            val label = case.alternatives?.toString() ?: "\"${case.input}\""
            if (got == null) {
                failures.add("$label -> no result, expected ${case.items}")
            } else if (got.items != case.items || got.dayOffset != case.dayOffset) {
                failures.add("$label -> ${got.items} day=${got.dayOffset}, expected ${case.items} day=${case.dayOffset}")
            }
        }
        for (s in noResult) {
            val got = ExpenseParser.parse(s)
            if (got != null) failures.add("\"$s\" -> ${got.items}, expected no result")
        }
        return failures
    }
}
