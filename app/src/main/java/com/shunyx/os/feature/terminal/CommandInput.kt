package com.shunyx.os.feature.terminal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.command.CommandEngine
import com.shunyx.os.ui.components.CommandField
import com.shunyx.os.ui.components.rememberCyberHapticAction

private val QuickCommands = listOf(
    "help",
    "apps",
    "apps available",
    "import all apps",
    "alias",
    "status",
    "clear"
)

@Composable
fun CommandInput(
    inputText: String,
    suggestionsEnabled: Boolean,
    aliasSuggestions: List<String>,
    onInputChange: (String) -> Unit,
    onExecute: () -> Unit,
    onQuickCommand: (String) -> Unit,
    onInputActivated: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    val triggerHaptic = rememberCyberHapticAction()
    val chips = aliasSuggestions + QuickCommands

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (suggestionsEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                chips.forEach { cmd ->
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                            .clickable {
                                triggerHaptic()
                                onQuickCommand(cmd)
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cmd,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.cyberGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CommandField(
                value = inputText,
                onValueChange = onInputChange,
                placeholder = "Type command or alias...",
                fieldDescription = "Terminal command input",
                useGlobalCyberKeyboard = false,
                leadingContent = {
                    Text(
                        text = CommandEngine.PROMPT,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.cyberGreen,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(
                    onSend = {
                        triggerHaptic()
                        onExecute()
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { state ->
                        if (state.isFocused) onInputActivated()
                    }
            )

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = {
                    triggerHaptic()
                    onExecute()
                },
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, colors.cyberGreenDim, RoundedCornerShape(10.dp)),
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = colors.cyberGreen,
                    contentColor = colors.backgroundPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = "Execute command"
                )
            }
        }
    }
}
