package com.shunyx.os.domain.model

enum class MatrixPowerMode(val label: String) {
    OFF("OFF"),
    LOW("LOW"),
    ACTIVE("ACTIVE")
}

data class UserPreferences(
    val matrixEnabled: Boolean = true,
    val matrixPowerMode: MatrixPowerMode = MatrixPowerMode.LOW,
    val batterySaverProfileEnabled: Boolean = false,
    val clockFormatMode: ClockFormatMode = ClockFormatMode.SYSTEM,
    val hapticFeedbackEnabled: Boolean = true,
    val terminalFontSize: TerminalFontSize = TerminalFontSize.STANDARD,
    val showSystemApps: Boolean = false,
    val terminalHistoryEnabled: Boolean = true,
    val terminalSuggestionsEnabled: Boolean = true,
    val hideSensitiveNotifications: Boolean = true,
    val immersiveModeEnabled: Boolean = false,
    val operatorIdentityName: String = ""
)

enum class ClockFormatMode(val label: String) {
    SYSTEM("SYSTEM"),
    HOUR_24("24H"),
    HOUR_12("12H")
}

enum class TerminalFontSize(val label: String, val fontSizeSp: Float) {
    COMPACT("COMPACT", 12f),
    STANDARD("STANDARD", 13.5f),
    LARGE("LARGE", 15.5f)
}
