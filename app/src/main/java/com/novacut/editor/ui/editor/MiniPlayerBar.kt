package com.novacut.editor.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.novacut.editor.R
import com.novacut.editor.ui.theme.ClearCutAccents
import com.novacut.editor.ui.theme.ClearCutChromeIconButton
import com.novacut.editor.ui.theme.LocalClearCutColors
import com.novacut.editor.ui.theme.Radius

@Composable
fun MiniPlayerBar(
    isPlaying: Boolean,
    playheadMs: Long,
    totalDurationMs: Long,
    onTogglePlayback: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val semanticColors = LocalClearCutColors.current
    val colors = LocalClearCutColors.current
    val progress = if (totalDurationMs > 0L) {
        (playheadMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val currentFormatted = formatTimecode(playheadMs)
    val totalFormatted = formatTimecode(totalDurationMs)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.panel,
        shape = RoundedCornerShape(topStart = Radius.lg, topEnd = Radius.lg),
        border = BorderStroke(
            1.dp,
            ClearCutAccents.Rosewater.copy(alpha = 0.16f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            colors.panelHighest.copy(alpha = 0.94f),
                            colors.panel.copy(alpha = 0.98f)
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ClearCutChromeIconButton(
                icon = Icons.Default.Replay5,
                contentDescription = "Recuar 5 segundos",
                onClick = {
                    val targetMs = (playheadMs - 5_000L).coerceAtLeast(0L)
                    onSeek(targetMs)
                },
                containerColor = colors.panelHighest,
                borderColor = ClearCutAccents.Sky.copy(alpha = 0.22f),
                shape = RoundedCornerShape(Radius.md)
            )

            ClearCutChromeIconButton(
                icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = stringResource(
                    if (isPlaying) R.string.editor_pause_cd else R.string.editor_play_cd
                ),
                onClick = onTogglePlayback,
                containerColor = colors.panelHighest,
                borderColor = ClearCutAccents.Rosewater.copy(alpha = 0.22f),
                shape = RoundedCornerShape(Radius.md)
            )

            ClearCutChromeIconButton(
                icon = Icons.Default.Forward5,
                contentDescription = "Avançar 5 segundos",
                onClick = {
                    val maxMs = totalDurationMs.coerceAtLeast(0L)
                    val targetMs = (playheadMs + 5_000L).coerceAtMost(maxMs)
                    onSeek(targetMs)
                },
                containerColor = colors.panelHighest,
                borderColor = ClearCutAccents.Sky.copy(alpha = 0.22f),
                shape = RoundedCornerShape(Radius.md)
            )

            Text(
                text = currentFormatted,
                color = colors.text,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .width(42.dp)
                    .clearAndSetSemantics {},
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Slider(
                value = progress,
                onValueChange = { fraction ->
                    if (totalDurationMs > 0L) {
                        onSeek((fraction * totalDurationMs).toLong())
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = "Barra de progresso do vídeo"
                        stateDescription = "$currentFormatted de $totalFormatted"
                    },
                colors = SliderDefaults.colors(
                    thumbColor = ClearCutAccents.Sky,
                    activeTrackColor = ClearCutAccents.Sky,
                    inactiveTrackColor = semanticColors.surface
                )
            )

            Text(
                text = totalFormatted,
                color = colors.subtext,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .width(42.dp)
                    .clearAndSetSemantics {},
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
