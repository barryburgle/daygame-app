package com.barryburgle.gameapp.ui.input.recording

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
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
    var rewindRotation by remember { mutableFloatStateOf(0f) }
    var forwardRotation by remember { mutableFloatStateOf(0f) }
    val rewindIconRotation by animateFloatAsState(
        targetValue = rewindRotation,
        animationSpec = tween(durationMillis = 450),
        label = "rewindIconRotation"
    )
    val forwardIconRotation by animateFloatAsState(
        targetValue = forwardRotation,
        animationSpec = tween(durationMillis = 450),
        label = "forwardIconRotation"
    )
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
                    rewindRotation -= 360f
                    seekToMs(currentPositionMs - 5000)
                },
                imageVector = Icons.Default.RotateLeft,
                iconModifier = Modifier
                    .graphicsLayer { rotationZ = rewindIconRotation }
                    .scale(1.15f),
                contentDescription = "Rewind 5 seconds"
            )
            LittleBodyText(
                text = "5",
                color = MaterialTheme.colorScheme.inversePrimary,
                modifier = Modifier.zIndex(1f)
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
            contentDescription = "Take note",
            glowing = true
        )
        Box(contentAlignment = Alignment.Center) {
            IconShadowButton(
                onClick = {
                    forwardRotation += 360f
                    seekToMs(currentPositionMs + 10000)
                },
                imageVector = Icons.Default.RotateRight,
                iconModifier = Modifier
                    .graphicsLayer { rotationZ = forwardIconRotation }
                    .scale(1.15f),
                contentDescription = "Forward 10 seconds"
            )
            LittleBodyText(
                text = "10",
                color = MaterialTheme.colorScheme.inversePrimary,
                modifier = Modifier.zIndex(1f)
            )
        }
    }
}