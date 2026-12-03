package com.example

import com.example.domain.motion.FluidPhysicsEngine
import com.example.domain.motion.FluidPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class FluidPhysicsEngineTest {

    @Test
    fun calibrateSpring_matchesExactHarmonicOscillatorFormula() {
        val response = 0.4f
        val damping = 0.85f
        val calibrated = FluidPhysicsEngine.calibrateSpring(response, damping)
        val expectedStiffness = ((2.0 * PI) / response).let { it * it }.toFloat()

        assertEquals(expectedStiffness, calibrated.stiffness, 0.05f)
        assertEquals(damping, calibrated.dampingRatio, 0.0001f)
    }

    @Test
    fun presets_haveOrderedSpeedCharacteristics() {
        val interactive = FluidPhysicsEngine.calibratePreset(FluidPreset.INTERACTIVE)
        val snappy = FluidPhysicsEngine.calibratePreset(FluidPreset.SNAPPY)
        val smooth = FluidPhysicsEngine.calibratePreset(FluidPreset.SMOOTH)
        val gentle = FluidPhysicsEngine.calibratePreset(FluidPreset.GENTLE)

        assertTrue(interactive.stiffness > snappy.stiffness)
        assertTrue(snappy.stiffness > smooth.stiffness)
        assertTrue(smooth.stiffness > gentle.stiffness)
        assertEquals(1.0f, smooth.dampingRatio, 0.0001f)
    }

    @Test
    fun rubberBandOffset_isMonotonicSymmetricAndAsymptoticallyBounded() {
        val dim = 100f
        val small = FluidPhysicsEngine.rubberBandOffset(10f, dim)
        val medium = FluidPhysicsEngine.rubberBandOffset(100f, dim)
        val huge = FluidPhysicsEngine.rubberBandOffset(5000f, dim)
        val negative = FluidPhysicsEngine.rubberBandOffset(-100f, dim)

        assertTrue(small > 0f && small < 10f)
        assertTrue(medium > small && medium < dim)
        assertTrue(huge > medium && huge < dim)
        assertEquals(-medium, negative, 0.0001f)
        assertEquals(0f, FluidPhysicsEngine.rubberBandOffset(0f, dim), 0.0001f)
    }

    @Test
    fun liquidStretchFactor_preservesAreaAndStaysBounded() {
        val rest = FluidPhysicsEngine.liquidStretchFactor(0f)
        assertEquals(1f, rest.scaleX, 0.0001f)
        assertEquals(1f, rest.scaleY, 0.0001f)

        val mid = FluidPhysicsEngine.liquidStretchFactor(0.6f, maxStretch = 1.20f)
        assertTrue(mid.scaleX > 1f && mid.scaleX <= 1.20f)
        assertTrue(mid.scaleY < 1f)
        // scaleY = 1 / sqrt(scaleX) -> scaleX * scaleY^2 == 1.0
        assertEquals(1f, mid.scaleX * mid.scaleY * mid.scaleY, 0.001f)
    }

    @Test
    fun staggerDelayMs_growsSmoothlyAndRespectsMaxCap() {
        val d0 = FluidPhysicsEngine.staggerDelayMs(0, maxDelayMs = 200)
        val d1 = FluidPhysicsEngine.staggerDelayMs(1, maxDelayMs = 200)
        val d5 = FluidPhysicsEngine.staggerDelayMs(5, maxDelayMs = 200)
        val d50 = FluidPhysicsEngine.staggerDelayMs(50, maxDelayMs = 200)

        assertEquals(0, d0)
        assertTrue(d1 > 0 && d5 > d1)
        assertTrue(d50 <= 200)
    }

    @Test
    fun navigationDirection_computesForwardBackwardAndSame() {
        assertEquals(1, FluidPhysicsEngine.navigationDirection(0, 3))
        assertEquals(-1, FluidPhysicsEngine.navigationDirection(4, 1))
        assertEquals(0, FluidPhysicsEngine.navigationDirection(2, 2))
    }

    @Test
    fun projectDecayOffset_preservesVelocitySignAndMagnitude() {
        val forward = FluidPhysicsEngine.projectDecayOffset(1200f)
        val backward = FluidPhysicsEngine.projectDecayOffset(-1200f)
        assertTrue(forward > 0f)
        assertEquals(-forward, backward, 0.001f)
    }
}
