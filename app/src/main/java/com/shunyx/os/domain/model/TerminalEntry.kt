package com.shunyx.os.domain.model

enum class EntryTone {
    SYSTEM,
    COMMAND,
    OUTPUT,
    ACCENT,
    WARNING,
    ERROR
}

data class TerminalLine(
    val text: String,
    val tone: EntryTone = EntryTone.OUTPUT
)

data class TerminalEntry(
    val id: Long,
    val lines: List<TerminalLine>,
    val prompt: String? = null,
    val commandText: String? = null
)
