package com.shunyx.os.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.model.PinAuthResult
import kotlinx.coroutines.delay

@Composable
fun CyberAppIcon(
    appName: String,
    iconDrawable: Drawable?,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val colors = ShunyxTheme.colors
    val bitmap = remember(iconDrawable) {
        runCatching {
            iconDrawable?.toBitmap(width = 96, height = 96)?.asImageBitmap()
        }.getOrNull()
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.backgroundSecondary)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "$appName icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size - 6.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Apps,
                contentDescription = "$appName icon",
                tint = colors.cyberGreen,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@Composable
fun CyberStatusBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CyberConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    accentColor: Color = ShunyxTheme.colors.cyberGreen
) {
    val colors = ShunyxTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        CyberCard(
            emphasized = true,
            borderColor = accentColor.copy(alpha = 0.7f),
            contentPadding = PaddingValues(18.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = accentColor
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CyberButton(
                    text = "CANCEL",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                CyberButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    filled = true,
                    accentColor = accentColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun CyberPinGateDialog(
    targetTitle: String,
    subtitle: String = "ACCESS AUTHORIZATION REQUIRED",
    authResult: PinAuthResult?,
    expectedIdentityName: String? = null,
    showRecoveryOption: Boolean = false,
    onSubmitPin: (String) -> Unit,
    onRecoverWithMaster: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = ShunyxTheme.colors
    var pin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    val requiresIdentity = !expectedIdentityName.isNullOrBlank()
    var identityVerified by remember(expectedIdentityName) { mutableStateOf(!requiresIdentity) }
    var identityInput by remember { mutableStateOf("") }
    var identityError by remember { mutableStateOf<String?>(null) }

    val initialLockout = (authResult as? PinAuthResult.LockedOut)?.remainingSeconds ?: 0L
    var cooldownRemaining by remember(authResult) { mutableIntStateOf(initialLockout.toInt()) }

    LaunchedEffect(cooldownRemaining) {
        if (cooldownRemaining > 0) {
            delay(1000L)
            cooldownRemaining--
        }
    }

    LaunchedEffect(authResult) {
        if (authResult is PinAuthResult.InvalidPin || authResult is PinAuthResult.LockedOut) {
            pin = ""
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BlockSystemKeyboard {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .neonBorder(borderColor = colors.cyberGreen, cornerRadius = 14.dp),
            shape = RoundedCornerShape(14.dp),
            color = colors.backgroundSecondary
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Security Gate",
                        tint = colors.cyberGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "SHUNYX SECURITY GATE",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.cyberGreen
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "TARGET: ${targetTitle.uppercase()}",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (!identityVerified) {
                    Text(
                        text = "[AUTH_CHALLENGE // IDENTITY PROOF]",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.cyberGreen
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    CommandField(
                        value = identityInput,
                        onValueChange = {
                            identityInput = it
                            identityError = null
                        },
                        placeholder = "ENTER OPERATOR CALLSIGN...",
                        fieldDescription = "Operator identity name",
                        useGlobalCyberKeyboard = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!identityError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .neonBorder(borderColor = colors.error, cornerRadius = 8.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = colors.error.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = identityError!!,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.error,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberKeyboard(
                        onCharacter = { ch ->
                            identityInput += ch
                            identityError = null
                        },
                        onBackspace = {
                            if (identityInput.isNotEmpty()) {
                                identityInput = identityInput.dropLast(1)
                            }
                            identityError = null
                        },
                        onEnter = {
                            if (identityInput.trim().equals(expectedIdentityName?.trim(), ignoreCase = true)) {
                                identityVerified = true
                                identityError = null
                            } else {
                                identityError = "[!] INTRUSION ALERT: IDENTITY MISMATCH — ACCESS DENIED"
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CyberButton(
                        text = "VERIFY IDENTITY",
                        filled = true,
                        onClick = {
                            if (identityInput.trim().equals(expectedIdentityName?.trim(), ignoreCase = true)) {
                                identityVerified = true
                                identityError = null
                            } else {
                                identityError = "[!] INTRUSION ALERT: IDENTITY MISMATCH — ACCESS DENIED"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    PinDisplayRow(
                        pin = pin,
                        showPin = showPin,
                        onToggleVisibility = { showPin = !showPin }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        cooldownRemaining > 0 -> {
                            Text(
                                text = "SECURITY COOLDOWN ACTIVE (${cooldownRemaining}s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.warning,
                                textAlign = TextAlign.Center
                            )
                        }
                        authResult is PinAuthResult.InvalidPin -> {
                            Text(
                                text = "ACCESS DENIED — ${authResult.remainingAttemptsBeforeCooldown} ATTEMPTS REMAINING",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.error,
                                textAlign = TextAlign.Center
                            )
                        }
                        else -> {
                            Text(
                                text = "ENTER SECURITY PIN",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    CyberNumericKeypad(
                        enabled = cooldownRemaining <= 0,
                        onDigit = { digit ->
                            if (pin.length < 8) pin += digit
                        },
                        onBackspace = {
                            if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        },
                        onEnter = {
                            if (pin.isNotEmpty()) onSubmitPin(pin)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "CANCEL",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                    }

                    if (showRecoveryOption && onRecoverWithMaster != null) {
                        TextButton(onClick = onRecoverWithMaster) {
                            Text(
                                text = "MASTER RECOVERY",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.warning
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun CyberPinSetupDialog(
    title: String,
    subtitle: String,
    errorMessage: String?,
    onConfirmPinSetup: (pin: String, confirmPin: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShunyxTheme.colors
    var step by remember { mutableIntStateOf(1) }
    var firstPin by remember { mutableStateOf("") }
    var secondPin by remember { mutableStateOf("") }
    var showPin by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val activePin = if (step == 1) firstPin else secondPin
    val displayError = localError ?: errorMessage

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BlockSystemKeyboard {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .neonBorder(borderColor = colors.cyberGreen, cornerRadius = 14.dp),
            shape = RoundedCornerShape(14.dp),
            color = colors.backgroundSecondary
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.cyberGreen,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (step == 1) "STEP 1/2: ENTER NEW PIN (4–8 DIGITS)" else "STEP 2/2: CONFIRM PIN",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                PinDisplayRow(
                    pin = activePin,
                    showPin = showPin,
                    onToggleVisibility = { showPin = !showPin }
                )

                if (!displayError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.error,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                CyberNumericKeypad(
                    enabled = true,
                    onDigit = { digit ->
                        localError = null
                        if (step == 1 && firstPin.length < 8) {
                            firstPin += digit
                        } else if (step == 2 && secondPin.length < 8) {
                            secondPin += digit
                        }
                    },
                    onBackspace = {
                        localError = null
                        if (step == 1 && firstPin.isNotEmpty()) {
                            firstPin = firstPin.dropLast(1)
                        } else if (step == 2 && secondPin.isNotEmpty()) {
                            secondPin = secondPin.dropLast(1)
                        }
                    },
                    onEnter = {
                        if (step == 1) {
                            if (firstPin.length < 4) {
                                localError = "PIN must be at least 4 digits."
                            } else {
                                localError = null
                                step = 2
                            }
                        } else {
                            if (secondPin != firstPin) {
                                localError = "PIN confirmation does not match."
                                secondPin = ""
                            } else {
                                onConfirmPinSetup(firstPin, secondPin)
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            if (step == 2) {
                                step = 1
                                secondPin = ""
                                localError = null
                            } else {
                                onDismiss()
                            }
                        }
                    ) {
                        Text(
                            text = if (step == 2) "BACK" else "CANCEL",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "CLOSE",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun PinDisplayRow(
    pin: String,
    showPin: Boolean,
    onToggleVisibility: () -> Unit
) {
    val colors = ShunyxTheme.colors
    val masked = if (pin.isEmpty()) {
        "[ _ _ _ _ ]"
    } else if (showPin) {
        "[ ${pin.toCharArray().joinToString(" ")} ]"
    } else {
        "[ ${"•".repeat(pin.length).toCharArray().joinToString(" ")} ]"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = masked,
            style = MaterialTheme.typography.titleLarge,
            color = colors.cyberGreen,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center
        )
        IconButton(
            onClick = onToggleVisibility,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = if (showPin) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (showPin) "Hide PIN" else "Show PIN",
                tint = colors.textSecondary
            )
        }
    }
}

@Composable
private fun CyberNumericKeypad(
    enabled: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onEnter: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("DEL", "0", "ENTER")
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    KeypadButton(
                        label = key,
                        enabled = enabled,
                        isPrimaryAction = key == "ENTER",
                        onClick = {
                            when (key) {
                                "DEL" -> onBackspace()
                                "ENTER" -> onEnter()
                                else -> onDigit(key)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    enabled: Boolean,
    isPrimaryAction: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    val triggerHaptic = rememberCyberHapticAction()
    val bg = when {
        !enabled -> colors.backgroundPrimary
        isPrimaryAction -> colors.cyberGreen
        else -> colors.surface
    }
    val contentColor = when {
        !enabled -> colors.textSecondary
        isPrimaryAction -> colors.backgroundPrimary
        else -> colors.textPrimary
    }
    val borderColor = if (isPrimaryAction) colors.cyberGreen else colors.border

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) {
                triggerHaptic()
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        if (label == "DEL") {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Backspace,
                contentDescription = "Delete digit",
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}
