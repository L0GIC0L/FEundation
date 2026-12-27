package com.feundation.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.feundation.app.ui.adaptive.HingeSplit
import com.feundation.app.ui.adaptive.LocalScreenSettled
import com.feundation.app.ui.adaptive.currentFold
import com.feundation.app.ui.motion.LocalScreenLeft

/** Posture information for foldables such as the Pixel Fold. Hinge bounds are in window pixels. */
data class FoldState(
    val isTabletop: Boolean,
    val isBook: Boolean,
    val verticalHinge: Rect?,
    val horizontalHinge: Rect?,
)

@Composable
fun rememberFoldState(): FoldState {
    val posture = currentWindowAdaptiveInfoV2().windowPosture
    val hinges = posture.hingeList
    val vertical = hinges.firstOrNull { it.isVertical }
    val horizontal = hinges.firstOrNull { !it.isVertical }
    return FoldState(
        isTabletop = posture.isTabletop,
        isBook = vertical != null && !vertical.isFlat,
        verticalHinge = vertical?.bounds,
        horizontalHinge = horizontal?.bounds,
    )
}

/** True when the window is at least Material's "medium" width (e.g. Pixel Fold unfolded). */
@Composable
fun isWideWindow(): Boolean = LocalConfiguration.current.screenWidthDp >= 600

/**
 * Side-by-side panes when there is room, single pane otherwise. On a foldable with a vertical
 * hinge, the split snaps to the fold so neither pane is creased.
 */
@Composable
fun TwoPane(
    modifier: Modifier = Modifier,
    minWidthForTwo: Dp = 600.dp,
    firstFraction: Float = 0.42f,
    showDivider: Boolean = true,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
    single: @Composable () -> Unit = first,
) {
    val fold = rememberFoldState()
    val density = LocalDensity.current
    var measuredX by remember { mutableStateOf<Float?>(null) }
    val settled = LocalScreenSettled.current
    val originX = measuredX ?: LocalScreenLeft.current
    BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { if (settled) measuredX = it.positionInWindow().x }) {
        if (maxWidth < minWidthForTwo) {
            single()
            return@BoxWithConstraints
        }
        val totalPx = with(density) { maxWidth.toPx() }
        val hinge = fold.verticalHinge
        val hingeSplit = hinge?.let { (it.left - originX) / totalPx }?.takeIf { it in 0.3f..0.7f }
        val gap = if (hinge != null && hingeSplit != null) with(density) { hinge.width.toDp() } else 0.dp
        val fraction = hingeSplit ?: firstFraction
        val firstWidth = maxWidth * fraction
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxHeight().width(firstWidth)) { first() }
            if (gap > 0.dp) Spacer(Modifier.width(gap)) else if (showDivider) VerticalDivider()
            Box(Modifier.fillMaxHeight().weight(1f)) { second() }
        }
    }
}

/**
 * Tabletop split: top half above the horizontal fold, bottom half below. Falls back to a
 * 50/50 split if no hinge is reported.
 */
@Composable
fun TabletopSplit(
    modifier: Modifier = Modifier,
    top: @Composable () -> Unit,
    bottom: @Composable () -> Unit,
) {
    val fold = rememberFoldState()
    val density = LocalDensity.current
    var originY by remember { mutableStateOf(0f) }
    BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { originY = it.positionInWindow().y }) {
        val totalPx = with(density) { maxHeight.toPx() }
        val hinge = fold.horizontalHinge
        val split = hinge?.let { (it.top - originY) / totalPx }?.takeIf { it in 0.2f..0.8f } ?: 0.5f
        val gap = hinge?.let { with(density) { it.height.toDp() } } ?: 0.dp
        val topHeight = maxHeight * split
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(topHeight)) { top() }
            Spacer(Modifier.height(gap))
            Box(Modifier.fillMaxWidth().weight(1f)) { bottom() }
        }
    }
}

/**
 * Cards in as many columns as the window has room for, each right under the one above it. On a foldable half open [first] and [second] lie on either side of
 * the hinge, each scrolling by itself, so that no card runs across it.
 */
@Composable
fun CardGrid(pad: PaddingValues, first: LazyStaggeredGridScope.() -> Unit, second: LazyStaggeredGridScope.() -> Unit) {
    val fold = currentFold()
    val room = Modifier.padding(top = pad.calculateTopPadding())
    if (fold.halfOpen) {
        HingeSplit(fold.book, fold.hinge, room, first = { CardColumns(pad, it, first) }, second = { CardColumns(pad, it, second) })
    } else {
        CardColumns(pad, room.fillMaxSize()) { first(); second() }
    }
}

@Composable
private fun CardColumns(pad: PaddingValues, modifier: Modifier, cards: LazyStaggeredGridScope.() -> Unit) = LazyVerticalStaggeredGrid(
    columns = StaggeredGridCells.Adaptive(minSize = 330.dp),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = pad.calculateBottomPadding() + 24.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalItemSpacing = 12.dp,
    modifier = modifier,
    content = cards,
)
