package com.example.ui.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.ui.theme.ClipVaultThemeTokens
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.motion.FluidPhysicsEngine
import com.example.domain.motion.FluidPreset
import com.example.domain.motion.SpringTokens
import com.example.ui.motion.SpringTransitions
import com.example.ui.motion.floatSpec
import com.example.ui.motion.toComposeSpring
import com.example.ui.theme.performExpressiveTick
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Global Reduced-Motion composition local driven by ClipVault's Settings preference.
 * Every Apple-inspired spring and micro-interaction reads this to degrade gracefully.
 */
val LocalReducedMotion = compositionLocalOf { false }

/**
 * Calibrated Apple-grade Compose SpringSpec builders unified with [SpringTokens] and [FluidPhysicsEngine].
 */
object FluidSpring {
    fun <T> spec(
        preset: FluidPreset,
        reducedMotion: Boolean = false,
        visibilityThreshold: T? = null,
    ): SpringSpec<T> {
        if (reducedMotion) {
            return SpringTokens.ReducedMotion.toComposeSpring(visibilityThreshold)
        }
        val calibrated = FluidPhysicsEngine.calibratePreset(preset)
        return spring(
            dampingRatio = calibrated.dampingRatio,
            stiffness = calibrated.stiffness,
            visibilityThreshold = visibilityThreshold,
        )
    }

    fun float(preset: FluidPreset, reducedMotion: Boolean = false): SpringSpec<Float> =
        spec(preset = preset, reducedMotion = reducedMotion, visibilityThreshold = 0.001f)

    fun dp(preset: FluidPreset, reducedMotion: Boolean = false): SpringSpec<Dp> =
        spec(preset = preset, reducedMotion = reducedMotion, visibilityThreshold = 0.5.dp)

    fun intOffset(preset: FluidPreset, reducedMotion: Boolean = false): SpringSpec<IntOffset> =
        spec(preset = preset, reducedMotion = reducedMotion, visibilityThreshold = IntOffset(1, 1))

    fun intSize(preset: FluidPreset, reducedMotion: Boolean = false): SpringSpec<IntSize> =
        spec(preset = preset, reducedMotion = reducedMotion, visibilityThreshold = IntSize(1, 1))

    fun color(preset: FluidPreset = FluidPreset.SNAPPY, reducedMotion: Boolean = false): SpringSpec<Color> =
        spec(preset = preset, reducedMotion = reducedMotion)
}

// =================================================================================================
// 1. APPLE-GRADE DIRECTIONAL SPATIAL SCREEN TRANSITION
// =================================================================================================

/**
 * Spatial parallax + depth-scale screen transition modeled on Apple Fluid Interfaces:
 * - Forward tab moves glide gently from right-to-left while the outgoing view softly recedes.
 * - Backward tab moves reverse smoothly with critically damped zero-overshoot settle.
 * - Respects reducedMotion by falling back to a crisp opacity cross-fade.
 */
fun <S> fluidDirectionalTabTransition(
    indexOf: (S) -> Int,
    reducedMotion: Boolean = false,
): AnimatedContentTransitionScope<S>.() -> ContentTransform =
    SpringTransitions.directionalScreen(
        indexOf = indexOf,
        reducedMotion = reducedMotion,
    )

// =================================================================================================
// 2. TOUCH-SPOTLIGHT SPECULAR TACTILE PRESS + SUBTLE 3D PERSPECTIVE TILT
// =================================================================================================

/**
 * Apple-grade interactive press modifier:
 * - Interruptible critically-damped spring compression ([pressedScale]).
 * - Subtle directional 3D micro-tilt toward the user's touch coordinates (optional [enableTilt]).
 * - Soft radial specular touch spotlight that illuminates right under the fingertip and dissolves cleanly.
 */
fun Modifier.fluidTactilePress(
    enabled: Boolean = true,
    pressedScale: Float = 0.972f,
    enableTilt: Boolean = false,
    spotlightColor: Color? = null,
): Modifier = this then FluidTactilePressElement(
    enabled = enabled,
    pressedScale = pressedScale,
    enableTilt = enableTilt,
    spotlightColor = spotlightColor,
)

private data class FluidTactilePressElement(
    val enabled: Boolean,
    val pressedScale: Float,
    val enableTilt: Boolean,
    val spotlightColor: Color?,
) : ModifierNodeElement<FluidTactilePressNode>() {
    override fun create(): FluidTactilePressNode = FluidTactilePressNode(
        enabled = enabled,
        pressedScale = pressedScale,
        enableTilt = enableTilt,
        spotlightColor = spotlightColor,
    )

    override fun update(node: FluidTactilePressNode) {
        node.updateParams(
            enabled = enabled,
            pressedScale = pressedScale,
            enableTilt = enableTilt,
            spotlightColor = spotlightColor,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "fluidTactilePress"
        properties["enabled"] = enabled
        properties["pressedScale"] = pressedScale
        properties["enableTilt"] = enableTilt
    }
}

private class FluidTactilePressNode(
    var enabled: Boolean,
    var pressedScale: Float,
    var enableTilt: Boolean,
    var spotlightColor: Color?,
) : DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode,
    DrawModifierNode {

    private val scaleAnim = Animatable(1f)
    private val spotlightAlpha = Animatable(0f)
    private var tiltXAnim: Animatable<Float, AnimationVector1D>? = null
    private var tiltYAnim: Animatable<Float, AnimationVector1D>? = null
    private var touchOffset: Offset = Offset.Unspecified

    @Suppress("unused")
    private val pointerInputNode = delegate(
        SuspendingPointerInputModifierNode {
            awaitPointerEventScope {
                while (true) {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!enabled || currentValueOf(LocalReducedMotion)) {
                        continue
                    }
                    touchOffset = down.position
                    invalidateDraw()
                    if (enableTilt && size.width > 0 && size.height > 0) {
                        val normX = ((down.position.x / size.width) - 0.5f) * 2f
                        val normY = ((down.position.y / size.height) - 0.5f) * 2f
                        val targetY = (normX * 1.8f).coerceIn(-2f, 2f)
                        val targetX = (-normY * 1.4f).coerceIn(-1.6f, 1.6f)
                        val tx = tiltXAnim ?: Animatable(0f).also { tiltXAnim = it }
                        val ty = tiltYAnim ?: Animatable(0f).also { tiltYAnim = it }
                        coroutineScope.launch {
                            tx.animateTo(targetX, FluidSpring.float(FluidPreset.INTERACTIVE))
                        }
                        coroutineScope.launch {
                            ty.animateTo(targetY, FluidSpring.float(FluidPreset.INTERACTIVE))
                        }
                    }
                    coroutineScope.launch {
                        scaleAnim.animateTo(pressedScale, FluidSpring.float(FluidPreset.INTERACTIVE))
                    }
                    coroutineScope.launch {
                        spotlightAlpha.animateTo(1f, SpringTokens.Interactive.floatSpec())
                    }

                    waitForUpOrCancellation()

                    tiltXAnim?.let { tx ->
                        coroutineScope.launch {
                            tx.animateTo(0f, FluidSpring.float(FluidPreset.INTERACTIVE))
                        }
                    }
                    tiltYAnim?.let { ty ->
                        coroutineScope.launch {
                            ty.animateTo(0f, FluidSpring.float(FluidPreset.INTERACTIVE))
                        }
                    }
                    coroutineScope.launch {
                        scaleAnim.animateTo(1f, FluidSpring.float(FluidPreset.BOUNCY))
                    }
                    coroutineScope.launch {
                        spotlightAlpha.animateTo(0f, SpringTokens.AlphaGlide.floatSpec())
                    }
                }
            }
        },
    )

    fun updateParams(
        enabled: Boolean,
        pressedScale: Float,
        enableTilt: Boolean,
        spotlightColor: Color?,
    ) {
        val disabledNow = this.enabled && !enabled
        this.enabled = enabled
        this.pressedScale = pressedScale
        this.enableTilt = enableTilt
        this.spotlightColor = spotlightColor
        if (disabledNow && isAttached) {
            coroutineScope.launch {
                scaleAnim.snapTo(1f)
                spotlightAlpha.snapTo(0f)
                tiltXAnim?.snapTo(0f)
                tiltYAnim?.snapTo(0f)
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
                val activeScale = scaleAnim.value
                scaleX = activeScale
                scaleY = activeScale
                if (enableTilt) {
                    rotationX = tiltXAnim?.value ?: 0f
                    rotationY = tiltYAnim?.value ?: 0f
                    cameraDistance = 16f * density
                }
            }
        }
    }

    private var cachedBrush: Brush? = null
    private var cachedTouchOffset: Offset = Offset.Unspecified
    private var cachedRadius: Float = -1f
    private var cachedColor: Color = Color.Unspecified

    override fun ContentDrawScope.draw() {
        drawContent()
        val alpha = spotlightAlpha.value
        if (alpha > 0.005f && touchOffset != Offset.Unspecified) {
            val resolvedSpotlight = spotlightColor
                ?: currentValueOf(LocalContentColor).copy(alpha = 0.08f)
            val radius = (size.maxDimension * 0.62f).coerceAtLeast(1f)
            val brush = if (
                cachedBrush != null &&
                cachedTouchOffset == touchOffset &&
                cachedRadius == radius &&
                cachedColor == resolvedSpotlight
            ) {
                cachedBrush!!
            } else {
                Brush.radialGradient(
                    colors = listOf(resolvedSpotlight, Color.Transparent),
                    center = touchOffset,
                    radius = radius,
                ).also {
                    cachedBrush = it
                    cachedTouchOffset = touchOffset
                    cachedRadius = radius
                    cachedColor = resolvedSpotlight
                }
            }
            drawCircle(
                brush = brush,
                radius = radius,
                center = touchOffset,
                alpha = alpha.coerceIn(0f, 1f),
            )
        }
    }
}

/**
 * Choreographed card entrance animation using FluidPhysicsEngine's capped stagger curve.
 */
fun Modifier.fluidCardEntrance(
    index: Int,
    enabled: Boolean = true,
): Modifier = this then FluidCardEntranceElement(index = index, enabled = enabled)

private data class FluidCardEntranceElement(
    val index: Int,
    val enabled: Boolean,
) : ModifierNodeElement<FluidCardEntranceNode>() {
    override fun create(): FluidCardEntranceNode = FluidCardEntranceNode(index = index, enabled = enabled)

    override fun update(node: FluidCardEntranceNode) {
        node.updateParams(index = index, enabled = enabled)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "fluidCardEntrance"
        properties["index"] = index
        properties["enabled"] = enabled
    }
}

private class FluidCardEntranceNode(
    var index: Int,
    var enabled: Boolean,
) : Modifier.Node(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode {

    private val progress = Animatable(0f)
    private var entranceJob: Job? = null

    override fun onAttach() {
        startEntranceIfNeeded()
    }

    fun updateParams(index: Int, enabled: Boolean) {
        val changed = this.index != index || this.enabled != enabled
        this.index = index
        this.enabled = enabled
        if (changed && isAttached) {
            startEntranceIfNeeded()
        }
    }

    private fun startEntranceIfNeeded() {
        entranceJob?.cancel()
        if (!enabled || currentValueOf(LocalReducedMotion)) {
            entranceJob = coroutineScope.launch { progress.snapTo(1f) }
            return
        }
        val delayMs = FluidPhysicsEngine.staggerDelayMs(index, maxDelayMs = 180)
        entranceJob = coroutineScope.launch {
            if (delayMs > 0) delay(delayMs.toLong())
            progress.animateTo(1f, FluidSpring.float(FluidPreset.SMOOTH))
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val p = progress.value.coerceIn(0f, 1f)
                alpha = p
                val scale = 0.97f + 0.03f * p
                scaleX = scale
                scaleY = scale
                translationY = (1f - p) * 14.dp.toPx()
            }
        }
    }
}

// =================================================================================================
// 3. APPLE WALLET / HEALTH ROLLING DIGIT ODOMETER (FluidNumberTicker)
// =================================================================================================

/**
 * Smooth vertical rolling odometer for numeric metrics (clip counts, percentages, badges).
 * Each digit independently rolls upward when incrementing or downward when decrementing.
 */
@Composable
fun FluidNumberTicker(
    value: Int,
    style: TextStyle,
    color: Color,
    suffix: String = "",
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    var previousValue by remember { mutableIntStateOf(value) }
    val isIncreasing = value >= previousValue

    LaunchedEffect(value) {
        previousValue = value
    }

    val text = "$value$suffix"
    if (reducedMotion) {
        Text(text = text, style = style, color = color, modifier = modifier)
        return
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        text.forEachIndexed { idx, char ->
            AnimatedContent(
                targetState = char,
                transitionSpec = SpringTransitions.odometerDigit(
                    isIncreasing = isIncreasing,
                    reducedMotion = reducedMotion,
                ),
                label = "odometer_digit_$idx",
            ) { digit ->
                Text(
                    text = digit.toString(),
                    style = style,
                    color = color,
                    maxLines = 1,
                )
            }
        }
    }
}

// =================================================================================================
// 4. PATH-DRAWN CHECKMARK + RESTRAINED APPLE PARTICLE BURST + ELASTIC PIN & STAR ICONS
// =================================================================================================

/**
 * Vector path-drawn checkmark that smoothly strokes itself on Canvas (like Apple Pay / iOS).
 */
@Composable
fun FluidAnimatedCheckmarkCanvas(
    color: Color,
    strokeWidth: Dp = 2.2.dp,
    modifier: Modifier = Modifier.size(16.dp),
) {
    val reducedMotion = LocalReducedMotion.current
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = SpringTokens.Smooth.floatSpec(),
            )
        }
    }

    val fullPath = remember { Path() }
    val measure = remember { PathMeasure() }
    val segment = remember { Path() }

    Canvas(modifier = modifier) {
        fullPath.rewind()
        fullPath.moveTo(size.width * 0.16f, size.height * 0.52f)
        fullPath.lineTo(size.width * 0.41f, size.height * 0.77f)
        fullPath.lineTo(size.width * 0.85f, size.height * 0.25f)
        measure.setPath(fullPath, forceClosed = false)
        segment.rewind()
        measure.getSegment(
            startDistance = 0f,
            stopDistance = measure.length * progress.value,
            destination = segment,
            startWithMoveTo = true,
        )
        drawPath(
            path = segment,
            color = color,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/**
 * Ultra-refined, minimalist 8-ray micro-sparkle burst (Apple Favorite / Pin celebration).
 * Fires once whenever [triggerKey] increments (> 0) and dissolves in 380ms.
 */
@Composable
fun FluidParticleBurst(
    triggerKey: Int,
    color: Color,
    modifier: Modifier = Modifier.size(44.dp),
) {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion || triggerKey == 0) return

    val progress = remember { Animatable(1f) }
    LaunchedEffect(triggerKey) {
        if (triggerKey > 0) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = SpringTokens.Smooth.floatSpec(),
            )
        }
    }

    val t = progress.value
    if (t <= 0.001f || t >= 0.995f) return

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = size.minDimension * 0.48f
        val alpha = (1f - t).coerceIn(0f, 1f)

        // Expanding whisper-thin halo ring
        drawCircle(
            color = color.copy(alpha = alpha * 0.45f),
            radius = maxR * (0.28f + 0.62f * t),
            center = Offset(cx, cy),
            style = Stroke(width = (2.dp.toPx() * (1f - t * 0.7f)).coerceAtLeast(0.5f)),
        )

        // 8 balanced radial micro-sparks
        val rays = 8
        for (i in 0 until rays) {
            val angle = (2.0 * PI * i / rays) - (PI / 8.0)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            val innerR = maxR * (0.35f + 0.46f * t)
            val outerR = maxR * (0.48f + 0.52f * t)
            drawLine(
                color = color.copy(alpha = alpha * 0.85f),
                start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                strokeWidth = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Elastic Apple-style Pin toggle icon with angled pin-drop spring + micro particle burst.
 */
@Composable
fun FluidAnimatedPinIcon(
    isPinned: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    var burstCount by remember { mutableIntStateOf(0) }
    var previousPinned by remember { mutableStateOf(isPinned) }

    LaunchedEffect(isPinned) {
        if (isPinned && !previousPinned) {
            burstCount++
        }
        previousPinned = isPinned
    }

    val scaleState = animateFloatAsState(
        targetValue = if (isPinned) 1.14f else 1f,
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else FluidSpring.float(FluidPreset.BOUNCY),
        label = "fluid_pin_scale",
    )
    val rotationState = animateFloatAsState(
        targetValue = if (isPinned) -14f else 0f,
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else FluidSpring.float(FluidPreset.BOUNCY),
        label = "fluid_pin_rot",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        FluidParticleBurst(
            triggerKey = burstCount,
            color = activeColor,
            modifier = Modifier.size(38.dp),
        )
        Icon(
            imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
            contentDescription = contentDescription,
            tint = if (isPinned) activeColor else inactiveColor,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    val s = scaleState.value
                    scaleX = s
                    scaleY = s
                    rotationZ = rotationState.value
                },
        )
    }
}

/**
 * Elastic Apple-style Favorite Star toggle icon with bouncy spring pop + 8-ray sparkle burst.
 */
@Composable
fun FluidAnimatedStarIcon(
    isFavorite: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = LocalReducedMotion.current
    var burstCount by remember { mutableIntStateOf(0) }
    var previousFav by remember { mutableStateOf(isFavorite) }

    LaunchedEffect(isFavorite) {
        if (isFavorite && !previousFav) {
            burstCount++
        }
        previousFav = isFavorite
    }

    val scaleState = animateFloatAsState(
        targetValue = if (isFavorite) 1.18f else 1f,
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else FluidSpring.float(FluidPreset.BOUNCY),
        label = "fluid_star_scale",
    )
    val rotationState = animateFloatAsState(
        targetValue = if (isFavorite) 0f else -18f,
        animationSpec = if (reducedMotion) SpringTokens.ReducedMotion.floatSpec() else FluidSpring.float(FluidPreset.BOUNCY),
        label = "fluid_star_rot",
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        FluidParticleBurst(
            triggerKey = burstCount,
            color = activeColor,
            modifier = Modifier.size(40.dp),
        )
        Icon(
            imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
            contentDescription = contentDescription,
            tint = if (isFavorite) activeColor else inactiveColor,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    val s = scaleState.value
                    scaleX = s
                    scaleY = s
                    rotationZ = rotationState.value
                },
        )
    }
}

// =================================================================================================
// 5. APPLE DYNAMIC ISLAND-INSPIRED FLOATING STATUS PILL (FluidDynamicIslandToast)
// =================================================================================================

enum class FluidToastKind {
    COPIED,
    PINNED,
    FAVORITED,
    PROTECTED,
    RESTORED,
    DELETED,
    GENERAL,
}

data class FluidToastMessage(
    val id: Long,
    val text: String,
    val kind: FluidToastKind,
)

fun inferFluidToastKind(message: String): FluidToastKind {
    val lower = message.lowercase()
    return when {
        "copi" in lower || "paste" in lower || "captured" in lower || "saved" in lower -> FluidToastKind.COPIED
        "pin" in lower -> FluidToastKind.PINNED
        "favorit" in lower || "star" in lower -> FluidToastKind.FAVORITED
        "sensitive" in lower || "lock" in lower || "protect" in lower || "privacy" in lower -> FluidToastKind.PROTECTED
        "restor" in lower || "undo" in lower || "import" in lower || "export" in lower -> FluidToastKind.RESTORED
        "delet" in lower || "clear" in lower || "remov" in lower -> FluidToastKind.DELETED
        else -> FluidToastKind.GENERAL
    }
}

/**
 * Flagship top-anchored Apple Dynamic Island-inspired fluid notification pill.
 * - Springs smoothly down from top-center with elastic Dynamic Island physics.
 * - Draws an animated path-drawn checkmark or semantic medallion badge.
 * - Supports interactive swipe-up dismissal with Apple's logarithmic rubber-banding.
 * - Auto-dismisses gracefully after 2.6 seconds.
 */
@Composable
fun FluidDynamicIslandToast(
    toast: FluidToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }

    LaunchedEffect(toast?.id) {
        dragOffsetY.snapTo(0f)
        if (toast != null) {
            delay(2_650L)
            onDismiss()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            targetState = toast,
            contentKey = { it?.id },
            transitionSpec = {
                when {
                    initialState == null && targetState != null -> {
                        SpringTransitions.dynamicIslandEnter(reducedMotion = reducedMotion) togetherWith
                            ExitTransition.None
                    }
                    initialState != null && targetState == null -> {
                        EnterTransition.None togetherWith
                            SpringTransitions.dynamicIslandExit(reducedMotion = reducedMotion)
                    }
                    else -> {
                        SpringTransitions.chipSwap<FluidToastMessage?>(reducedMotion = reducedMotion)
                            .invoke(this)
                    }
                }.using(SizeTransform(clip = false))
            },
            label = "dynamic_island_toast_transition",
        ) { active ->
            if (active == null) {
                Box(modifier = Modifier.size(0.dp))
                return@AnimatedContent
            }
            val badgeAccent = when (active.kind) {
                FluidToastKind.COPIED -> MaterialTheme.colorScheme.primary
                FluidToastKind.PINNED -> MaterialTheme.colorScheme.tertiary
                FluidToastKind.FAVORITED -> ClipVaultThemeTokens.extendedColors.toastFavoriteAccent
                FluidToastKind.PROTECTED -> MaterialTheme.colorScheme.secondary
                FluidToastKind.RESTORED -> MaterialTheme.colorScheme.primary
                FluidToastKind.DELETED -> MaterialTheme.colorScheme.error
                FluidToastKind.GENERAL -> MaterialTheme.colorScheme.primary
            }

            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 14.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.14f),
                ),
                modifier = Modifier
                    .widthIn(min = 160.dp, max = 380.dp)
                    .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                    .pointerInput(active.id) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffsetY.value < -36f) {
                                    haptics.performExpressiveTick()
                                    onDismiss()
                                } else {
                                    scope.launch {
                                        dragOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = FluidSpring.float(
                                                preset = FluidPreset.BOUNCY,
                                                reducedMotion = reducedMotion,
                                            ),
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragOffsetY.animateTo(
                                        targetValue = 0f,
                                        animationSpec = FluidSpring.float(
                                            preset = FluidPreset.BOUNCY,
                                            reducedMotion = reducedMotion,
                                        ),
                                    )
                                }
                            },
                            onVerticalDrag = { _, dragAmount ->
                                val raw = dragOffsetY.value + dragAmount
                                val resisted = if (raw > 0f) {
                                    FluidPhysicsEngine.rubberBandOffset(raw, dimension = 56f)
                                } else {
                                    raw.coerceAtLeast(-120f)
                                }
                                scope.launch { dragOffsetY.snapTo(resisted) }
                            },
                        )
                    }
                    .testTag("fluid_dynamic_island_toast"),
            ) {
                Row(
                    modifier = Modifier
                        .padding(start = 10.dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(badgeAccent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (active.kind) {
                            FluidToastKind.COPIED -> FluidAnimatedCheckmarkCanvas(
                                color = badgeAccent,
                                strokeWidth = 2.4.dp,
                                modifier = Modifier.size(15.dp),
                            )
                            FluidToastKind.PINNED -> Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(14.dp),
                            )
                            FluidToastKind.FAVORITED -> Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(15.dp),
                            )
                            FluidToastKind.PROTECTED -> Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(14.dp),
                            )
                            FluidToastKind.RESTORED -> Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(15.dp),
                            )
                            FluidToastKind.DELETED -> Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(15.dp),
                            )
                            FluidToastKind.GENERAL -> Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    Text(
                        text = active.text,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
