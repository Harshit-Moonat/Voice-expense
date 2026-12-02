package com.harshit.voiceexpense

import com.harshit.voiceexpense.parser.CategoryMatcher

class Cat(val name: String, val icon: Int, val color: Int)

object Categories {
    val all: List<Cat> = listOf(
        Cat("Food", R.drawable.ic_food, 0xFFE08A3C.toInt()),
        Cat("Groceries", R.drawable.ic_groceries, 0xFF4CAF7A.toInt()),
        Cat("Fuel", R.drawable.ic_fuel, 0xFFD9694F.toInt()),
        Cat("Transport", R.drawable.ic_transport, 0xFF4A90C2.toInt()),
        Cat("Bills", R.drawable.ic_bills, 0xFFC9A227.toInt()),
        Cat("Shopping", R.drawable.ic_shopping, 0xFF9B6BC2.toInt()),
        Cat("Health", R.drawable.ic_health, 0xFFD2566F.toInt()),
        Cat("Fun", R.drawable.ic_fun, 0xFF3FA9A0.toInt()),
        Cat("Other", R.drawable.ic_other, 0xFF7A8B84.toInt())
    )

    fun byName(name: String): Cat = all.firstOrNull { it.name == name } ?: all.last()

    fun indexOf(name: String): Int {
        val i = all.indexOfFirst { it.name == name }
        return if (i >= 0) i else all.size - 1
    }

    /** Category for free text (add form, old rows). Same dictionary the voice parser uses. */
    fun guess(note: String): String = CategoryMatcher.guess(note)
}
