package com.barryburgle.gameapp.ui.radio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.barryburgle.gameapp.model.radio.RadioState
import com.barryburgle.gameapp.service.radio.RadioService
import java.util.Locale
import kotlin.math.roundToInt

private const val MIN_FREQUENCY_MHZ = 88f
private const val FREQUENCY_STEP_MHZ = 0.5f
private const val MAX_FREQUENCY_TICK = 40

/**
 * Automatically scrolling "radio is live" strip shown at the top of the non-settings screens.
 * The whole experience lives in one card that starts as the strip and expands downward when
 * tapped, revealing the vintage frequency rotor and the listening actions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RadioTicker(
    state: RadioState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val current = state.currentItem ?: return
    val context = LocalContext.current
    val text = remember(current.title) {
        val label = " \uD83D\uDCFB  Daygame Radio is live • ${current.title} "
        label.repeat(3)
    }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.Red)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = text,
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            velocity = 32.dp
                        )
                )
            }
            AnimatedVisibility(
                visible = state.isTickerExpanded,
                enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FakeFrequencyRotor(
                        state = state,
                        currentPath = current.path
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { RadioService.stopListening() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Stop listening",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Button(
                            onClick = { RadioService.keepListening(context) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Podcasts,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Keep listening",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Vintage radio frequency band: a horizontally scrollable scale of fixed frequency ticks with a
 * fixed central needle whose tip points at the currently selected frequency. After dragging the
 * band and releasing, the radio plays tuning noise and jumps to the file mapped to that frequency.
 */
@Composable
private fun FakeFrequencyRotor(
    state: RadioState,
    currentPath: String
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val items = state.items
    val scrollState = rememberScrollState()
    val tickSpacing: Dp = 28.dp
    val spacingPx = with(density) { tickSpacing.toPx() }

    fun itemIndexForTick(tick: Int): Int {
        if (items.size <= 1) return 0
        return ((tick.toFloat() / MAX_FREQUENCY_TICK) * (items.size - 1))
            .roundToInt()
            .coerceIn(0, items.size - 1)
    }

    fun tickForItemIndex(index: Int): Int {
        if (items.size <= 1) return MAX_FREQUENCY_TICK / 2
        return ((index.toFloat() / (items.size - 1)) * MAX_FREQUENCY_TICK)
            .roundToInt()
            .coerceIn(0, MAX_FREQUENCY_TICK)
    }

    val currentIndex = items.indexOfFirst { it.path == currentPath }.coerceAtLeast(0)
    var initialized by remember { mutableStateOf(false) }
    var programmaticScroll by remember { mutableStateOf(false) }
    var userScrolled by remember { mutableStateOf(false) }
    var tuningTargetPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scrollState.maxValue) {
        if (!initialized && scrollState.maxValue > 0) {
            initialized = true
            programmaticScroll = true
            scrollState.scrollTo(
                (tickForItemIndex(currentIndex) * spacingPx)
                    .roundToInt()
                    .coerceIn(0, scrollState.maxValue)
            )
            programmaticScroll = false
        }
    }

    LaunchedEffect(currentPath) {
        if (initialized && currentPath != tuningTargetPath) {
            programmaticScroll = true
            scrollState.animateScrollTo(
                (tickForItemIndex(currentIndex) * spacingPx)
                    .roundToInt()
                    .coerceIn(0, scrollState.maxValue)
            )
            programmaticScroll = false
        } else if (currentPath == tuningTargetPath) {
            tuningTargetPath = null
        }
    }

    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            if (!programmaticScroll) userScrolled = true
        } else if (userScrolled) {
            userScrolled = false
            val tick = (scrollState.value / spacingPx)
                .roundToInt()
                .coerceIn(0, MAX_FREQUENCY_TICK)
            val targetIndex = itemIndexForTick(tick)
            tuningTargetPath = items.getOrNull(targetIndex)?.path
            RadioService.tuneToIndex(context, targetIndex)
        }
    }

    val centeredTick = (scrollState.value / spacingPx)
        .roundToInt()
        .coerceIn(0, MAX_FREQUENCY_TICK)
    val frequency = MIN_FREQUENCY_MHZ + centeredTick * FREQUENCY_STEP_MHZ
    val frequencyLabel = String.format(Locale.US, "%.1f FM", frequency)
    val needleColor = MaterialTheme.colorScheme.onSurface

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        val sidePadding = (maxWidth - tickSpacing) / 2
        Row(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(scrollState)
                .padding(horizontal = sidePadding),
            verticalAlignment = Alignment.Bottom
        ) {
            for (tick in 0..MAX_FREQUENCY_TICK) {
                val tickFrequency = MIN_FREQUENCY_MHZ + tick * FREQUENCY_STEP_MHZ
                val isMajor = tick % 4 == 0
                val isMedium = tick % 2 == 0
                val tickHeight = when {
                    isMajor -> 22.dp
                    isMedium -> 14.dp
                    else -> 8.dp
                }
                Column(
                    modifier = Modifier
                        .width(tickSpacing)
                        .height(72.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (isMajor) {
                        Text(
                            text = String.format(Locale.US, "%.0f", tickFrequency),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                    }
                    Box(
                        modifier = Modifier
                            .width(if (isMajor) 2.dp else 1.dp)
                            .height(tickHeight)
                            .background(
                                if (isMajor) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                }
                            )
                    )
                }
            }
        }
        // Fixed arrow dropping from the top onto the selected frequency, with a soft shadow
        // projected over the frequency scale below it.
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = frequencyLabel,
                color = needleColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(1.dp))
            Canvas(modifier = Modifier.size(width = 20.dp, height = 5.dp)) {
                val path = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width / 2f, size.height)
                    close()
                }
                drawPath(path = path, color = needleColor)
            }
            Box(
                modifier = Modifier
                    .width(12.dp)
                    .height(40.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

/**
 * Live radio strip that can be dropped into any non-settings screen. It sits below the system
 * status bar; tapping starts the radio and expands the strip in place.
 */
@Composable
fun RadioTickerHeader(modifier: Modifier = Modifier) {
    val radioState by RadioService.state.collectAsState()
    val context = LocalContext.current
    if (radioState.isEnabled && radioState.currentItem != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 6.dp)
        ) {
            RadioTicker(
                state = radioState,
                onClick = { RadioService.onTickerTapped(context) }
            )
        }
    }
}
