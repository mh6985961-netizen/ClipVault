package com.example.ui.theme

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.motion.SpringTokens
import com.example.ui.design.LocalReducedMotion
import com.example.ui.design.fluidTactilePress
import com.example.ui.motion.SpringTransitions
import com.example.ui.motion.dpSpec
import com.example.ui.motion.floatSpec
import com.example.ui.motion.intOffsetSpec
import kotlin.coroutines.cancellation.CancellationException
import com.example.ui.motion.intSizeSpec
import com.example.ui.motion.toComposeSpring

/**
 * Calibrated Apple-grade Fluid Spring & Material 3 Expressive motion primitives.
 * Backed by ClipVault's custom SpringPhysicsSolver & SpringTokens so every transform,
 * size morph, opacity transition, and color fade is physically simulated and interruptible
 * with zero standard linear/tween transitions.
 */
object ExpressiveMotion {
    fun <T> spatialSpring() = SpringTokens.Bouncy.toComposeSpring<T>()

    fun <T> crispSpatialSpring() = SpringTokens.Snappy.toComposeSpring<T>()

    fun <T> smoothSpring() = SpringTokens.Smooth.toComposeSpring<T>()

    fun <T> effectsSpring() = SpringTokens.AlphaGlide.toComposeSpring<T>()

    fun intOffsetSpring() = SpringTokens.Smooth.intOffsetSpec()

    fun intSizeSpring() = SpringTokens.Smooth.intSizeSpec()

    fun <S> expressiveTabTransition(
        reducedMotion: Boolean = false,
    ): AnimatedContentTransitionScope<S>.() -> ContentTransform =
        SpringTransitions.contentSwap(reducedMotion = reducedMotion)
}

/**
 * Interruptible Apple-grade tactile press compression + fingertip specular touch glow.
 */
fun Modifier.expressivePressScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.972f,
    enableTilt: Boolean = false,
): Modifier = fluidTactilePress(
    enabled = enabled,
    pressedScale = pressedScale,
    enableTilt = enableTilt,
)

/**
 * Animated tonal shimmer brush for Material 3 loading skeletons.
 * Automatically honors [LocalReducedMotion] by returning a calm static gradient without an infinite transition.
 */
@Composable
fun rememberExpressiveShimmerBrush(): Brush {
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerLowest
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) {
        return Brush.linearGradient(
            colors = listOf(base, highlight, base),
            start = Offset(0f, 0f),
            end = Offset(320f, 180f),
        )
    }
    val transition = rememberInfiniteTransition(label = "expressive_shimmer")
    val translate by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_offset",
    )
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(translate, 0f),
        end = Offset(translate + 320f, 180f),
    )
}

fun HapticFeedback.performExpressiveTick() {
    performHapticFeedback(HapticFeedbackType.TextHandleMove)
}

fun HapticFeedback.performExpressiveConfirm() {
    performHapticFeedback(HapticFeedbackType.LongPress)
}

/**
 * Calibrated spring list insertion, removal, and reordering modifier for `LazyColumn` items.
 */
fun Modifier.expressiveAnimateItem(
    scope: LazyItemScope,
    reducedMotion: Boolean,
): Modifier = if (reducedMotion) {
    this
} else {
    with(scope) {
        this@expressiveAnimateItem.animateItem(
            fadeInSpec = SpringTokens.AlphaGlide.floatSpec(),
            placementSpec = SpringTokens.Smooth.intOffsetSpec(),
            fadeOutSpec = SpringTokens.Snappy.floatSpec(),
        )
    }
}

/**
 * M3 Expressive press corner-morphing fallback for Compose BOM 2024.09.00:
 * tightens pill corners toward a squircle on press with a snappy spring and honors [LocalReducedMotion].
 */
@Composable
fun rememberExpressivePressShape(
    interactionSource: InteractionSource,
    restRadius: Dp = 28.dp,
    pressedRadius: Dp = 12.dp,
): Shape {
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val cornerRadius by animateDpAsState(
        targetValue = if (pressed && !reducedMotion) pressedRadius else restRadius,
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.dpSpec() else SpringTokens.Snappy.dpSpec(),
        label = "expressive_press_corner",
    )
    return RoundedCornerShape(cornerRadius)
}

/**
 * Predictive-back gesture modifier for full-screen overlays and sheets.
 * Scales and translates smoothly in the Draw phase (`graphicsLayer`) without recomposing,
 * springs back on cancellation, and respects [LocalReducedMotion].
 */
@Composable
fun rememberPredictiveBackModifier(
    enabled: Boolean,
    onBack: () -> Unit,
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    val latestOnBack by rememberUpdatedState(onBack)
    val progressAnim = remember { Animatable(0f) }
    var swipeDirection by remember { mutableFloatStateOf(1f) }

    PredictiveBackHandler(enabled = enabled) { backEvents ->
        try {
            backEvents.collect { event ->
                swipeDirection = if (event.swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
                if (!reducedMotion) {
                    progressAnim.snapTo(event.progress.coerceIn(0f, 1f))
                }
            }
            progressAnim.snapTo(0f)
            latestOnBack()
        } catch (ce: CancellationException) {
            if (!reducedMotion) {
                progressAnim.animateTo(0f, SpringTokens.Snappy.floatSpec())
            } else {
                progressAnim.snapTo(0f)
            }
            throw ce
        }
    }

    return Modifier.graphicsLayer {
        val p = progressAnim.value.coerceIn(0f, 1f)
        if (p > 0f && !reducedMotion) {
            val s = 1f - (0.08f * p)
            scaleX = s
            scaleY = s
            translationX = swipeDirection * p * 18.dp.toPx()
            alpha = 1f - (0.14f * p)
        }
    }
}
