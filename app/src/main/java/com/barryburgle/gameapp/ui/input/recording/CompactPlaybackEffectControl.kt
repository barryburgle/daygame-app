package com.barryburgle.gameapp.ui.input.recording

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.ui.tool.utils.PercentLevelSlider
import com.barryburgle.gameapp.ui.tool.utils.Switch

/**
 * Compact flag + percentage slider used inside the player overview so the user can adjust the
 * live playback effects while listening.
 */
@Composable
fun CompactPlaybackEffectControl(
    label: String,
    enabled: Boolean,
    percent: Int,
    onEnabledChange: () -> Unit,
    onPercentChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.width(58.dp)
        )
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(modifier = Modifier.scale(0.6f)) {
                Switch(enabled, onEnabledChange)
            }
        }
        PercentLevelSlider(
            percent = percent,
            onPercentChange = onPercentChange,
            compact = true,
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp)
        )
    }
}
