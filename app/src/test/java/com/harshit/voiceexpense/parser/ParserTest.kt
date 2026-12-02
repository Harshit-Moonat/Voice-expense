package com.harshit.voiceexpense.parser

import org.junit.Assert.assertTrue
import org.junit.Test

class ParserTest {
    @Test
    fun allSpokenPhrasesParseAsExpected() {
        val failures = ParserCases.runAll()
        assertTrue("Parser mismatches:\n" + failures.joinToString("\n"), failures.isEmpty())
    }
}
