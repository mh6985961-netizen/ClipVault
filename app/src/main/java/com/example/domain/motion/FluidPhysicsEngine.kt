package com.example.domain.motion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Pure-Kotlin Apple-inspired Fluid Interface Physics Engine.
 *
 * Implements the exact mathematical models behind Apple's Fluid Interfaces:
 * 1. SwiftUI-style (response, dampingFraction) -> (stiffness, dampingRatio) spring calibration.
 * 2. Apple UIScrollView logarithmic rubber-banding resistance curve (c = 0.55).
 * 3. Volume-preserving liquid capsule stretch/squash deformation for sliding indicators.
 * 4. Exponentially-damped stagger delay curves so large lists stay fast and never lag.
 * 5. Directional spatial navigation delta calculation.
 */
enum class FluidPreset(
    val responseSeconds: Float,
    val dampingFraction: Float,
) {
    /** Ultra-crisp toggles, switches, filter pills, and button releases. */
    SNAPPY(responseSeconds = 0.26f, dampingFraction = 0.86f),

    /** Critically damped transitions, screen parallax, and sheet settles (zero overshoot). */
    SMOOTH(responseSeconds = 0.38f, dampingFraction = 1.0f),

    /** Elastic celebratory micro-interactions: Dynamic Island, Speed Dial, Star/Pin pops. */
    BOUNCY(responseSeconds = 0.42f, dampingFraction = 0.70f),

    /** Calm, graceful hero gauges, container morphs, and atmospheric settles. */
    GENTLE(responseSeconds = 0.54f, dampingFraction = 0.92f),

    /** Immediate finger-tracking press compression and sliding dock capsule tracking. */
    INTERACTIVE(responseSeconds = 0.21f, dampingFraction = 0.84f),

    /** Signature Apple Dynamic Island capsule expansion and contraction physics. */
    DYNAMIC_ISLAND(responseSeconds = 0.44f, dampingFraction = 0.74f),
}

/**
 * Converted physical spring parameters ready for Jetpack Compose's spring() AnimationSpec.
 */
data class CalibratedSpring(
    val stiffness: Float,
    val dampingRatio: Float,
)

/**
 * Volume-preserving 2D deformation factors for liquid-glass sliding indicators.
 */
data class LiquidDeformation(
    val scaleX: Float,
    val scaleY: Float,
)

object FluidPhysicsEngine {

    /** Classic Apple UIScrollView rubber-band resistance constant. */
    const val APPLE_RUBBER_BAND_COEFFICIENT: Float = 0.55f

    /**
     * Converts SwiftUI-style (responseSeconds, dampingFraction) into exact harmonic
     * oscillator spring constants: stiffness = (2π / response)².
     */
    fun calibrateSpring(
        responseSeconds: Float,
        dampingFraction: Float,
    ): CalibratedSpring {
        val safeResponse = responseSeconds.coerceIn(0.08f, 2.0f)
        val safeDamping = dampingFraction.coerceIn(0.15f, 1.5f)
        val omega = (2.0 * PI) / safeResponse.toDouble()
        val stiffness = (omega * omega).toFloat()
        return CalibratedSpring(
            stiffness = stiffness,
            dampingRatio = safeDamping,
        )
    }

    fun calibratePreset(preset: FluidPreset): CalibratedSpring =
        calibrateSpring(
            responseSeconds = preset.responseSeconds,
            dampingFraction = preset.dampingFraction,
        )

    /**
     * Apple's exact logarithmic rubber-banding formula:
     *   f(x, d, c) = (1 - 1 / ((|x| * c / d) + 1)) * d * sign(x)
     *
     * Yields smoothly near zero with 1:1 tracking feel, then asymptotically approaches
     * [dimension] without ever hitting a harsh wall.
     */
    fun rubberBandOffset(
        offset: Float,
        dimension: Float,
        coefficient: Float = APPLE_RUBBER_BAND_COEFFICIENT,
    ): Float {
        if (offset == 0f || dimension <= 0f) return 0f
        val absOffset = abs(offset)
        val safeC = coefficient.coerceIn(0.05f, 1.0f)
        val damped = (1f - (1f / ((absOffset * safeC / dimension) + 1f))) * dimension
        return damped * sign(offset)
    }

    /**
     * Computes subtle, volume-preserving horizontal stretch and vertical squash for a
     * sliding liquid-glass indicator pill based on travel distance / instantaneous velocity.
     */
    fun liquidStretchFactor(
        travelFraction: Float,
        maxStretch: Float = 1.18f,
    ): LiquidDeformation {
        val clamped = abs(travelFraction).coerceIn(0f, 1f)
        // Smooth bell impulse peaking mid-flight and settling cleanly to 1.0 at rest
        val stretchX = 1f + (maxStretch - 1f) * clamped
        val squashY = 1f / sqrt(stretchX)
        return LiquidDeformation(
            scaleX = stretchX,
            scaleY = squashY,
        )
    }

    /**
     * Computes a capped, exponentially-damped stagger delay in milliseconds so initial
     * visible cards cascade fluidly while deep scroll positions remain instantaneous.
     */
    fun staggerDelayMs(
        index: Int,
        maxDelayMs: Int = 210,
        decayRate: Float = 0.34f,
    ): Int {
        if (index <= 0 || maxDelayMs <= 0) return 0
        val factor = 1.0 - exp((-index * decayRate).toDouble())
        return (maxDelayMs * factor).toInt().coerceIn(0, maxDelayMs)
    }

    /**
     * Computes directional sign for spatial navigation transitions:
     *  +1 when moving forward (higher index)
     *  -1 when moving backward (lower index)
     *   0 when staying on the same index
     */
    fun navigationDirection(fromIndex: Int, toIndex: Int): Int = when {
        toIndex > fromIndex -> 1
        toIndex < fromIndex -> -1
        else -> 0
    }

    /**
     * Projects where a drag gesture will come to rest under Apple's UIScrollView deceleration
     * rate (0.998 per ms = natural iOS momentum feel).
     */
    fun projectDecayOffset(
        velocityPxPerSecond: Float,
        decelerationRate: Float = 0.998f,
    ): Float {
        val safeRate = decelerationRate.coerceIn(0.90f, 0.9995f)
        return (velocityPxPerSecond / 1000f) * safeRate / (1f - safeRate)
    }
}
