package com.example

import com.example.domain.motion.Spring2DSolver
import com.example.domain.motion.SpringAnimatorState
import com.example.domain.motion.SpringConfig
import com.example.domain.motion.SpringPhysicsSolver
import com.example.domain.motion.SpringRegime
import com.example.domain.motion.SpringTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

class SpringPhysicsSolverTest {

    @Test
    fun underdampedSpring_overshootsMatchingClosedFormTheory() {
        val config = SpringConfig.fromResponse(responseSeconds = 0.40f, dampingRatio = 0.55f)
        assertEquals(SpringRegime.UNDERDAMPED, config.regime)

        val trajectory = SpringPhysicsSolver.sampleTrajectory(
            config = config,
            initialPosition = 0f,
            targetPosition = 1f,
            durationSeconds = 1.6f,
            steps = 320,
        )
        val peak = trajectory.maxOf { it.position }
        val expectedOvershoot = exp(-PI * 0.55 / sqrt(1.0 - 0.55 * 0.55)).toFloat()

        assertTrue("Underdamped spring must overshoot target 1.0", peak > 1.05f)
        assertEquals(1f + expectedOvershoot, peak, 0.015f)
        assertEquals(1f, trajectory.last().position, 0.01f)
    }

    @Test
    fun criticallyDampedSpring_convergesMonotonicallyWithZeroOvershoot() {
        val config = SpringTokens.Smooth
        assertEquals(SpringRegime.CRITICALLY_DAMPED, config.regime)
        assertEquals(0f, config.overshootPercent, 0.001f)

        val trajectory = SpringPhysicsSolver.sampleTrajectory(
            config = config,
            initialPosition = 0f,
            targetPosition = 1f,
            durationSeconds = 1.5f,
            steps = 200,
        )
        assertTrue("Critically damped spring must never exceed target", trajectory.all { it.position <= 1.0005f })
        for (i in 1 until trajectory.size) {
            assertTrue(
                "Critically damped step response must be monotonically non-decreasing",
                trajectory[i].position >= trajectory[i - 1].position - 1e-4f,
            )
        }
        assertEquals(1f, trajectory.last().position, 0.005f)
    }

    @Test
    fun overdampedSpring_convergesSlowerThanCriticallyDampedWithZeroOvershoot() {
        val critical = SpringConfig.fromResponse(responseSeconds = 0.40f, dampingRatio = 1.0f)
        val overdamped = SpringConfig.fromResponse(responseSeconds = 0.40f, dampingRatio = 1.45f)
        assertEquals(SpringRegime.OVERDAMPED, overdamped.regime)
        assertEquals(0f, overdamped.overshootPercent, 0.001f)

        val criticalMid = SpringPhysicsSolver.evaluateStep(0f, 1f, 0f, 0.18f, critical)
        val overdampedMid = SpringPhysicsSolver.evaluateStep(0f, 1f, 0f, 0.18f, overdamped)
        assertTrue(
            "Critically damped spring should approach target faster than overdamped spring",
            criticalMid.position > overdampedMid.position,
        )

        val overdampedTrajectory = SpringPhysicsSolver.sampleTrajectory(overdamped, durationSeconds = 2.0f, steps = 160)
        assertTrue(overdampedTrajectory.all { it.position <= 1.0005f })
        assertEquals(1f, overdampedTrajectory.last().position, 0.02f)
    }

    @Test
    fun midFlightRetargeting_preservesExactPositionAndVelocityContinuity() {
        val animator = SpringAnimatorState(initialValue = 0f, config = SpringTokens.Bouncy)
        animator.retarget(newTarget = 100f)

        // Advance mid-flight (60ms in) when velocity is strongly positive
        animator.advanceBy(0.06f)
        val posBeforeRetarget = animator.value
        val velBeforeRetarget = animator.velocity
        assertTrue("Spring must have positive momentum mid-flight", velBeforeRetarget > 200f)
        assertFalse(animator.isSettled)

        // Interrupt mid-flight and reverse target back to 0f
        animator.retarget(newTarget = 0f)
        assertEquals(posBeforeRetarget, animator.value, 1e-4f)
        assertEquals(velBeforeRetarget, animator.velocity, 1e-4f)

        // Immediately after retargeting (4ms later), momentum carries slightly forward before turning back
        animator.advanceBy(0.004f)
        assertTrue("Velocity continuity should carry momentum smoothly through reversal", animator.value > posBeforeRetarget)

        // Eventually settles cleanly at new target 0f
        repeat(180) { animator.advanceBy(0.016f) }
        assertTrue(animator.isSettled)
        assertEquals(0f, animator.value, 0.01f)
    }

    @Test
    fun spring2DSolver_handlesVelocityHandoffAndSettlesCleanly() {
        val solver = Spring2DSolver(initialX = 80f, initialY = -60f, config = SpringTokens.Bouncy)
        solver.retarget(targetX = 0f, targetY = 0f, velocityX = 450f, velocityY = -320f)

        assertFalse(solver.isSettled)
        solver.advanceBy(0.016f)
        assertTrue("Kinetic intensity should be positive while moving", solver.kineticIntensity() > 0f)

        repeat(200) { solver.advanceBy(0.016f) }
        assertTrue(solver.isSettled)
        assertEquals(0f, solver.x, 0.01f)
        assertEquals(0f, solver.y, 0.01f)
        assertEquals(0f, solver.speedMagnitude(), 0.01f)
    }

    @Test
    fun allSpringTokensPresets_produceFiniteBoundedTrajectoriesAndReasonableSettlingTimes() {
        SpringTokens.labPresets.forEach { (name, config) ->
            val pts = SpringPhysicsSolver.sampleTrajectory(config = config, durationSeconds = 1.5f, steps = 80)
            assertEquals("Preset $name start mismatch", 0f, pts.first().position, 1e-4f)
            assertTrue("Preset $name produced NaN/Infinite", pts.all { it.position.isFinite() && it.velocity.isFinite() })
            assertTrue(
                "Preset $name settling time out of bounds: ${config.estimatedSettlingTimeMs}ms",
                config.estimatedSettlingTimeMs in 80..2200,
            )
            assertEquals("Preset $name should converge near 1.0", 1f, pts.last().position, 0.05f)
        }
    }
}
