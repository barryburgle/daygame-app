package com.barryburgle.gameapp.ui.utilities.selection

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

// TODO: use this everywhere HorizontalPager is used
@Composable
fun <T> DottedHorizontalPager(
    items: List<T>,
    modifier: Modifier = Modifier,
    pageSpacing: Dp = 4.dp,
    dotsSpacing: Dp = 6.dp,
    dotsTopPadding: Dp = 8.dp,
    pagerState: PagerState = rememberPagerState(pageCount = { items.size }),
    pageContent: @Composable (item: T, page: Int) -> Unit
) {
    if (items.isEmpty()) return

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            pageSpacing = pageSpacing
        ) { page ->
            pageContent(items[page], page)
        }

        DottedPagerIndicator(
            pagerState = pagerState,
            pageCount = items.size,
            dotsSpacing = dotsSpacing,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = dotsTopPadding)
        )
    }
}

@Composable
private fun DottedPagerIndicator(
    pagerState: PagerState,
    pageCount: Int,
    dotsSpacing: Dp,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    val indicatorHeight = 16.dp

    Canvas(
        modifier = modifier.height(indicatorHeight)
    ) {
        if (pageCount <= 0) return@Canvas

        val selectedRadius = 3.5.dp.toPx()
        val unselectedRadius = 3.dp.toPx()
        val slotSpacing = dotsSpacing.toPx() + 6.dp.toPx()
        val centerX = size.width / 2f
        val centerY = size.height / 2f

        // Continuous pager position (e.g. 2.35 while dragging from page 2 to 3), derived from
        // the visible page offsets so the whole dot strip follows the card at any drag speed.
        val layoutInfo = pagerState.layoutInfo
        val pageWidth = layoutInfo.pageSize.toFloat()
        val anchor = layoutInfo.visiblePagesInfo.firstOrNull {
            it.index == pagerState.currentPage
        } ?: layoutInfo.visiblePagesInfo.firstOrNull()
        val position = if (anchor != null && pageWidth > 0f) {
            (anchor.index - anchor.offset / pageWidth)
                .coerceIn(0f, (pageCount - 1).toFloat())
        } else {
            pagerState.currentPage.toFloat()
        }

        // The strip is centered on the continuous pager position, so the whole dotted row flows
        // sideways with the card and the current page stays under the center highlight.
        val maxDistance = 5f
        val firstIndex = floor(position - maxDistance).toInt().coerceAtLeast(0)
        val lastIndex = ceil(position + maxDistance).toInt().coerceAtMost(pageCount - 1)
        for (index in firstIndex..lastIndex) {
            val distance = abs(index - position)
            if (distance > maxDistance) continue
            // Dots shrink and fade as they reach the left/right borders of the centered strip.
            val borderScale = ((maxDistance - distance) / 2f).coerceIn(0f, 1f)
            if (borderScale <= 0f) continue

            val selection = (1f - distance).coerceIn(0f, 1f)
            val radius = (unselectedRadius + (selectedRadius - unselectedRadius) * selection) *
                    (0.4f + 0.6f * borderScale)
            val baseColor = lerp(inactiveColor.copy(alpha = 0.35f), activeColor, selection)
            drawCircle(
                color = baseColor.copy(alpha = baseColor.alpha * borderScale),
                radius = radius,
                center = Offset(centerX + (index - position) * slotSpacing, centerY)
            )
        }
    }
}
