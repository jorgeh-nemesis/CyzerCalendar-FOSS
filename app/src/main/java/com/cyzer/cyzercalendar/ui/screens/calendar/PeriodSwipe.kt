package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalPointerSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Drives the horizontal period navigation animation shared by the month, week, day and monthly
 * overview surfaces, plus the prev/next buttons.
 *
 * The content follows the finger while dragging. On release it either commits (slides out in the
 * swipe direction, changes the period, then eases in from the opposite side) or springs back.
 * Animation timing respects the system animator duration scale, so "remove animations" turns the
 * slide into an instant change.
 */
@Stable
class PeriodSwipeState(private val scope: CoroutineScope) {

    /** Current horizontal translation of the swiped content, in pixels. */
    var offsetX by mutableFloatStateOf(0f)
        private set

    /** +1 when moving forward (next period), -1 when moving back. Also drives the label slide. */
    var direction by mutableIntStateOf(1)
        private set

    internal var widthPx by mutableIntStateOf(0)

    /** Identity of the content currently shown; a change signals that the new period is ready. */
    internal var periodKey by mutableStateOf<Any?>(null)

    private var job: Job? = null
    private var pendingAction: (() -> Unit)? = null

    internal val contentAlpha: Float
        get() = 1f - FadeAmount * min(1f, abs(offsetX) / max(widthPx, 1).toFloat())

    internal fun dragBy(delta: Float) {
        // A new touch can take over mid-animation: stop the slide and flush any pending
        // period change so fast, consecutive swipes never get dropped or fight each other.
        job?.cancel()
        pendingAction?.let { pending ->
            pendingAction = null
            pending()
        }
        val w = max(widthPx, 1).toFloat()
        offsetX = (offsetX + delta).coerceIn(-w, w)
    }

    /** Resolves a finished drag into a commit or a spring back. */
    internal fun release(
        velocityX: Float,
        flingVelocityPx: Float,
        onPrevious: () -> Unit,
        onNext: () -> Unit,
    ) {
        val w = max(widthPx, 1).toFloat()
        val x = offsetX
        // A decisive fling wins on velocity alone (even if it interrupts an incoming
        // slide); otherwise the drag has to travel a short share of the width.
        val direction = when {
            abs(velocityX) >= flingVelocityPx -> if (velocityX < 0f) 1 else -1
            abs(x) >= w * CommitFraction -> if (x < 0f) 1 else -1
            else -> 0
        }
        when (direction) {
            1 -> navigate(1, velocityX, onNext)
            -1 -> navigate(-1, velocityX, onPrevious)
            else -> snapBack(velocityX)
        }
    }

    internal fun snapBack(velocityX: Float = 0f) {
        job?.cancel()
        job = scope.launch {
            animate(
                initialValue = offsetX,
                targetValue = 0f,
                initialVelocity = velocityX,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 2500f),
            ) { value, _ -> offsetX = value }
        }
    }

    /**
     * Slides the current content out toward [direction], runs [action] (which changes the period),
     * waits for the new content to be ready, then eases the new content in from the other side.
     */
    fun navigate(direction: Int, velocityX: Float = 0f, action: () -> Unit) {
        // A rapid second tap must not lose the first navigation: flush it, then start over.
        job?.cancel()
        pendingAction?.let { pending ->
            pendingAction = null
            pending()
        }
        this.direction = direction
        pendingAction = action
        job = scope.launch {
            val w = max(widthPx, 1).toFloat()
            val startKey = periodKey
            val target = -direction * w
            val remaining = abs(target - offsetX) / w
            animate(
                initialValue = offsetX,
                targetValue = target,
                initialVelocity = velocityX,
                animationSpec = tween(
                    durationMillis = (ExitMinMillis + ExitExtraMillis * remaining).toInt(),
                    easing = FastOutLinearInEasing,
                ),
            ) { value, _ -> offsetX = value }

            pendingAction = null
            action()

            // The month grid is built off the main thread; don't slide stale content back in.
            withTimeoutOrNull(ReadyTimeoutMillis) { snapshotFlow { periodKey }.first { it != startKey } }

            offsetX = direction * w * EntryFraction
            animate(
                initialValue = offsetX,
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 2500f),
            ) { value, _ -> offsetX = value }
        }
    }
}

@Composable
fun rememberPeriodSwipeState(): PeriodSwipeState {
    val scope = rememberCoroutineScope()
    return remember(scope) { PeriodSwipeState(scope) }
}

/**
 * Wraps calendar content so it follows horizontal drags and animates between periods.
 *
 * [periodKey] must change when the period's content has been produced (for the month grid, the
 * grid model itself; for week/day, the focused date). The gesture detector waits for horizontal
 * touch slop and cancels when a child consumes the gesture (vertical scrolling, week event
 * drag/resize, text selection).
 */
@Composable
fun PeriodSwipeContainer(
    state: PeriodSwipeState,
    periodKey: Any?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    SideEffect { state.periodKey = periodKey }
    Box(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { state.widthPx = it.width }
            .periodSwipeGesture(state, enabled, onPrevious, onNext)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = state.offsetX
                    alpha = state.contentAlpha
                }
        ) {
            content()
        }
    }
}

private fun Modifier.periodSwipeGesture(
    state: PeriodSwipeState,
    enabled: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier {
    if (!enabled) return this
    return composed {
        val currentOnPrevious by rememberUpdatedState(onPrevious)
        val currentOnNext by rememberUpdatedState(onNext)
        val flingVelocityPx = with(LocalDensity.current) { FlingVelocity.toPx() }

        pointerInput(state) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // Touches are accepted even while a slide is still settling: dragBy takes
                // over from the current offset so fast swipes can chain period after period.
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                val drag = awaitHorizontalPointerSlopOrCancellation(down.id, down.type) { change, overSlop ->
                    change.consume()
                    state.dragBy(overSlop)
                    tracker.addPosition(change.uptimeMillis, change.position)
                }
                if (drag != null) {
                    val completed = horizontalDrag(drag.id) { change ->
                        state.dragBy(change.positionChange().x)
                        tracker.addPosition(change.uptimeMillis, change.position)
                        change.consume()
                    }
                    if (completed) {
                        state.release(
                            velocityX = tracker.calculateVelocity().x,
                            flingVelocityPx = flingVelocityPx,
                            onPrevious = { currentOnPrevious() },
                            onNext = { currentOnNext() },
                        )
                    } else {
                        state.snapBack()
                    }
                }
            }
        }
    }
}

/** Share of the surface width that commits a navigation on release. */
private const val CommitFraction = 0.18f

/** How far the incoming content starts from the edge, as a share of the width. */
private const val EntryFraction = 0.22f

/** How much the content fades while fully slid out. */
private const val FadeAmount = 0.75f

private const val ExitMinMillis = 40f
private const val ExitExtraMillis = 45f
private const val ReadyTimeoutMillis = 250L

private val FlingVelocity = 450.dp
