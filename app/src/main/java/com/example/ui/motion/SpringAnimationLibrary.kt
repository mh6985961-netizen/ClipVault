package com.example.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.motion.FluidPhysicsEngine
import com.example.domain.motion.Spring2DSolver
import com.example.domain.motion.SpringAnimatorState
import com.example.domain.motion.SpringConfig
import com.example.domain.motion.SpringPhysicsSolver
import com.example.domain.motion.SpringTokens
import com.example.ui.design.LocalReducedMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// =================================================================================================
// 1. SPRING CONFIG -> JETPACK COMPOSE SpringSpec BRIDGE (ZERO LINEAR / TWEEN FALLBACKS)
// =================================================================================================

/**
 * Converts a [SpringConfig] into an exact Jetpack Compose [SpringSpec], honoring
 * mass-normalized stiffness (`k / m`) and exact damping ratio (`zeta`).
 */
fun <T> SpringConfig.toComposeSpring(visibilityThreshold: T? = null): SpringSpec<T> {
    val effectiveStiffness = stiffness / mass
    return spring(
        dampingRatio = dampingRatio,
        stiffness = effectiveStiffness,
        visibilityThreshold = visibilityThreshold,
    )
}

fun SpringConfig.floatSpec(visibilityThreshold: Float = 0.001f): SpringSpec<Float> =
    toComposeSpring(visibilityThreshold)

fun SpringConfig.alphaSpec(): SpringSpec<Float> =
    toComposeSpring(visibilityThreshold = 0.005f)

fun SpringConfig.dpSpec(): SpringSpec<Dp> =
    toComposeSpring(visibilityThreshold = 0.5.dp)

fun SpringConfig.intOffsetSpec(): SpringSpec<IntOffset> =
    toComposeSpring(visibilityThreshold = IntOffset(1, 1))

fun SpringConfig.intSizeSpec(): SpringSpec<IntSize> =
    toComposeSpring(visibilityThreshold = IntSize(1, 1))

fun SpringConfig.colorSpec(): SpringSpec<Color> =
    toComposeSpring()

// =================================================================================================
// 2. SEMANTIC ZERO-TWEEN SPRING TRANSITIONS FACTORY
// =================================================================================================

/**
 * Unified Spring-Based Transition Library replacing standard linear / duration-based `tween()`
 * transitions across all screens, overlays, sheets, chips, and inline panels.
 *
 * Every EnterTransition, ExitTransition, and ContentTransform is driven exclusively by
 * physical damped harmonic oscillators (including alpha fades via critically damped springs)
 * so mid-flight interruptions remain 100% continuous and velocity-preserving.
 */
object SpringTransitions {

    /** Critically damped spring fade-in (replaces linear/tween fadeIn). */
    fun springFadeIn(
        reducedMotion: Boolean = false,
        config: SpringConfig = SpringTokens.AlphaGlide,
    ): EnterTransition {
        val spec = (if (reducedMotion) SpringTokens.ReducedMotion else config).alphaSpec()
        return fadeIn(animationSpec = spec)
    }

    /** Critically damped spring fade-out (replaces linear/tween fadeOut). */
    fun springFadeOut(
        reducedMotion: Boolean = false,
        config: SpringConfig = SpringTokens.Snappy,
    ): ExitTransition {
        val spec = (if (reducedMotion) SpringTokens.ReducedMotion else config).alphaSpec()
        return fadeOut(animationSpec = spec)
    }

    /** Backdrop scrim enter/exit driven by fast critically damped spring curves. */
    fun scrimEnter(reducedMotion: Boolean = false): EnterTransition =
        springFadeIn(reducedMotion = reducedMotion, config = SpringTokens.AlphaGlide)

    fun scrimExit(reducedMotion: Boolean = false): ExitTransition =
        springFadeOut(reducedMotion = reducedMotion, config = SpringTokens.Snappy)

    /** Modal overlay / Focus Reader / Spotlight floating sheet presentation. */
    fun modalEnter(
        reducedMotion: Boolean = false,
        initialScale: Float = 0.93f,
        verticalSlideFraction: Float = 0.045f,
        config: SpringConfig = SpringTokens.DialogPop,
    ): EnterTransition {
        if (reducedMotion) {
            return springFadeIn(reducedMotion = true)
        }
        return springFadeIn(config = SpringTokens.AlphaGlide) +
            scaleIn(
                initialScale = initialScale,
                animationSpec = config.floatSpec(),
            ) +
            slideInVertically(
                animationSpec = config.intOffsetSpec(),
            ) { fullHeight -> -(fullHeight * verticalSlideFraction).roundToInt() }
    }

    fun modalExit(
        reducedMotion: Boolean = false,
        targetScale: Float = 0.955f,
        verticalSlideFraction: Float = 0.03f,
        config: SpringConfig = SpringTokens.Snappy,
    ): ExitTransition {
        if (reducedMotion) {
            return springFadeOut(reducedMotion = true)
        }
        return springFadeOut(config = config) +
            scaleOut(
                targetScale = targetScale,
                animationSpec = config.floatSpec(),
            ) +
            slideOutVertically(
                animationSpec = config.intOffsetSpec(),
            ) { fullHeight -> -(fullHeight * verticalSlideFraction).roundToInt() }
    }

    /** Top-anchored Apple Dynamic Island toast elastic entry/exit. */
    fun dynamicIslandEnter(reducedMotion: Boolean = false): EnterTransition {
        if (reducedMotion) return springFadeIn(reducedMotion = true)
        return slideInVertically(
            animationSpec = SpringTokens.Bouncy.intOffsetSpec(),
        ) { -it - 34 } +
            scaleIn(
                initialScale = 0.72f,
                animationSpec = SpringTokens.Bouncy.floatSpec(),
            ) +
            springFadeIn(config = SpringTokens.AlphaGlide)
    }

    fun dynamicIslandExit(reducedMotion: Boolean = false): ExitTransition {
        if (reducedMotion) return springFadeOut(reducedMotion = true)
        return slideOutVertically(
            animationSpec = SpringTokens.Snappy.intOffsetSpec(),
        ) { -it - 26 } +
            scaleOut(
                targetScale = 0.80f,
                animationSpec = SpringTokens.Snappy.floatSpec(),
            ) +
            springFadeOut(config = SpringTokens.Snappy)
    }

    /** Collapsible inline bars, Find-in-Clip search bar, and multi-select action panels. */
    fun collapsibleEnter(
        reducedMotion: Boolean = false,
        expandFrom: Alignment.Vertical = Alignment.Top,
    ): EnterTransition {
        if (reducedMotion) return springFadeIn(reducedMotion = true)
        return expandVertically(
            animationSpec = SpringTokens.Smooth.intSizeSpec(),
            expandFrom = expandFrom,
        ) + springFadeIn(config = SpringTokens.AlphaGlide)
    }

    fun collapsibleExit(
        reducedMotion: Boolean = false,
        shrinkTowards: Alignment.Vertical = Alignment.Top,
    ): ExitTransition {
        if (reducedMotion) return springFadeOut(reducedMotion = true)
        return shrinkVertically(
            animationSpec = SpringTokens.Snappy.intSizeSpec(),
            shrinkTowards = shrinkTowards,
        ) + springFadeOut(config = SpringTokens.Snappy)
    }

    /** Inline horizontal indicator reveal (e.g., multi-select checkboxes on cards). */
    fun inlineRevealEnter(reducedMotion: Boolean = false): EnterTransition {
        if (reducedMotion) return springFadeIn(reducedMotion = true)
        return scaleIn(
            initialScale = 0.76f,
            animationSpec = SpringTokens.Bouncy.floatSpec(),
        ) + springFadeIn(config = SpringTokens.AlphaGlide)
    }

    fun inlineRevealExit(reducedMotion: Boolean = false): ExitTransition {
        if (reducedMotion) return springFadeOut(reducedMotion = true)
        return scaleOut(
            targetScale = 0.76f,
            animationSpec = SpringTokens.Snappy.floatSpec(),
        ) + springFadeOut(config = SpringTokens.Snappy)
    }

    /**
     * Spatial horizontal parallax + depth-scale screen transition with zero linear tweens.
     * Forward moves glide right-to-left; backward moves reverse cleanly with critical damping.
     */
    fun <S> directionalScreen(
        indexOf: (S) -> Int,
        reducedMotion: Boolean = false,
        slideFraction: Float = 0.048f,
    ): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        if (reducedMotion) {
            springFadeIn(reducedMotion = true) togetherWith springFadeOut(reducedMotion = true)
        } else {
            val direction = FluidPhysicsEngine.navigationDirection(
                fromIndex = indexOf(initialState),
                toIndex = indexOf(targetState),
            )
            val enter = springFadeIn(config = SpringTokens.AlphaGlide) +
                scaleIn(
                    initialScale = 0.982f,
                    animationSpec = SpringTokens.Smooth.floatSpec(),
                ) +
                slideInHorizontally(animationSpec = SpringTokens.Smooth.intOffsetSpec()) { fullWidth ->
                    (fullWidth * slideFraction * direction).roundToInt()
                }
            val exit = springFadeOut(config = SpringTokens.Snappy) +
                scaleOut(
                    targetScale = 0.99f,
                    animationSpec = SpringTokens.Smooth.floatSpec(),
                ) +
                slideOutHorizontally(animationSpec = SpringTokens.Smooth.intOffsetSpec()) { fullWidth ->
                    (-fullWidth * (slideFraction * 0.62f) * direction).roundToInt()
                }
            enter togetherWith exit
        }
    }

    /**
     * Crisp spring content-swap transition for tabs, studio views, empty-vs-list states,
     * and mode switches (replaces default AnimatedContent linear/tween fade + scale).
     */
    fun <S> contentSwap(
        reducedMotion: Boolean = false,
        config: SpringConfig = SpringTokens.Smooth,
        initialScale: Float = 0.968f,
    ): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        if (reducedMotion) {
            springFadeIn(reducedMotion = true) togetherWith springFadeOut(reducedMotion = true)
        } else {
            val enter = springFadeIn(config = SpringTokens.AlphaGlide) +
                scaleIn(
                    initialScale = initialScale,
                    animationSpec = config.floatSpec(),
                )
            val exit = springFadeOut(config = SpringTokens.Snappy) +
                scaleOut(
                    targetScale = 0.985f,
                    animationSpec = SpringTokens.Snappy.floatSpec(),
                )
            enter togetherWith exit
        }
    }

    /** Tactile chip / pill / icon state swap with subtle elastic scale. */
    fun <S> chipSwap(
        reducedMotion: Boolean = false,
    ): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        if (reducedMotion) {
            springFadeIn(reducedMotion = true) togetherWith springFadeOut(reducedMotion = true)
        } else {
            (springFadeIn(config = SpringTokens.AlphaGlide) +
                scaleIn(
                    initialScale = 0.92f,
                    animationSpec = SpringTokens.Snappy.floatSpec(),
                ))
                .togetherWith(
                    springFadeOut(config = SpringTokens.Snappy) +
                        scaleOut(
                            targetScale = 0.94f,
                            animationSpec = SpringTokens.Snappy.floatSpec(),
                        ),
                )
        }
    }

    /** Rolling odometer digit transition with zero linear alpha fades. */
    fun <S> odometerDigit(
        isIncreasing: Boolean,
        reducedMotion: Boolean = false,
    ): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
        if (reducedMotion) {
            springFadeIn(reducedMotion = true) togetherWith springFadeOut(reducedMotion = true)
        } else {
            val dir = if (isIncreasing) 1 else -1
            val enter = slideInVertically(animationSpec = SpringTokens.Snappy.intOffsetSpec()) { h ->
                (h * 0.72f * dir).roundToInt()
            } + springFadeIn(config = SpringTokens.AlphaGlide)
            val exit = slideOutVertically(animationSpec = SpringTokens.Snappy.intOffsetSpec()) { h ->
                (-h * 0.72f * dir).roundToInt()
            } + springFadeOut(config = SpringTokens.Snappy)
            enter togetherWith exit
        }
    }
}

// =================================================================================================
// 3. DROP-IN SEMANTIC SPRING COMPOSABLES
// =================================================================================================

/**
 * Drop-in replacement for Compose [AnimatedVisibility] that enforces calibrated spring physics
 * and automatically respects [LocalReducedMotion].
 */
@Composable
fun SpringAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition? = null,
    exit: ExitTransition? = null,
    label: String = "spring_animated_visibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter ?: SpringTransitions.collapsibleEnter(reducedMotion),
        exit = exit ?: SpringTransitions.collapsibleExit(reducedMotion),
        label = label,
        content = content,
    )
}

/**
 * Drop-in replacement for Compose [AnimatedContent] that replaces default linear/tween
 * crossfades with calibrated physical spring transitions and respects [LocalReducedMotion].
 */
@Composable
fun <S> SpringAnimatedContent(
    targetState: S,
    modifier: Modifier = Modifier,
    transitionSpec: (AnimatedContentTransitionScope<S>.() -> ContentTransform)? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    label: String = "spring_animated_content",
    contentKey: (targetState: S) -> Any? = { it },
    content: @Composable AnimatedContentScope.(targetState: S) -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val resolvedSpec = transitionSpec ?: SpringTransitions.contentSwap(reducedMotion = reducedMotion)
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = resolvedSpec,
        contentAlignment = contentAlignment,
        label = label,
        contentKey = contentKey,
        content = content,
    )
}

// =================================================================================================
// 4. REAL-TIME FRAME-CLOCK CUSTOM PHYSICS CONTROLLERS (1D & 2D ANALYTICAL SOLVER)
// =================================================================================================

/**
 * Real-time Compose controller backed directly by our closed-form [SpringAnimatorState].
 * Supports true mid-flight retargeting with continuous velocity preservation and tactile impulses.
 */
@Stable
class PhysicsSpringController(
    initialValue: Float,
    config: SpringConfig,
) {
    internal val solver = SpringAnimatorState(initialValue = initialValue, config = config)

    var value by mutableFloatStateOf(initialValue)
        private set

    var velocity by mutableFloatStateOf(0f)
        private set

    var isSettled by mutableStateOf(true)
        private set

    internal var activationNonce by mutableIntStateOf(0)
        private set

    val target: Float get() = solver.target

    fun snapTo(newValue: Float) {
        solver.snapTo(newValue)
        value = solver.value
        velocity = 0f
        isSettled = true
    }

    fun updateConfig(newConfig: SpringConfig) {
        solver.updateConfig(newConfig)
        if (!solver.isSettled) {
            isSettled = false
            activationNonce++
        }
    }

    fun animateTo(
        targetValue: Float,
        initialVelocity: Float? = null,
        config: SpringConfig = solver.config,
    ) {
        solver.retarget(
            newTarget = targetValue,
            injectedVelocity = initialVelocity,
            newConfig = config,
        )
        value = solver.value
        velocity = solver.velocity
        isSettled = solver.isSettled
        if (!isSettled) {
            activationNonce++
        }
    }

    fun impulse(deltaVelocity: Float) {
        solver.impulse(deltaVelocity)
        velocity = solver.velocity
        isSettled = false
        activationNonce++
    }

    internal fun step(deltaSeconds: Float) {
        val sample = solver.advanceBy(deltaSeconds)
        value = sample.position
        velocity = sample.velocity
        isSettled = sample.isSettled
    }
}

/**
 * Remembers a frame-synchronized 1D analytical spring physics controller.
 * Automatically idles with zero frame callbacks once the spring settles.
 */
@Composable
fun rememberPhysicsSpring(
    initialValue: Float = 0f,
    config: SpringConfig = SpringTokens.Smooth,
): PhysicsSpringController {
    val reducedMotion = LocalReducedMotion.current
    val effectiveConfig = if (reducedMotion) SpringTokens.ReducedMotion else config
    val controller = remember { PhysicsSpringController(initialValue, effectiveConfig) }

    LaunchedEffect(effectiveConfig) {
        controller.updateConfig(effectiveConfig)
    }

    LaunchedEffect(controller.activationNonce) {
        if (controller.isSettled) return@LaunchedEffect
        var lastNanos = 0L
        while (isActive && !controller.isSettled) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat()
                    controller.step(dt)
                }
                lastNanos = frameNanos
            }
        }
    }

    return controller
}

/**
 * Real-time 2D coupled spring controller backed directly by [Spring2DSolver].
 * Ideal for interactive magnetic badges, draggable pucks, and fling-with-velocity handoff.
 */
@Stable
class PhysicsSpring2DController(
    initialOffset: Offset,
    config: SpringConfig,
) {
    internal val solver = Spring2DSolver(
        initialX = initialOffset.x,
        initialY = initialOffset.y,
        config = config,
    )

    var offset by mutableStateOf(initialOffset)
        private set

    var velocity by mutableStateOf(Offset.Zero)
        private set

    var kineticIntensity by mutableFloatStateOf(0f)
        private set

    var isSettled by mutableStateOf(true)
        private set

    internal var activationNonce by mutableIntStateOf(0)
        private set

    fun snapTo(newOffset: Offset) {
        solver.snapTo(newOffset.x, newOffset.y)
        offset = newOffset
        velocity = Offset.Zero
        kineticIntensity = 0f
        isSettled = true
    }

    fun updateConfig(newConfig: SpringConfig) {
        solver.updateConfig(newConfig)
        if (!solver.isSettled) {
            isSettled = false
            activationNonce++
        }
    }

    fun animateTo(
        target: Offset,
        initialVelocity: Offset? = null,
        config: SpringConfig = SpringTokens.Bouncy,
    ) {
        solver.retarget(
            targetX = target.x,
            targetY = target.y,
            velocityX = initialVelocity?.x,
            velocityY = initialVelocity?.y,
            config = config,
        )
        offset = Offset(solver.x, solver.y)
        velocity = Offset(solver.velocityX, solver.velocityY)
        kineticIntensity = solver.kineticIntensity()
        isSettled = solver.isSettled
        if (!isSettled) {
            activationNonce++
        }
    }

    fun impulse(deltaVelocity: Offset) {
        solver.impulse(deltaVelocity.x, deltaVelocity.y)
        velocity = Offset(solver.velocityX, solver.velocityY)
        kineticIntensity = solver.kineticIntensity()
        isSettled = false
        activationNonce++
    }

    internal fun step(deltaSeconds: Float) {
        val settled = solver.advanceBy(deltaSeconds)
        offset = Offset(solver.x, solver.y)
        velocity = Offset(solver.velocityX, solver.velocityY)
        kineticIntensity = solver.kineticIntensity()
        isSettled = settled
    }
}

/**
 * Remembers a frame-synchronized 2D analytical spring physics controller.
 */
@Composable
fun rememberPhysicsSpring2D(
    initialOffset: Offset = Offset.Zero,
    config: SpringConfig = SpringTokens.Bouncy,
): PhysicsSpring2DController {
    val reducedMotion = LocalReducedMotion.current
    val effectiveConfig = if (reducedMotion) SpringTokens.ReducedMotion else config
    val controller = remember { PhysicsSpring2DController(initialOffset, effectiveConfig) }

    LaunchedEffect(effectiveConfig) {
        controller.updateConfig(effectiveConfig)
    }

    LaunchedEffect(controller.activationNonce) {
        if (controller.isSettled) return@LaunchedEffect
        var lastNanos = 0L
        while (isActive && !controller.isSettled) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat()
                    controller.step(dt)
                }
                lastNanos = frameNanos
            }
        }
    }

    return controller
}

// =================================================================================================
// 5. INTERACTIVE PHYSICS MODIFIERS (MAGNETIC PULL & CASCADE ENTRANCE)
// =================================================================================================

/**
 * Tactile 2D magnetic pull-and-snap modifier powered by [Spring2DSolver] + Apple's logarithmic
 * rubber-band curve. Dragging gently pulls the element with organic resistance, and releasing
 * hands off exact pointer velocity into the analytical spring solver for a silky bounce-back.
 */
fun Modifier.springMagneticPull(
    enabled: Boolean = true,
    maxDisplacementPx: Float = 96f,
    config: SpringConfig = SpringTokens.Bouncy,
    onReleaseVelocity: ((Offset) -> Unit)? = null,
): Modifier = this then SpringMagneticPullElement(
    enabled = enabled,
    maxDisplacementPx = maxDisplacementPx,
    config = config,
    onReleaseVelocity = onReleaseVelocity,
)

private data class SpringMagneticPullElement(
    val enabled: Boolean,
    val maxDisplacementPx: Float,
    val config: SpringConfig,
    val onReleaseVelocity: ((Offset) -> Unit)?,
) : ModifierNodeElement<SpringMagneticPullNode>() {
    override fun create(): SpringMagneticPullNode = SpringMagneticPullNode(
        enabled = enabled,
        maxDisplacementPx = maxDisplacementPx,
        config = config,
        onReleaseVelocity = onReleaseVelocity,
    )

    override fun update(node: SpringMagneticPullNode) {
        node.updateParams(enabled, maxDisplacementPx, config, onReleaseVelocity)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "springMagneticPull"
        properties["enabled"] = enabled
        properties["maxDisplacementPx"] = maxDisplacementPx
    }
}

private class SpringMagneticPullNode(
    var enabled: Boolean,
    var maxDisplacementPx: Float,
    var config: SpringConfig,
    var onReleaseVelocity: ((Offset) -> Unit)?,
) : DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode {

    private val controller = PhysicsSpring2DController(Offset.Zero, config)
    private var rawDrag = Offset.Zero
    private var stepJob: Job? = null

    private fun startSpringLoopIfNeeded() {
        if (controller.isSettled) return
        if (stepJob?.isActive == true) return
        stepJob = coroutineScope.launch {
            var lastNanos = 0L
            while (isActive && !controller.isSettled) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat()
                        controller.step(dt)
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    @Suppress("unused")
    private val pointerInputNode = delegate(
        SuspendingPointerInputModifierNode {
            val velocityTracker = VelocityTracker()
            detectDragGestures(
                onDragStart = {
                    if (!enabled || currentValueOf(LocalReducedMotion)) return@detectDragGestures
                    stepJob?.cancel()
                    velocityTracker.resetTracking()
                    rawDrag = controller.offset
                },
                onDrag = { change, dragAmount ->
                    if (!enabled || currentValueOf(LocalReducedMotion)) return@detectDragGestures
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    rawDrag = Offset(rawDrag.x + dragAmount.x, rawDrag.y + dragAmount.y)
                    val dampedX = FluidPhysicsEngine.rubberBandOffset(rawDrag.x, maxDisplacementPx)
                    val dampedY = FluidPhysicsEngine.rubberBandOffset(rawDrag.y, maxDisplacementPx)
                    controller.snapTo(Offset(dampedX, dampedY))
                },
                onDragEnd = {
                    if (!enabled || currentValueOf(LocalReducedMotion)) {
                        controller.snapTo(Offset.Zero)
                        return@detectDragGestures
                    }
                    val vel = velocityTracker.calculateVelocity()
                    val handoff = Offset(
                        x = vel.x.coerceIn(-2400f, 2400f),
                        y = vel.y.coerceIn(-2400f, 2400f),
                    )
                    onReleaseVelocity?.invoke(handoff)
                    controller.animateTo(
                        target = Offset.Zero,
                        initialVelocity = handoff,
                        config = config,
                    )
                    startSpringLoopIfNeeded()
                },
                onDragCancel = {
                    if (!enabled || currentValueOf(LocalReducedMotion)) {
                        controller.snapTo(Offset.Zero)
                    } else {
                        controller.animateTo(target = Offset.Zero, config = config)
                        startSpringLoopIfNeeded()
                    }
                },
            )
        },
    )

    fun updateParams(
        enabled: Boolean,
        maxDisplacementPx: Float,
        config: SpringConfig,
        onReleaseVelocity: ((Offset) -> Unit)?,
    ) {
        this.enabled = enabled
        this.maxDisplacementPx = maxDisplacementPx
        this.config = config
        this.onReleaseVelocity = onReleaseVelocity
        if (isAttached) {
            val effectiveConfig = if (currentValueOf(LocalReducedMotion)) SpringTokens.ReducedMotion else config
            controller.updateConfig(effectiveConfig)
            if (!enabled) {
                stepJob?.cancel()
                controller.snapTo(Offset.Zero)
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val off = controller.offset
                translationX = off.x
                translationY = off.y
            }
        }
    }
}

/**
 * Physically-paced staggered entrance modifier driven by our analytical 1D spring controller.
 * Replaces linear fade/slide entrance animations with natural frequency-scaled cascades.
 */
fun Modifier.springStaggeredEntrance(
    index: Int,
    visible: Boolean = true,
    config: SpringConfig = SpringTokens.Smooth,
    initialOffsetYDp: Dp = 18.dp,
    initialScale: Float = 0.965f,
): Modifier = this then SpringStaggeredEntranceElement(
    index = index,
    visible = visible,
    config = config,
    initialOffsetYDp = initialOffsetYDp,
    initialScale = initialScale,
)

private data class SpringStaggeredEntranceElement(
    val index: Int,
    val visible: Boolean,
    val config: SpringConfig,
    val initialOffsetYDp: Dp,
    val initialScale: Float,
) : ModifierNodeElement<SpringStaggeredEntranceNode>() {
    override fun create(): SpringStaggeredEntranceNode = SpringStaggeredEntranceNode(
        index = index,
        visible = visible,
        config = config,
        initialOffsetYDp = initialOffsetYDp,
        initialScale = initialScale,
    )

    override fun update(node: SpringStaggeredEntranceNode) {
        node.updateParams(index, visible, config, initialOffsetYDp, initialScale)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "springStaggeredEntrance"
        properties["index"] = index
        properties["visible"] = visible
    }
}

private class SpringStaggeredEntranceNode(
    var index: Int,
    var visible: Boolean,
    var config: SpringConfig,
    var initialOffsetYDp: Dp,
    var initialScale: Float,
) : Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode {

    private val controller = PhysicsSpringController(if (visible) 0f else 1f, config)
    private var animJob: Job? = null

    override fun onAttach() {
        triggerAnimation()
    }

    fun updateParams(
        index: Int,
        visible: Boolean,
        config: SpringConfig,
        initialOffsetYDp: Dp,
        initialScale: Float,
    ) {
        val changed = this.index != index || this.visible != visible || this.config != config
        this.index = index
        this.visible = visible
        this.config = config
        this.initialOffsetYDp = initialOffsetYDp
        this.initialScale = initialScale
        if (changed && isAttached) {
            triggerAnimation()
        }
    }

    private fun triggerAnimation() {
        animJob?.cancel()
        if (currentValueOf(LocalReducedMotion)) {
            controller.snapTo(if (visible) 1f else 0f)
            return
        }
        animJob = coroutineScope.launch {
            if (visible) {
                val waitMs = SpringPhysicsSolver.cascadeDelayMs(index = index, config = config)
                if (waitMs > 0) delay(waitMs.toLong())
                controller.animateTo(targetValue = 1f, config = config)
            } else {
                controller.animateTo(targetValue = 0f, config = SpringTokens.Snappy)
            }
            var lastNanos = 0L
            while (isActive && !controller.isSettled) {
                withFrameNanos { frameNanos ->
                    if (lastNanos != 0L) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000.0).toFloat()
                        controller.step(dt)
                    }
                    lastNanos = frameNanos
                }
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val p = controller.value
                alpha = p.coerceIn(0f, 1f)
                val scale = initialScale + (1f - initialScale) * p
                scaleX = scale
                scaleY = scale
                translationY = (1f - p) * initialOffsetYDp.toPx()
            }
        }
    }
}
