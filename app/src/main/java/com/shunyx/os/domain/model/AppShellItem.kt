package com.shunyx.os.domain.model

/**
 * Phase 2-ready representation of an imported/isolated application entry.
 * Unused in Phase 1 runtime data since app discovery/importing begins in Phase 2.
 */
data class AppShellItem(
    val id: String,
    val displayName: String,
    val packageName: String,
    val protectionEnabled: Boolean = false
)
