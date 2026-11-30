package com.shunyx.os.feature.terminal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shunyx.os.core.theme.ShunyxTheme
import com.shunyx.os.domain.model.EntryTone
import com.shunyx.os.domain.model.TerminalEntry
import com.shunyx.os.domain.model.TerminalFontSize

@Composable
fun TerminalHistory(
    entries: List<TerminalEntry>,
    fontSize: TerminalFontSize,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val colors = ShunyxTheme.colors
    val textSize = fontSize.fontSizeSp.sp
    val lineHeight = (fontSize.fontSizeSp + 5f).sp

    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) {
            listState.animateScrollToItem(entries.lastIndex)
        }
    }

    if (entries.isEmpty()) {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(14.dp)
        ) {
            item {
                Text(
                    text = "SESSION BUFFER EMPTY — TYPE 'help' TO LIST COMMANDS.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = textSize,
                        lineHeight = lineHeight
                    ),
                    color = colors.textSecondary
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = entries,
            key = { it.id }
        ) { entry ->
            SelectionContainer {
                TerminalEntryRow(
                    entry = entry,
                    textSize = textSize,
                    lineHeight = lineHeight
                )
            }
        }
    }
}

@Composable
private fun TerminalEntryRow(
    entry: TerminalEntry,
    textSize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit
) {
    val colors = ShunyxTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
    ) {
        if (!entry.prompt.isNullOrBlank() && !entry.commandText.isNullOrBlank()) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = colors.cyberGreen,
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append(entry.prompt)
                        append(" ")
                    }
                    withStyle(SpanStyle(color = colors.textPrimary)) {
                        append(entry.commandText)
                    }
                },
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = textSize,
                    lineHeight = lineHeight
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        entry.lines.forEach { line ->
            val lineColor = when (line.tone) {
                EntryTone.SYSTEM -> colors.textSecondary
                EntryTone.COMMAND -> colors.cyberGreen
                EntryTone.OUTPUT -> colors.textPrimary
                EntryTone.ACCENT -> colors.cyberGreen
                EntryTone.WARNING -> colors.warning
                EntryTone.ERROR -> colors.error
            }
            Text(
                text = line.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = textSize,
                    lineHeight = lineHeight,
                    fontWeight = if (line.tone == EntryTone.ACCENT || line.tone == EntryTone.ERROR) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Normal
                    }
                ),
                color = lineColor
            )
        }
    }
}
