package com.example.domain.motion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Physical damping regime of a second-order damped harmonic oscillator:
 *   m * x''(t) + c * x'(t) + k * (x(t) - x_target) = 0
 */
enum class SpringRegime(val displayName: String) {
    /** zeta < 1: lively elastic settle with controlled overshoot. */
    UNDERDAMPED("Underdamped"),

    /** zeta == 1: fastest possible convergence with zero overshoot. */
    CRITICALLY_DAMPED("Critically Damped"),

    /** zeta > 1: heavy, syrupy convergence with zero oscillation. */
    OVERDAMPED("Overdamped"),
}

/**
 * Physical configuration for ClipVault's custom spring-based animation engine.
 *
 * Can be constructed directly from physical constants (mass, stiffness, damping) or
 * from designer-friendly SwiftUI/Apple Fluid (responseSeconds, dampingRatio) parameters.
 */
data class SpringConfig(
    val mass: Float = 1f,
    val stiffness: Float = 380f,
    val damping: Float = 32f,
    val restDisplacementThreshold: Float = 0.0015f,
    val restVelocityThreshold: Float = 0.005f,
) {
    init {
        require(mass > 0f) { "Spring mass must be positive" }
        require(stiffness > 0f) { "Spring stiffness must be positive" }
        require(damping > 0f) { "Spring damping must be positive" }
    }

    /** Undamped natural angular frequency omega_n = sqrt(k / m) in rad/s. */
    val naturalFrequency: Float
        get() = sqrt(stiffness / mass)

    /** Dimensionless damping ratio zeta = c / (2 * sqrt(k * m)). */
    val dampingRatio: Float
        get() = damping / (2f * sqrt(stiffness * mass))

    /** Equivalent Apple-style response period T = 2*pi / omega_n in seconds. */
    val responseSeconds: Float
        get() = ((2.0 * PI) / naturalFrequency.toDouble()).toFloat()

    /** Exact analytical regime classification with floating-point tolerance band around 1.0. */
    val regime: SpringRegime
        get() {
            val z = dampingRatio
            return when {
                abs(z - 1f) < 1e-3f -> SpringRegime.CRITICALLY_DAMPED
                z < 1f -> SpringRegime.UNDERDAMPED
                else -> SpringRegime.OVERDAMPED
            }
        }

    /**
     * Exact theoretical peak percentage overshoot for a unit step response (zero initial velocity):
     *   M_p = exp(-pi * zeta / sqrt(1 - zeta^2)) * 100%  for 0 < zeta < 1
     *   0% for critically damped and overdamped systems.
     */
    val overshootPercent: Float
        get() {
            val z = dampingRatio
            if (z >= 0.999f) return 0f
            val exponent = (-PI * z.toDouble()) / sqrt(1.0 - (z * z).toDouble())
            return (exp(exponent) * 100.0).toFloat().coerceIn(0f, 100f)
        }

    /**
     * Estimates the 0.5% settling time in milliseconds by numerically probing the exact
     * closed-form analytical solution for a unit step (0 -> 1).
     */
    val estimatedSettlingTimeMs: Int
        get() {
            val maxSeconds = 4.0f
            val dt = 0.008f
            var t = dt
            var consecutiveSettled = 0
            while (t <= maxSeconds) {
                val sample = SpringPhysicsSolver.evaluateStep(
                    initialPosition = 0f,
                    targetPosition = 1f,
                    initialVelocity = 0f,
                    timeSeconds = t,
                    config = this,
                )
                if (abs(sample.position - 1f) <= 0.005f && abs(sample.velocity) <= 0.05f) {
                    consecutiveSettled++
                    if (consecutiveSettled >= 3) {
                        return ((t - dt * 2f) * 1000f).toInt().coerceAtLeast(16)
                    }
                } else {
                    consecutiveSettled = 0
                }
                t += dt
            }
            return (maxSeconds * 1000f).toInt()
        }

    companion object {
        /**
         * Creates a physically calibrated [SpringConfig] from perceptual Apple Fluid parameters:
         * - [responseSeconds]: natural oscillation period (smaller = snappier).
         * - [dampingRatio]: 1.0 = critically damped (zero bounce), < 1.0 = bouncy, > 1.0 = heavy.
         */
        fun fromResponse(
            responseSeconds: Float,
            dampingRatio: Float,
            mass: Float = 1f,
            restDisplacementThreshold: Float = 0.0015f,
            restVelocityThreshold: Float = 0.005f,
        ): SpringConfig {
            val safeMass = mass.coerceIn(0.1f, 10f)
            val safeResponse = responseSeconds.coerceIn(0.08f, 2.5f)
            val safeDampingRatio = dampingRatio.coerceIn(0.18f, 2.0f)
            val omega = (2.0 * PI) / safeResponse.toDouble()
            val stiffness = (omega * omega * safeMass.toDouble()).toFloat()
            val damping = (2.0 * safeDampingRatio.toDouble() * omega * safeMass.toDouble()).toFloat()
            return SpringConfig(
                mass = safeMass,
                stiffness = stiffness,
                damping = damping,
                restDisplacementThreshold = restDisplacementThreshold,
                restVelocityThreshold = restVelocityThreshold,
            )
        }

        fun fromPreset(preset: FluidPreset): SpringConfig = fromResponse(
            responseSeconds = preset.responseSeconds,
            dampingRatio = preset.dampingFraction,
        )
    }
}

/**
 * Curated semantic spring tokens powering every UI transition and micro-interaction in ClipVault.
 * Every token replaces standard linear / duration-based tweens with physical harmonic motion.
 */
object SpringTokens {
    /** Ultra-crisp toggles, chips, switches, and segmented controls. */
    val Snappy: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.25f, dampingRatio = 0.88f)

    /** Critically damped spatial transitions: tab switches, panels, and screen parallax (zero overshoot). */
    val Smooth: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.36f, dampingRatio = 1.0f)

    /** Elastic micro-interactions: Dynamic Island, Speed Dial fan-out, Pin/Star pops. */
    val Bouncy: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.40f, dampingRatio = 0.68f)

    /** Calm editorial hero gauges, background shifts, and large container morphs. */
    val Gentle: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.52f, dampingRatio = 0.94f)

    /** Immediate fingertip tracking compression and magnetic drag-snap. */
    val Interactive: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.20f, dampingRatio = 0.84f)

    /** Weighted, tactile sheet settles and large modal surface presentation. */
    val SheetGlide: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.42f, dampingRatio = 0.96f)

    /** Spotlight command palette & modal pop-in with subtle organic lift. */
    val DialogPop: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.32f, dampingRatio = 0.82f)

    /** High-inertia overdamped settle for heavy archival surfaces and backdrops. */
    val Heavy: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.56f, dampingRatio = 1.18f)

    /** Scrims and opacity fades driven by fast critically damped spring curves (zero linear feel). */
    val AlphaGlide: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.24f, dampingRatio = 1.0f)

    /** Accessibility-safe ultra-fast critically damped spring (zero bounce) when Reduced Motion is active. */
    val ReducedMotion: SpringConfig = SpringConfig.fromResponse(responseSeconds = 0.14f, dampingRatio = 1.0f)

    /** Named presets displayed in the interactive Spring Physics Lab. */
    val labPresets: List<Pair<String, SpringConfig>> = listOf(
        "Snappy" to Snappy,
        "Smooth" to Smooth,
        "Bouncy" to Bouncy,
        "Dialog Pop" to DialogPop,
        "Sheet Glide" to SheetGlide,
        "Gentle" to Gentle,
        "Heavy" to Heavy,
    )
}

/**
 * Exact instantaneous kinematic sample of a 1D damped harmonic oscillator.
 */
data class SpringSample(
    val position: Float,
    val velocity: Float,
    val acceleration: Float,
    val isSettled: Boolean,
)

/**
 * Trajectory point for charting displacement & velocity in real-time Canvas visualizations.
 */
data class SpringTrajectoryPoint(
    val timeSeconds: Float,
    val position: Float,
    val velocity: Float,
)

/**
 * Exact closed-form analytical solver for 1D damped harmonic oscillators across all 3 physical
 * damping regimes (Underdamped, Critically Damped, Overdamped).
 *
 * Unlike naive Euler integration, closed-form evaluation is unconditionally stable at any
 * frame rate (60Hz, 90Hz, 120Hz, variable refresh, or frame drops) with zero energy drift.
 */
object SpringPhysicsSolver {

    fun evaluateStep(
        initialPosition: Float,
        targetPosition: Float,
        initialVelocity: Float,
        timeSeconds: Float,
        config: SpringConfig,
    ): SpringSample {
        if (timeSeconds <= 0f) {
            val displacement = initialPosition - targetPosition
            val acc = (-config.stiffness * displacement - config.damping * initialVelocity) / config.mass
            val settled = abs(displacement) <= config.restDisplacementThreshold &&
                abs(initialVelocity) <= config.restVelocityThreshold
            return SpringSample(
                position = if (settled) targetPosition else initialPosition,
                velocity = if (settled) 0f else initialVelocity,
                acceleration = if (settled) 0f else acc,
                isSettled = settled,
            )
        }

        val x0 = (initialPosition - targetPosition).toDouble()
        val v0 = initialVelocity.toDouble()
        val t = timeSeconds.toDouble()
        val m = config.mass.toDouble()
        val k = config.stiffness.toDouble()
        val c = config.damping.toDouble()
        val omegaN = sqrt(k / m)
        val zeta = c / (2.0 * sqrt(k * m))

        val displacement: Double
        val velocity: Double

        when {
            abs(zeta - 1.0) < 1e-4 -> {
                // Critically damped: x(t) = e^(-w*t) * (A + B*t)
                val decay = exp(-omegaN * t)
                val a = x0
                val b = v0 + omegaN * x0
                displacement = decay * (a + b * t)
                velocity = decay * (b - omegaN * (a + b * t))
            }

            zeta < 1.0 -> {
                // Underdamped: x(t) = e^(-zeta*w*t) * (A*cos(wd*t) + B*sin(wd*t))
                val omegaD = omegaN * sqrt(1.0 - zeta * zeta)
                val decay = exp(-zeta * omegaN * t)
                val a = x0
                val b = (v0 + zeta * omegaN * x0) / omegaD
                val cosTerm = cos(omegaD * t)
                val sinTerm = sin(omegaD * t)
                displacement = decay * (a * cosTerm + b * sinTerm)
                velocity = decay * (
                    (-zeta * omegaN * a + omegaD * b) * cosTerm +
                        (-zeta * omegaN * b - omegaD * a) * sinTerm
                    )
            }

            else -> {
                // Overdamped: x(t) = c1*e^(r1*t) + c2*e^(r2*t)
                val radical = sqrt(zeta * zeta - 1.0)
                val r1 = omegaN * (-zeta + radical)
                val r2 = omegaN * (-zeta - radical)
                val denom = r1 - r2
                val c1 = (v0 - r2 * x0) / denom
                val c2 = (r1 * x0 - v0) / denom
                val e1 = exp(r1 * t)
                val e2 = exp(r2 * t)
                displacement = c1 * e1 + c2 * e2
                velocity = c1 * r1 * e1 + c2 * r2 * e2
            }
        }

        val pos = targetPosition + displacement.toFloat()
        val vel = velocity.toFloat()
        val acc = ((-k * displacement - c * velocity) / m).toFloat()
        val settled = abs(displacement.toFloat()) <= config.restDisplacementThreshold &&
            abs(vel) <= config.restVelocityThreshold

        return if (settled) {
            SpringSample(
                position = targetPosition,
                velocity = 0f,
                acceleration = 0f,
                isSettled = true,
            )
        } else {
            SpringSample(
                position = pos,
                velocity = vel,
                acceleration = acc,
                isSettled = false,
            )
        }
    }

    /**
     * Generates evenly sampled displacement & velocity curve points for real-time physics
     * graphing and automated verification tests.
     */
    fun sampleTrajectory(
        config: SpringConfig,
        initialPosition: Float = 0f,
        targetPosition: Float = 1f,
        initialVelocity: Float = 0f,
        durationSeconds: Float = 1.15f,
        steps: Int = 96,
    ): List<SpringTrajectoryPoint> {
        val safeSteps = steps.coerceIn(8, 512)
        val safeDuration = durationSeconds.coerceIn(0.1f, 5f)
        return List(safeSteps + 1) { index ->
            val t = (index.toFloat() / safeSteps.toFloat()) * safeDuration
            val sample = evaluateStep(
                initialPosition = initialPosition,
                targetPosition = targetPosition,
                initialVelocity = initialVelocity,
                timeSeconds = t,
                config = config,
            )
            SpringTrajectoryPoint(
                timeSeconds = t,
                position = sample.position,
                velocity = sample.velocity,
            )
        }
    }

    /**
     * Converts pixel-per-second fling velocity into a normalized spring initial velocity
     * bounded so extreme flings feel energetic without destabilizing layout geometry.
     */
    fun normalizeInitialVelocity(
        velocityPxPerSec: Float,
        distancePx: Float,
        maxNormalized: Float = 18f,
    ): Float {
        if (abs(distancePx) < 1f) return 0f
        return (velocityPxPerSec / abs(distancePx)).coerceIn(-maxNormalized, maxNormalized)
    }

    /**
     * Computes a physically paced cascade delay for staggered entrance items using
     * natural frequency scaling so snappier springs cascade faster than heavy springs.
     */
    fun cascadeDelayMs(
        index: Int,
        config: SpringConfig = SpringTokens.Smooth,
        maxDelayMs: Int = 220,
    ): Int {
        if (index <= 0 || maxDelayMs <= 0) return 0
        val paceFactor = (config.responseSeconds / 0.36f).coerceIn(0.55f, 1.5f)
        val scaledMax = (maxDelayMs * paceFactor).toInt().coerceIn(40, 320)
        val decay = 0.36
        val progress = 1.0 - exp(-index * decay)
        return (scaledMax * progress).toInt().coerceIn(0, scaledMax)
    }
}

/**
 * Stateful 1D analytical spring animator supporting seamless mid-flight retargeting.
 * Calling [retarget] while the spring is in motion preserves the exact instantaneous position
 * and velocity so animations never snap, stutter, or lose momentum when interrupted.
 */
class SpringAnimatorState(
    initialValue: Float,
    config: SpringConfig = SpringTokens.Smooth,
) {
    var config: SpringConfig = config
        private set

    private var segmentInitialPosition: Float = initialValue
    private var segmentInitialVelocity: Float = 0f
    private var targetPosition: Float = initialValue
    private var elapsedSegmentSeconds: Float = 0f

    var value: Float = initialValue
        private set

    var velocity: Float = 0f
        private set

    var isSettled: Boolean = true
        private set

    val target: Float
        get() = targetPosition

    fun snapTo(newValue: Float) {
        segmentInitialPosition = newValue
        segmentInitialVelocity = 0f
        targetPosition = newValue
        elapsedSegmentSeconds = 0f
        value = newValue
        velocity = 0f
        isSettled = true
    }

    fun updateConfig(newConfig: SpringConfig) {
        if (newConfig == config) return
        // Preserve current kinematics when tuning spring parameters mid-flight
        segmentInitialPosition = value
        segmentInitialVelocity = velocity
        elapsedSegmentSeconds = 0f
        config = newConfig
        isSettled = abs(value - targetPosition) <= config.restDisplacementThreshold &&
            abs(velocity) <= config.restVelocityThreshold
    }

    /**
     * Retargets the spring seamlessly from its current instantaneous position and velocity.
     */
    fun retarget(
        newTarget: Float,
        injectedVelocity: Float? = null,
        newConfig: SpringConfig = config,
    ) {
        segmentInitialPosition = value
        segmentInitialVelocity = injectedVelocity ?: velocity
        targetPosition = newTarget
        elapsedSegmentSeconds = 0f
        config = newConfig
        isSettled = abs(value - newTarget) <= config.restDisplacementThreshold &&
            abs(segmentInitialVelocity) <= config.restVelocityThreshold
    }

    /**
     * Injects a tactile impulse (instantaneous velocity kick) without changing target,
     * ideal for subtle bounce acknowledgments on tap or boundary contact.
     */
    fun impulse(deltaVelocity: Float) {
        segmentInitialPosition = value
        segmentInitialVelocity = velocity + deltaVelocity
        elapsedSegmentSeconds = 0f
        isSettled = false
    }

    /**
     * Advances the exact analytical clock by [deltaSeconds] and updates [value], [velocity],
     * and [isSettled]. Safe against large frame drops because evaluation is closed-form.
     */
    fun advanceBy(deltaSeconds: Float): SpringSample {
        if (isSettled) {
            return SpringSample(
                position = targetPosition,
                velocity = 0f,
                acceleration = 0f,
                isSettled = true,
            )
        }
        val clampedDt = max(0f, deltaSeconds).coerceAtMost(0.25f)
        elapsedSegmentSeconds += clampedDt
        val sample = SpringPhysicsSolver.evaluateStep(
            initialPosition = segmentInitialPosition,
            targetPosition = targetPosition,
            initialVelocity = segmentInitialVelocity,
            timeSeconds = elapsedSegmentSeconds,
            config = config,
        )
        value = sample.position
        velocity = sample.velocity
        isSettled = sample.isSettled
        return sample
    }
}

/**
 * Coupled 2D spring kinematics solver for magnetic drag-and-snap elements, floating pucks,
 * interactive cards, and gesture fling settle with independent X/Y velocity preservation.
 */
class Spring2DSolver(
    initialX: Float = 0f,
    initialY: Float = 0f,
    config: SpringConfig = SpringTokens.Bouncy,
) {
    private val axisX = SpringAnimatorState(initialX, config)
    private val axisY = SpringAnimatorState(initialY, config)

    val x: Float get() = axisX.value
    val y: Float get() = axisY.value
    val velocityX: Float get() = axisX.velocity
    val velocityY: Float get() = axisY.velocity
    val targetX: Float get() = axisX.target
    val targetY: Float get() = axisY.target
    val isSettled: Boolean get() = axisX.isSettled && axisY.isSettled

    fun snapTo(x: Float, y: Float) {
        axisX.snapTo(x)
        axisY.snapTo(y)
    }

    fun updateConfig(newConfig: SpringConfig) {
        axisX.updateConfig(newConfig)
        axisY.updateConfig(newConfig)
    }

    fun retarget(
        targetX: Float,
        targetY: Float,
        velocityX: Float? = null,
        velocityY: Float? = null,
        config: SpringConfig = axisX.config,
    ) {
        axisX.retarget(targetX, injectedVelocity = velocityX, newConfig = config)
        axisY.retarget(targetY, injectedVelocity = velocityY, newConfig = config)
    }

    fun impulse(deltaVx: Float, deltaVy: Float) {
        axisX.impulse(deltaVx)
        axisY.impulse(deltaVy)
    }

    fun advanceBy(deltaSeconds: Float): Boolean {
        axisX.advanceBy(deltaSeconds)
        axisY.advanceBy(deltaSeconds)
        return isSettled
    }

    /**
     * Estimates decay landing point from a 2D fling velocity using Apple's logarithmic
     * deceleration constant so gesture releases can snap to the nearest target anchor.
     */
    fun projectLandingPoint(
        velocityPxX: Float,
        velocityPxY: Float,
        decelerationRate: Float = 0.996f,
    ): Pair<Float, Float> {
        val projectedX = x + FluidPhysicsEngine.projectDecayOffset(velocityPxX, decelerationRate)
        val projectedY = y + FluidPhysicsEngine.projectDecayOffset(velocityPxY, decelerationRate)
        return projectedX to projectedY
    }

    /**
     * Computes instantaneous speed magnitude in units/sec for velocity-driven squash/stretch.
     */
    fun speedMagnitude(): Float = sqrt(velocityX * velocityX + velocityY * velocityY)

    /**
     * Computes damping energy decay indicator in [0..1] for subtle ambient glow intensity.
     */
    fun kineticIntensity(referenceSpeed: Float = 900f): Float {
        if (referenceSpeed <= 0f) return 0f
        return (ln(1.0 + (speedMagnitude() / referenceSpeed).toDouble()) / ln(2.0))
            .toFloat()
            .coerceIn(0f, 1f)
    }
}
