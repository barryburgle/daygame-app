package com.barryburgle.gameapp.ui.utilities.selection

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed

/**
 * @param icons icon of each segment, or null for a segment that shows [texts] instead.
 * @param texts text of each segment, read only when the matching icon is null.
 * @param secondaryIcons optional small badge icon drawn over the matching segment icon.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiChoiceButton(
    icons: List<ImageVector?>,
    texts: List<String>,
    contentDescriptions: List<String>,
    modifier: Modifier,
    selectedOptions: SnapshotStateList<Boolean>,
    fillMaxWidthFraction: Float = 0.7f,
    showTextWithIcon: Boolean = false,
    contentColors: List<Color?> = emptyList(),
    secondaryIcons: List<ImageVector?> = emptyList(),
    secondaryContentColors: List<Color?> = emptyList(),
    animateContentScale: Boolean = true,
    onLongClick: ((Int) -> Unit)? = null,
    onCheckedChange: (Int) -> Unit
) {
    val selectedOptionsToDisplay = selectedOptions
    val haptic = LocalHapticFeedback.current
    // keep the long-press callback fresh even though pointerInput keeps its coroutine alive
    val currentOnLongClick = rememberUpdatedState(onLongClick)
    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        MultiChoiceSegmentedButtonRow(
            modifier = modifier
                .heightIn(min = 35.dp)
                .fillMaxWidth(fillMaxWidthFraction)
                .height(IntrinsicSize.Min)
                .shadow(
                    elevation = 15.dp,
                    shape = RoundedCornerShape(20.dp),
                    spotColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f)
                )
        ) {
            icons.fastForEachIndexed { index, icon ->
                val contentScale by animateFloatAsState(
                    targetValue = if (!animateContentScale) {
                        1f
                    } else if (selectedOptionsToDisplay[index]) {
                        1.0f
                    } else {
                        0.85f
                    },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "segmentContentScale"
                )
                val handleClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    selectedOptionsToDisplay[index] = !selectedOptionsToDisplay[index]
                    onCheckedChange(index)
                }
                val labelModifier = Modifier
                    .graphicsLayer {
                        scaleX = contentScale
                        scaleY = contentScale
                    }
                SegmentedButton(
                    modifier = Modifier
                        .fillMaxHeight()
                        .observeLongClick(index) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnLongClick.value?.invoke(index)
                        },
                    border = BorderStroke(0.dp, Color.Transparent),
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = icons.size
                    ),
                    checked = selectedOptionsToDisplay[index],
                    onCheckedChange = { handleClick() },
                    icon = {},
                    contentPadding = PaddingValues(
                        start = if (index == 0) {
                            if (showTextWithIcon) 10.dp else 2.dp
                        } else {
                            2.dp
                        },
                        end = if (index == icons.lastIndex) {
                            if (showTextWithIcon) 10.dp else 2.dp
                        } else {
                            2.dp
                        }
                    ),
                    label = {
                        val overrideColor = contentColors.getOrNull(index)
                        val contentColor = if (selectedOptionsToDisplay[index]) {
                            LocalContentColor.current
                        } else {
                            overrideColor ?: LocalContentColor.current
                        }
                        Box(modifier = labelModifier) {
                            if (icon != null) {
                                if (showTextWithIcon && texts[index].isNotBlank()) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        SegmentIcon(
                                            icon = icon,
                                            contentDescription = contentDescriptions[index],
                                            tint = contentColor,
                                            secondaryIcon = secondaryIcons.getOrNull(index),
                                            secondaryTint = secondaryContentColors.getOrNull(index)
                                                ?: MaterialTheme.colorScheme.error
                                        )
                                        val isLongLabel =
                                            texts[index].replace("\n", " ").length > 12
                                        Text(
                                            text = texts[index],
                                            style = if (isLongLabel) {
                                                MaterialTheme.typography.labelSmall
                                            } else {
                                                MaterialTheme.typography.labelLarge
                                            },
                                            color = contentColor,
                                            maxLines = if (isLongLabel) 3 else 2,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    SegmentIcon(
                                        icon = icon,
                                        contentDescription = contentDescriptions[index],
                                        tint = contentColor,
                                        secondaryIcon = secondaryIcons.getOrNull(index),
                                        secondaryTint = secondaryContentColors.getOrNull(index)
                                            ?: MaterialTheme.colorScheme.error,
                                        iconSize = null
                                    )
                                }
                            } else {
                                Text(
                                    text = texts[index],
                                    style = MaterialTheme.typography.labelLarge,
                                    color = contentColor
                                )
                            }
                        }
                    },
                    colors = SegmentedButtonDefaults.colors(
                        activeContentColor = MaterialTheme.colorScheme.onPrimary,
                        inactiveContentColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(
                            alpha = 0.75f
                        ),
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        inactiveContainerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                )
            }
        }
    }
}

@Composable
private fun SegmentIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    secondaryIcon: ImageVector?,
    secondaryTint: Color,
    iconSize: androidx.compose.ui.unit.Dp? = 24.dp
) {
    Box(
        modifier = if (iconSize != null) Modifier.size(iconSize) else Modifier,
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = if (iconSize != null) Modifier.size(iconSize) else Modifier
        )
        if (secondaryIcon != null) {
            Icon(
                imageVector = secondaryIcon,
                contentDescription = null,
                tint = secondaryTint,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(13.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

/**
 * Observes pointer events in the initial pass without consuming them, so the
 * SegmentedButton keeps its own whole-segment click and ripple while long press
 * can still be detected.
 */
private fun Modifier.observeLongClick(index: Int, onLongClick: () -> Unit): Modifier {
    return pointerInput(index) {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            val releasedBeforeTimeout = withTimeoutOrNull(
                viewConfiguration.longPressTimeoutMillis
            ) {
                var released = false
                while (!released) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) released = true
                }
                Unit
            }
            if (releasedBeforeTimeout == null) {
                onLongClick()
                // consume the eventual release so it does not also trigger a click
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                }
            }
        }
    }
}
