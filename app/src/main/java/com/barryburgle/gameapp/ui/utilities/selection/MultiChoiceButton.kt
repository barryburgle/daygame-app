package com.barryburgle.gameapp.ui.utilities.selection

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed

/**
 * @param icons icon of each segment, or null for a segment that shows [texts] instead.
 * @param texts text of each segment, read only when the matching icon is null.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiChoiceButton(
    icons: List<ImageVector?>,
    texts: List<String>,
    contentDescriptions: List<String>,
    modifier: Modifier,
    selectedOptions: SnapshotStateList<Boolean>,
    onCheckedChange: (Int) -> Unit
) {
    val selectedOptionsToDisplay = selectedOptions
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        MultiChoiceSegmentedButtonRow(
            modifier = modifier
                .height(35.dp)
                .fillMaxWidth(0.7f)
                .shadow(
                    elevation = 15.dp,
                    shape = RoundedCornerShape(20.dp),
                    spotColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f)
                )
        ) {
            icons.fastForEachIndexed { index, icon ->
                // optical feedback: the selected content pops, the unselected one shrinks a bit
                val contentScale by animateFloatAsState(
                    targetValue = if (selectedOptionsToDisplay[index]) 1f else 0.8f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "segmentContentScale"
                )
                SegmentedButton(
                    border = BorderStroke(0.dp, Color.Transparent),
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = icons.size
                    ),
                    checked = selectedOptionsToDisplay[index],
                    onCheckedChange = {
                        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        selectedOptionsToDisplay[index] = !selectedOptionsToDisplay[index]
                        onCheckedChange(index)
                    },
                    icon = {},
                    label = {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = contentScale
                                scaleY = contentScale
                            }
                        ) {
                            if (icon != null) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = contentDescriptions[index]
                                )
                            } else {
                                Text(
                                    text = texts[index],
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    },
                    colors = SegmentedButtonDefaults.colors(
                        activeContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        inactiveContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }
        }
    }
}