package com.harshit.voiceexpense

class Cat(val name: String, val emoji: String, val color: Int, val keys: List<String>)

object Categories {
    val all: List<Cat> = listOf(
        Cat("Food", "🍽️", 0xFFE08A3C.toInt(), listOf(
            "food", "lunch", "dinner", "breakfast", "snack", "tea", "chai", "coffee", "restaurant",
            "zomato", "swiggy", "biryani", "pizza", "burger", "dosa", "juice", "meal", "thali",
            "cake", "sweet", "hotel", "canteen", "mess", "खाना", "चाय", "नाश्ता", "लंच", "डिनर", "समोसा"
        )),
        Cat("Groceries", "🛒", 0xFF4CAF7A.toInt(), listOf(
            "grocer", "vegetable", "veggie", "fruit", "kirana", "supermarket", "bigbasket", "blinkit",
            "zepto", "milk", "dairy", "egg", "rice", "atta", "dal", "ration",
            "सब्जी", "सब्ज़ी", "किराना", "दूध", "फल", "राशन"
        )),
        Cat("Fuel", "⛽", 0xFFD9694F.toInt(), listOf(
            "petrol", "diesel", "fuel", "cng", "पेट्रोल", "डीजल"
        )),
        Cat("Transport", "🚌", 0xFF4A90C2.toInt(), listOf(
            "auto", "cab", "uber", "ola", "rapido", "bus", "metro", "train", "taxi", "toll",
            "parking", "ticket", "flight", "ऑटो", "बस", "टैक्सी"
        )),
        Cat("Bills", "💡", 0xFFC9A227.toInt(), listOf(
            "electric", "light", "bill", "recharge", "wifi", "internet", "rent", "emi", "mobile",
            "phone", "insurance", "postpaid", "prepaid", "subscription", "बिजली", "किराया", "रिचार्ज", "बिल"
        )),
        Cat("Shopping", "🛍️", 0xFF9B6BC2.toInt(), listOf(
            "cloth", "shirt", "pant", "shoe", "dress", "amazon", "flipkart", "myntra", "shopping",
            "bag", "watch", "gift", "कपड़े", "जूते"
        )),
        Cat("Health", "💊", 0xFFD2566F.toInt(), listOf(
            "medicine", "medical", "doctor", "hospital", "pharmacy", "tablet", "clinic", "dentist",
            "lab", "दवा", "दवाई", "डॉक्टर"
        )),
        Cat("Fun", "🎬", 0xFF3FA9A0.toInt(), listOf(
            "movie", "netflix", "game", "party", "outing", "trip", "concert", "fun", "सिनेमा", "फिल्म"
        )),
        Cat("Other", "📦", 0xFF7A8B84.toInt(), emptyList())
    )

    fun byName(name: String): Cat = all.firstOrNull { it.name == name } ?: all.last()

    fun indexOf(name: String): Int {
        val i = all.indexOfFirst { it.name == name }
        return if (i >= 0) i else all.size - 1
    }

    fun guess(note: String): String {
        val words = note.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        for (c in all) {
            if (words.any { w -> c.keys.any { k -> w.startsWith(k) } }) return c.name
        }
        return "Other"
    }
}
