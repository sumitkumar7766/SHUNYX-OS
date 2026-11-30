package com.shunyx.os.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.KeyboardReturn
import androidx.compose.material.icons.outlined.SpaceBar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalTextInputService
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.core.utilities.CyberSoundEngine
import kotlinx.coroutines.awaitCancellation

private val AlphaRow1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
private val AlphaRow2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
private val AlphaRow3 = listOf("z", "x", "c", "v", "b", "n", "m")

private val SymbolRow1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val SymbolRow2 = listOf("-", "_", ".", "/", ":", "@", "#", "$", "*")
private val SymbolRow3 = listOf("+", "=", "<", ">", "[", "]", "?")

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun BlockSystemKeyboard(content: @Composable () -> Unit) {
    @Suppress("DEPRECATION")
    CompositionLocalProvider(LocalTextInputService provides null) {
        InterceptPlatformTextInput(
            interceptor = { _, _ -> awaitCancellation() },
            content = content
        )
    }
}

data class CyberKeyboardTarget(
    val onCharacter: (String) -> Unit,
    val onBackspace: () -> Unit,
    val onEnter: () -> Unit
)

@Stable
class CyberKeyboardController {
    var activeTarget by mutableStateOf<CyberKeyboardTarget?>(null)
        private set

    fun attach(target: CyberKeyboardTarget) {
        activeTarget = target
    }

    fun detach() {
        activeTarget = null
    }
}

val LocalCyberKeyboardController = staticCompositionLocalOf<CyberKeyboardController?> { null }

@Composable
fun CyberKeyboard(
    onCharacter: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    var symbolsMode by remember { mutableStateOf(false) }
    var uppercase by remember { mutableStateOf(false) }

    val row1 = if (symbolsMode) SymbolRow1 else AlphaRow1
    val row2 = if (symbolsMode) SymbolRow2 else AlphaRow2
    val row3 = if (symbolsMode) SymbolRow3 else AlphaRow3

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.backgroundSecondary.copy(alpha = 0.96f))
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            row1.forEach { key ->
                val out = if (!symbolsMode && uppercase) key.uppercase() else key
                CyberKey(
                    label = out,
                    onClick = {
                        CyberSoundEngine.playKeyPress()
                        onCharacter(out)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Row 2
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            row2.forEach { key ->
                val out = if (!symbolsMode && uppercase) key.uppercase() else key
                CyberKey(
                    label = out,
                    onClick = {
                        CyberSoundEngine.playKeyPress()
                        onCharacter(out)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Row 3 (Shift / Keys / Backspace)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CyberKey(
                label = if (symbolsMode) "ABC" else if (uppercase) "CAP" else "shf",
                isAccent = !symbolsMode && uppercase,
                onClick = {
                    CyberSoundEngine.playKeyPress()
                    if (symbolsMode) {
                        symbolsMode = false
                    } else {
                        uppercase = !uppercase
                    }
                },
                modifier = Modifier.weight(1.4f)
            )
            row3.forEach { key ->
                val out = if (!symbolsMode && uppercase) key.uppercase() else key
                CyberKey(
                    label = out,
                    onClick = {
                        CyberSoundEngine.playKeyPress()
                        onCharacter(out)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            CyberActionKey(
                onClick = {
                    CyberSoundEngine.playBackspace()
                    onBackspace()
                },
                modifier = Modifier.weight(1.4f)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                    contentDescription = "Backspace",
                    tint = colors.warning,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Row 4 (123/ABC, Space, Enter)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CyberKey(
                label = if (symbolsMode) "ABC" else "123",
                isAccent = symbolsMode,
                onClick = {
                    CyberSoundEngine.playKeyPress()
                    symbolsMode = !symbolsMode
                },
                modifier = Modifier.weight(1.6f)
            )
            CyberActionKey(
                onClick = {
                    CyberSoundEngine.playKeyPress()
                    onCharacter(" ")
                },
                modifier = Modifier.weight(4.5f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.SpaceBar,
                    contentDescription = "Space",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            CyberActionKey(
                isPrimary = true,
                onClick = {
                    CyberSoundEngine.playEnter()
                    onEnter()
                },
                modifier = Modifier.weight(1.9f)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardReturn,
                    contentDescription = "Execute",
                    tint = colors.backgroundPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CyberKey(
    label: String,
    isAccent: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    val triggerHaptic = rememberCyberHapticAction()
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isAccent) colors.cyberGreenMuted else colors.surface)
            .border(
                width = 1.dp,
                color = if (isAccent) colors.cyberGreen else colors.border,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable {
                triggerHaptic()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            fontWeight = FontWeight.SemiBold,
            color = if (isAccent) colors.cyberGreen else colors.textPrimary
        )
    }
}

@Composable
private fun CyberActionKey(
    isPrimary: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = ShunyxTheme.colors
    val triggerHaptic = rememberCyberHapticAction()
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isPrimary) colors.cyberGreen else colors.surfaceElevated)
            .border(
                width = 1.dp,
                color = if (isPrimary) colors.cyberGreen else colors.border,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable {
                triggerHaptic()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
