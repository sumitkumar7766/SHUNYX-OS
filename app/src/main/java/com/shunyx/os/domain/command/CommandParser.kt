package com.shunyx.os.domain.command

import java.util.Locale

data class ParsedCommand(
    val name: String,
    val args: List<String>,
    val raw: String
)

sealed interface ParseOutcome {
    data object Empty : ParseOutcome
    data class TooLong(val maxLength: Int) : ParseOutcome
    data object UnsafeCharacters : ParseOutcome
    data class Parsed(val command: ParsedCommand) : ParseOutcome
}

object CommandParser {
    const val MAX_INPUT_LENGTH = 256
    private val whitespaceRegex = Regex("\\s+")

    fun parse(rawInput: String): ParsedCommand? {
        return when (val outcome = parseSafe(rawInput)) {
            is ParseOutcome.Parsed -> outcome.command
            else -> null
        }
    }

    fun parseSafe(rawInput: String): ParseOutcome {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParseOutcome.Empty
        if (trimmed.length > MAX_INPUT_LENGTH) return ParseOutcome.TooLong(MAX_INPUT_LENGTH)
        if (trimmed.any { it.code < 32 && it != '\t' }) {
            return ParseOutcome.UnsafeCharacters
        }

        val tokens = trimmed.split(whitespaceRegex)
        val commandName = tokens.first().lowercase(Locale.ENGLISH)
        val args = if (tokens.size > 1) tokens.drop(1) else emptyList()
        return ParseOutcome.Parsed(
            ParsedCommand(
                name = commandName,
                args = args,
                raw = trimmed
            )
        )
    }
}
