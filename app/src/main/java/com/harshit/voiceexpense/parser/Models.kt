package com.harshit.voiceexpense.parser

/** One expense found in a spoken sentence. */
data class ExpenseItem(val title: String, val amount: Double, val category: String)

/** dayOffset: 0 = today, -1 = yesterday, -2 = two days ago ... */
data class ParseResult(val items: List<ExpenseItem>, val dayOffset: Int)
