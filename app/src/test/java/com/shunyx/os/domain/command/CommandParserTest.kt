package com.shunyx.os.domain.command

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {

    @Test
    fun parse_blankOrWhitespace_returnsNull() {
        assertNull(CommandParser.parse(""))
        assertNull(CommandParser.parse("    \t\n "))
        assertEquals(ParseOutcome.Empty, CommandParser.parseSafe("   "))
    }

    @Test
    fun parse_normalizesCaseAndTrimsWhitespace() {
        val parsed = CommandParser.parse("   IMPORT   WHATSAPP  ")
        assertEquals("import", parsed?.name)
        assertEquals(listOf("WHATSAPP"), parsed?.args)
        assertEquals("IMPORT   WHATSAPP", parsed?.raw)
    }

    @Test
    fun parse_splitsArgumentsForMultiWordCommands() {
        val parsed = CommandParser.parse("  apps   search   whatsapp  ")
        assertEquals("apps", parsed?.name)
        assertEquals(listOf("search", "whatsapp"), parsed?.args)
    }

    @Test
    fun parseSafe_rejectsVeryLongInput() {
        val longInput = "a".repeat(CommandParser.MAX_INPUT_LENGTH + 1)
        val outcome = CommandParser.parseSafe(longInput)
        assertTrue(outcome is ParseOutcome.TooLong)
        assertNull(CommandParser.parse(longInput))
    }

    @Test
    fun parseSafe_rejectsControlCharacters() {
        val outcome = CommandParser.parseSafe("help\u0000whoami")
        assertEquals(ParseOutcome.UnsafeCharacters, outcome)
    }
}
