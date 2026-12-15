package com.barryburgle.gameapp.ui.input.recording

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.ui.input.dialog.text.WavyPlaceholder
import com.barryburgle.gameapp.ui.utilities.button.IconShadowButton
import com.barryburgle.gameapp.ui.utilities.text.body.LittleBodyText

@Composable
fun RecordingPlayerButtons(
    togglePlayPause: () -> Unit,
    triggerTakeNote: () -> Unit,
    seekToMs: (Int) -> Unit,
    currentPositionMs: Int,
    isThisPlaying: Boolean
) {
    WavyPlaceholder("Tap the notes button to write a new review point")
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth(0.9f)
            .background(
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                shape = RoundedCornerShape(30.dp)
            )
            .padding(5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            IconShadowButton(
                onClick = {
                    seekToMs(currentPositionMs - 5000)
                },
                imageVector = Icons.Default.RotateLeft,
                iconModifier = Modifier.scale(1.75f),
                contentDescription = "Rewind 5 seconds"
            )
            LittleBodyText(
                text = "5", color = MaterialTheme.colorScheme.inversePrimary
            )
        }
        IconShadowButton(
            onClick = togglePlayPause,
            imageVector = if (isThisPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (isThisPlaying) "Pause" else "Play"
        )
        IconShadowButton(
            onClick = triggerTakeNote,
            imageVector = Icons.Default.EditNote,
            contentDescription = "Take note"
        )
        Box(contentAlignment = Alignment.Center) {
            IconShadowButton(
                onClick = {
                    seekToMs(currentPositionMs + 10000)
                },
                imageVector = Icons.Default.RotateRight,
                iconModifier = Modifier.scale(1.75f),
                contentDescription = "Forward 10 seconds"
            )
            LittleBodyText(
                text = "10", color = MaterialTheme.colorScheme.inversePrimary
            )
        }
    }
}