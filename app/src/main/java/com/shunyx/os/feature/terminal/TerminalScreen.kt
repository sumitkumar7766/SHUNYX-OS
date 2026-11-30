package com.shunyx.os.feature.terminal

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextInputService
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.command.TerminalAction
import com.shunyx.os.ui.components.CyberButton
import com.shunyx.os.ui.components.CyberKeyboard
import com.shunyx.os.ui.components.CyberTopBar
import com.shunyx.os.ui.components.StatusIndicator
import com.shunyx.os.ui.components.TerminalPanel
import com.shunyx.os.ui.components.rememberCyberHapticAction

@Composable
fun TerminalScreen(
    viewModel: TerminalViewModel,
    onTerminalAction: (TerminalAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShunyxTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var showKeyboard by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val triggerHaptic = rememberCyberHapticAction()

    LaunchedEffect(viewModel) {
        viewModel.actionEvents.collect { action ->
            onTerminalAction(action)
        }
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        CyberTopBar(
            title = "TERMINAL",
            subtitle = "SESSION: CORE-02 // COMMAND ENGINE",
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusIndicator(
                        label = "READY",
                        dotColor = colors.cyberGreen
                    )
                    IconButton(
                        onClick = {
                            triggerHaptic()
                            viewModel.clearTerminal()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Clear terminal",
                            tint = colors.cyberGreen
                        )
                    }
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            TerminalPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                headerContent = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SHUNYX OS > TERMINAL",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.cyberGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.entries.size} ENTRIES",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            ) {
                TerminalHistory(
                    entries = uiState.entries,
                    fontSize = uiState.fontSize,
                    listState = listState,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            @Suppress("DEPRECATION")
            CompositionLocalProvider(LocalTextInputService provides null) {
                CommandInput(
                    inputText = uiState.inputText,
                    suggestionsEnabled = uiState.suggestionsEnabled,
                    aliasSuggestions = uiState.aliases.filter { it.enabled }.map { it.alias },
                    onInputChange = viewModel::onInputChange,
                    onExecute = {
                        viewModel.executeCommand(
                            systemIs24Hour = DateFormat.is24HourFormat(context)
                        )
                    },
                    onQuickCommand = { cmd ->
                        viewModel.executeCommand(
                            rawCommand = cmd,
                            systemIs24Hour = DateFormat.is24HourFormat(context)
                        )
                    },
                    onInputActivated = { showKeyboard = true }
                )
            }

            if (showKeyboard) {
                Spacer(modifier = Modifier.height(6.dp))
                CyberButton(
                    text = "HIDE KEYBOARD",
                    onClick = {
                        showKeyboard = false
                        focusManager.clearFocus()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                CyberKeyboard(
                    onCharacter = { ch ->
                        viewModel.onInputChange(uiState.inputText + ch)
                    },
                    onBackspace = {
                        if (uiState.inputText.isNotEmpty()) {
                            viewModel.onInputChange(uiState.inputText.dropLast(1))
                        }
                    },
                    onEnter = {
                        viewModel.executeCommand(
                            systemIs24Hour = DateFormat.is24HourFormat(context)
                        )
                    }
                )
            }
        }
    }
}
