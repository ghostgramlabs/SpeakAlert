package com.ghostgramlabs.speakalert.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.toSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ghostgramlabs.speakalert.R
import kotlin.math.roundToInt

/** One stop of a [SpotlightTour]: the target it highlights and the tip shown beside it. */
data class SpotlightStep(val targetKey: String, val title: String, val body: String)

/**
 * Where each tour target sits on screen. Targets register with [Modifier.spotlightTarget];
 * the overlay reads their bounds, and scrolls each one into view before highlighting it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Stable
class SpotlightTourState {
    internal val bounds = mutableStateMapOf<String, Rect>()
    internal val requesters = mutableStateMapOf<String, BringIntoViewRequester>()
    internal var scrollState: ScrollState? = null
    internal var viewport by mutableStateOf<Rect?>(null)
}

/**
 * Marks the scrolling container the targets live in. Put it before `verticalScroll(scrollState)`
 * so it measures the visible area, not the whole content. With it the tour centres each target
 * in view; without it, it falls back to the minimal scroll of bringIntoView.
 */
fun Modifier.spotlightViewport(state: SpotlightTourState, scrollState: ScrollState): Modifier =
    this.onGloballyPositioned {
        state.scrollState = scrollState
        state.viewport = it.boundsInRoot()
    }

@Composable
fun rememberSpotlightTourState(): SpotlightTourState = remember { SpotlightTourState() }

/** Marks this element as the target named [key] of the tour driven by [state]. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.spotlightTarget(state: SpotlightTourState, key: String): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    DisposableEffect(state, key) {
        state.requesters[key] = requester
        onDispose {
            state.requesters.remove(key)
            state.bounds.remove(key)
        }
    }
    this
        .bringIntoViewRequester(requester)
        // Not boundsInRoot(): that is clipped to what is on screen, so a target below the fold
        // reports an empty box and the tour could neither scroll to it nor ring it.
        .onGloballyPositioned { state.bounds[key] = Rect(it.positionInRoot(), it.size.toSize()) }
}

/**
 * Full-screen coach-mark overlay: dims everything except the current step's target, rings it,
 * and points an arrow from the tip card at it. Touches never reach the screen underneath, so the
 * tour can't be left half-way by accident; [onFinish] runs once, on Skip or after the last step.
 * Steps whose target is not on screen (a section hidden in Settings) are left out.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpotlightTour(
    state: SpotlightTourState,
    steps: List<SpotlightStep>,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Targets register as the screen composes, which can be after this overlay; until one has,
    // there is nothing to show yet (and no reason to end the tour).
    val available = steps.filter { state.requesters.containsKey(it.targetKey) }
    if (available.isEmpty()) return
    var index by rememberSaveable { mutableStateOf(0) }
    val step = available[index.coerceIn(0, available.lastIndex)]

    val density = LocalDensity.current
    val scrollMarginPx = with(density) { 24.dp.toPx() }
    LaunchedEffect(step.targetKey) {
        val scroll = state.scrollState
        val viewport = state.viewport
        val bounds = state.bounds[step.targetKey]
        if (scroll != null && viewport != null && bounds != null) {
            // Centre the target where the page allows it, so the tip card has room on one side.
            // A target taller than the view is aligned to the top, below a small margin.
            val delta = if (bounds.height + 2 * scrollMarginPx > viewport.height) {
                bounds.top - viewport.top - scrollMarginPx
            } else {
                bounds.center.y - viewport.center.y
            }
            scroll.animateScrollTo((scroll.value + delta.roundToInt()).coerceIn(0, scroll.maxValue))
        } else {
            state.requesters[step.targetKey]?.bringIntoView()
        }
    }

    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var overlaySize by remember { mutableStateOf(Size.Zero) }
    val padPx = with(density) { 8.dp.toPx() }
    val edgePx = with(density) { 4.dp.toPx() }
    val safeTop = WindowInsets.safeDrawing.getTop(density) + edgePx
    val safeBottom = WindowInsets.safeDrawing.getBottom(density) + edgePx
    val target = state.bounds[step.targetKey]?.let {
        val padded = Rect(
            left = it.left - overlayOrigin.x - padPx,
            top = it.top - overlayOrigin.y - padPx,
            right = it.right - overlayOrigin.x + padPx,
            bottom = it.bottom - overlayOrigin.y + padPx
        )
        // Keep the ring on the visible screen: a target that runs off an edge or under a system
        // bar is ringed only where it can be seen, never cut off mid-stroke.
        if (overlaySize == Size.Zero) padded else Rect(
            left = padded.left.coerceAtLeast(edgePx),
            top = padded.top.coerceAtLeast(safeTop),
            right = padded.right.coerceAtMost(overlaySize.width - edgePx),
            bottom = padded.bottom.coerceAtMost(overlaySize.height - safeBottom)
        ).takeIf { r -> r.width > 0f && r.height > 0f }
    }
    val ringColor = MaterialTheme.colorScheme.primary
    val arrowColor = Color.White

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned {
                overlayOrigin = it.boundsInRoot().topLeft
                overlaySize = it.size.toSize()
            }
            // Swallow every touch: the screen behind is for looking at, not using, mid-tour.
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        val screenHeightPx = with(density) { maxHeight.toPx() }
        val screenWidthPx = with(density) { maxWidth.toPx() }
        // Put the tip in the larger free area so it never covers what it describes.
        val tipBelow = target == null || target.center.y < screenHeightPx / 2f
        var cardHeightPx by remember { mutableStateOf(0) }
        val gapPx = with(density) { 56.dp.toPx() }
        val marginPx = with(density) { 16.dp.toPx() }
        val cardTopPx = when {
            target == null -> (screenHeightPx - cardHeightPx) / 2f
            tipBelow -> (target.bottom + gapPx)
                .coerceAtMost(screenHeightPx - cardHeightPx - marginPx - safeBottom)
            else -> (target.top - gapPx - cardHeightPx).coerceAtLeast(marginPx + safeTop)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            drawRect(Color.Black.copy(alpha = 0.72f))
            if (target != null) {
                val radius = CornerRadius(16.dp.toPx())
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = target.topLeft,
                    size = target.size,
                    cornerRadius = radius,
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = ringColor,
                    topLeft = target.topLeft,
                    size = target.size,
                    cornerRadius = radius,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawPointer(
                    target = target,
                    cardEdgeY = if (tipBelow) cardTopPx else cardTopPx + cardHeightPx,
                    screenWidth = screenWidthPx,
                    color = arrowColor
                )
            }
        }

        Surface(
            modifier = Modifier
                .offset { IntOffset(0, cardTopPx.roundToInt()) }
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .onSizeChanged { cardHeightPx = it.height }
                .semantics { liveRegion = LiveRegionMode.Polite },
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // "1 of 1" says nothing, so a single tip goes without a count.
                if (available.size > 1) {
                    Text(
                        text = stringResource(R.string.quick_progress, index + 1, available.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(text = step.body, style = MaterialTheme.typography.bodyLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (index < available.lastIndex) {
                        TextButton(onClick = onFinish) { Text(stringResource(R.string.tour_skip)) }
                        Spacer(Modifier.width(8.dp))
                    } else if (index > 0) {
                        TextButton(onClick = { index-- }) { Text(stringResource(R.string.quick_back)) }
                        Spacer(Modifier.width(8.dp))
                    }
                    Button(onClick = {
                        if (index < available.lastIndex) index++ else onFinish()
                    }) {
                        Text(
                            stringResource(
                                if (index < available.lastIndex) R.string.quick_next else R.string.tour_done
                            )
                        )
                    }
                }
            }
        }
    }
}

/** A curved arrow from the tip card's edge to the highlighted target, with a head at the target. */
private fun DrawScope.drawPointer(
    target: Rect,
    cardEdgeY: Float,
    screenWidth: Float,
    color: Color
) {
    val pointsDown = cardEdgeY < target.top
    val tipX = target.center.x.coerceIn(screenWidth * 0.2f, screenWidth * 0.8f)
    val tip = Offset(tipX, if (pointsDown) target.top - 4.dp.toPx() else target.bottom + 4.dp.toPx())
    val start = Offset(screenWidth / 2f, cardEdgeY + if (pointsDown) -4.dp.toPx() else 4.dp.toPx())
    if (kotlin.math.abs(tip.y - start.y) < 12.dp.toPx()) return
    val control = Offset((start.x + tip.x) / 2f + 24.dp.toPx(), (start.y + tip.y) / 2f)
    val stroke = Stroke(width = 3.dp.toPx())
    drawPath(
        Path().apply {
            moveTo(start.x, start.y)
            quadraticBezierTo(control.x, control.y, tip.x, tip.y)
        },
        color = color,
        style = stroke
    )
    // Head: two short strokes angled back along the curve's final direction.
    val dir = (tip - control).let { it / it.getDistance().coerceAtLeast(1f) }
    val head = 12.dp.toPx()
    val left = Offset(-dir.y, dir.x)
    drawPath(
        Path().apply {
            moveTo(tip.x - dir.x * head + left.x * head * 0.6f, tip.y - dir.y * head + left.y * head * 0.6f)
            lineTo(tip.x, tip.y)
            lineTo(tip.x - dir.x * head - left.x * head * 0.6f, tip.y - dir.y * head - left.y * head * 0.6f)
        },
        color = color,
        style = stroke
    )
}
