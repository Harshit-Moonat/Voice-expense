package com.harshit.voiceexpense.parser

internal object Lexicon {

    val currency = setOf(
        "rs", "rupee", "rupees", "rupaye", "rupay", "rupya", "rupaiye", "rupes", "ruppees",
        "bucks", "inr", "₹"
    )

    /** Words that carry no item meaning. Stripped from titles. */
    val fillers = setOf(
        "money", "ka", "ki", "ke", "ko", "wala", "wali", "wale", "for", "on", "to", "of", "at",
        "the", "a", "an", "paid", "pay", "spent", "spend", "diya", "diye", "dia", "dena", "liye",
        "liya", "lia", "kharcha", "kharch", "kharche", "kiya", "maine", "mene", "humne", "mujhe",
        "add", "expense", "dala", "dalwaya", "daala", "bhara", "bhari", "kharida", "kharidi",
        "par", "pe", "mein", "me", "ne", "sirf", "bas", "just", "only", "total", "rupe",
        // Hinglish verbs and helpers: "sabji kharidi", "petrol dalwaya", "50 rupaye lage"
        "kharidi", "kharida", "kharide", "kharid", "khareedi", "khareeda", "li", "lagaya", "lage",
        "laga", "lagi", "bharwaya", "bharwayi", "bharwai", "dalvaya", "dalwayi", "dalwai", "di",
        "gaya", "gayi", "gaye", "hua", "hui", "hue", "ho", "hai", "hain", "tha", "thi"
    )

    val conjunctions = setOf("and", "aur", "plus", "phir", "then", "tatha")

    /** Staple groceries: if one of these is in the sentence, a mis-heard "auto" means "aata". */
    val staples = setOf(
        "daal", "chawal", "rice", "sabzi", "doodh", "milk", "paneer", "dahi", "curd", "tel",
        "masala", "masale", "kirana", "ration", "cheeni", "sugar", "namak", "salt", "aloo",
        "pyaaz", "tamatar", "aata", "bread", "ande", "eggs"
    )

    private fun alias(target: String, vararg words: String): Map<String, String> =
        words.associateWith { target }

    /** Words Google en-IN commonly mishears, mapped to the intended Hinglish word. */
    val phonetic: Map<String, String> = listOf(
        alias("daal", "dal", "doll", "dall", "dhal", "dahl", "daal"),
        alias("aata", "atta", "ata", "aata", "aatta", "aaata"),
        alias("sabzi", "subzi", "sabji", "subji", "sabzi", "sabzee", "sabzie", "sabzy"),
        alias("doodh", "dudh", "dude", "doodh", "dood"),
        alias("chai", "chai", "shy", "chay", "chaay", "chaai", "chae"),
        alias("kirana", "kirana", "corona", "kirna", "karina"),
        alias("water", "pani", "paani", "paanee", "panee"),
        alias("petrol", "petrol", "patrol", "betrol"),
        alias("samosa", "samosa", "samose", "samosas", "somosa", "samoosa"),
        alias("paneer", "paneer", "panir", "paner"),
        alias("rickshaw", "rickshaw", "riksha", "rikshaw", "ricksha"),
        alias("bijli", "bijli", "bijlee", "beejli"),
        alias("dawai", "dawai", "dawaai", "davai")
    ).reduce { a, b -> a + b }
}
