package com.shunyx.os.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.model.AppShellItem

val LocalCyberHapticsEnabled = staticCompositionLocalOf { true }

@Composable
fun ProvideCyberHaptics(enabled: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalCyberHapticsEnabled provides enabled, content = content)
}

@Composable
fun rememberCyberHapticAction(): () -> Unit {
    val enabled = LocalCyberHapticsEnabled.current
    val haptic = LocalHapticFeedback.current
    return remember(enabled, haptic) {
        {
            if (enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
}

fun Modifier.neonBorder(
    borderColor: Color,
    cornerRadius: Dp = 12.dp,
    borderWidth: Dp = 1.dp
): Modifier = this.border(
    width = borderWidth,
    color = borderColor,
    shape = RoundedCornerShape(cornerRadius)
)

@Composable
fun ShunyxEmblem(
    modifier: Modifier = Modifier,
    primaryColor: Color = ShunyxTheme.colors.cyberGreen,
    secondaryColor: Color = ShunyxTheme.colors.cyberGreenDim
) {
    Canvas(
        modifier = modifier.semantics {
            contentDescription = "SHUNYX OS emblem"
        }
    ) {
        val w = size.width
        val h = size.height

        val outerShield = Path().apply {
            moveTo(w * 0.14f, h * 0.22f)
            lineTo(w * 0.39f, h * 0.22f)
            lineTo(w * 0.50f, h * 0.56f)
            lineTo(w * 0.61f, h * 0.22f)
            lineTo(w * 0.86f, h * 0.22f)
            lineTo(w * 0.56f, h * 0.86f)
            lineTo(w * 0.44f, h * 0.86f)
            close()
        }
        drawPath(path = outerShield, color = primaryColor)

        val innerCore = Path().apply {
            moveTo(w * 0.26f, h * 0.28f)
            lineTo(w * 0.36f, h * 0.28f)
            lineTo(w * 0.50f, h * 0.68f)
            lineTo(w * 0.64f, h * 0.28f)
            lineTo(w * 0.74f, h * 0.28f)
            lineTo(w * 0.54f, h * 0.80f)
            lineTo(w * 0.46f, h * 0.80f)
            close()
        }
        drawPath(path = innerCore, color = secondaryColor)

        // Crisp cyber crosshair accents
        val stroke = Stroke(width = (w * 0.045f).coerceAtLeast(1.5f), cap = StrokeCap.Square)
        drawLine(
            color = primaryColor,
            start = Offset(w * 0.50f, h * 0.08f),
            end = Offset(w * 0.50f, h * 0.18f),
            strokeWidth = stroke.width
        )
        drawLine(
            color = primaryColor,
            start = Offset(w * 0.08f, h * 0.50f),
            end = Offset(w * 0.18f, h * 0.50f),
            strokeWidth = stroke.width
        )
        drawLine(
            color = primaryColor,
            start = Offset(w * 0.82f, h * 0.50f),
            end = Offset(w * 0.92f, h * 0.50f),
            strokeWidth = stroke.width
        )
    }
}

@Composable
fun CyberCard(
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    borderColor: Color = if (emphasized) ShunyxTheme.colors.cyberGreenDim else ShunyxTheme.colors.border,
    containerColor: Color = ShunyxTheme.colors.surface.copy(alpha = 0.94f),
    cornerRadius: Dp = 12.dp,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val triggerHaptic = rememberCyberHapticAction()
    val shape = RoundedCornerShape(cornerRadius)
    val clickModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable {
                triggerHaptic()
                onClick()
            }
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .then(clickModifier)
            .neonBorder(borderColor = borderColor, cornerRadius = cornerRadius),
        shape = shape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun TerminalPanel(
    modifier: Modifier = Modifier,
    headerContent: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = ShunyxTheme.colors
    Surface(
        modifier = modifier.neonBorder(borderColor = colors.cyberGreenDim, cornerRadius = 12.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.backgroundSecondary.copy(alpha = 0.96f),
        tonalElevation = 0.dp
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                headerContent()
            }
            CyberDivider(color = colors.border)
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
fun CyberDivider(
    modifier: Modifier = Modifier,
    color: Color = ShunyxTheme.colors.border
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = color
    )
}

@Composable
fun StatusIndicator(
    label: String,
    dotColor: Color = ShunyxTheme.colors.cyberGreen,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.backgroundSecondary)
            .border(1.dp, dotColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = dotColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null
) {
    val colors = ShunyxTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .background(colors.cyberGreen, RoundedCornerShape(2.dp))
            )
            Text(
                text = "> $title",
                style = MaterialTheme.typography.labelLarge,
                color = colors.cyberGreen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CyberButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
    accentColor: Color = ShunyxTheme.colors.cyberGreen
) {
    val colors = ShunyxTheme.colors
    val triggerHaptic = rememberCyberHapticAction()
    val shape = RoundedCornerShape(10.dp)

    if (filled) {
        Button(
            onClick = {
                triggerHaptic()
                onClick()
            },
            modifier = modifier.defaultMinSize(minHeight = 48.dp),
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = colors.backgroundPrimary,
                disabledContainerColor = colors.border,
                disabledContentColor = colors.textSecondary
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        OutlinedButton(
            onClick = {
                triggerHaptic()
                onClick()
            },
            modifier = modifier.defaultMinSize(minHeight = 48.dp),
            enabled = enabled,
            shape = shape,
            border = BorderStroke(1.dp, if (enabled) accentColor.copy(alpha = 0.65f) else colors.border),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = colors.surface,
                contentColor = accentColor,
                disabledContainerColor = colors.backgroundSecondary,
                disabledContentColor = colors.textSecondary
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) accentColor else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CommandField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    fieldDescription: String = placeholder,
    useGlobalCyberKeyboard: Boolean = true
) {
    val colors = ShunyxTheme.colors
    val cyberKeyboardController = LocalCyberKeyboardController.current
    val focusManager = LocalFocusManager.current
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .onFocusChanged { state ->
                if (useGlobalCyberKeyboard && cyberKeyboardController != null) {
                    if (state.isFocused) {
                        cyberKeyboardController.attach(
                            CyberKeyboardTarget(
                                onCharacter = { ch -> currentOnValueChange(currentValue + ch) },
                                onBackspace = {
                                    if (currentValue.isNotEmpty()) {
                                        currentOnValueChange(currentValue.dropLast(1))
                                    }
                                },
                                onEnter = {
                                    cyberKeyboardController.detach()
                                    focusManager.clearFocus()
                                }
                            )
                        )
                    }
                }
            }
            .semantics { contentDescription = fieldDescription },
        singleLine = singleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = leadingContent,
        trailingIcon = trailingContent,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.backgroundSecondary,
            unfocusedContainerColor = colors.backgroundSecondary,
            focusedBorderColor = colors.cyberGreen,
            unfocusedBorderColor = colors.border,
            cursorColor = colors.cyberGreen,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary
        )
    )
}

@Composable
fun CyberProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    fillColor: Color = ShunyxTheme.colors.cyberGreen
) {
    val colors = ShunyxTheme.colors
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(colors.cyberGreenMuted)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(fillColor)
            )
        }
    }
}

@Composable
fun SystemMetricCard(
    title: String,
    primaryValue: String,
    secondaryValue: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accentColor: Color = ShunyxTheme.colors.cyberGreen,
    progress: Float? = null,
    tertiaryValue: String? = null
) {
    val colors = ShunyxTheme.colors
    CyberCard(
        modifier = modifier,
        borderColor = colors.border,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.backgroundSecondary)
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = primaryValue,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = secondaryValue,
            style = MaterialTheme.typography.bodyMedium,
            color = accentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        if (tertiaryValue != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = tertiaryValue,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (progress != null) {
            Spacer(modifier = Modifier.height(8.dp))
            CyberProgressBar(progress = progress, fillColor = accentColor)
        }
    }
}

/**
 * Phase 2-ready application tile component.
 */
@Composable
fun AppIconTile(
    item: AppShellItem,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    CyberCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.backgroundSecondary)
                    .border(1.dp, colors.cyberGreenDim, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = item.displayName,
                    tint = colors.cyberGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CyberNavigationItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    val triggerHaptic = rememberCyberHapticAction()
    val tint = if (selected) colors.cyberGreen else colors.textSecondary
    val bg = if (selected) colors.cyberGreenMuted.copy(alpha = 0.55f) else Color.Transparent
    val border = if (selected) colors.cyberGreenDim else Color.Transparent
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = {
                    triggerHaptic()
                    onClick()
                }
            )
            .semantics {
                this.selected = selected
                contentDescription = label
            }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
