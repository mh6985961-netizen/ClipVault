package com.example.ui.design

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Procedural Material 3 Expressive geometric shapes.
 * Implements continuous-curvature squircles, organic scalloped "cookie" badges,
 * soft 4-lobe clovers, harmonic morphing blobs, and notched archival cards.
 */

/**
 * Superellipse / continuous-curvature squircle shape (exponent n controls corner fullness).
 */
class ContinuousSquircleShape(
    private val exponent: Float = 3.6f,
    private val samples: Int = 72,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path()
        val halfW = size.width / 2f
        val halfH = size.height / 2f
        val exp = 2f / exponent.coerceIn(2f, 8f)

        for (i in 0..samples) {
            val theta = (2.0 * PI * i) / samples
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()
            val x = halfW + halfW * sign(cosT) * abs(cosT).pow(exp)
            val y = halfH + halfH * sign(sinT) * abs(sinT).pow(exp)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Material 3 Expressive organic scalloped ("Cookie / Sunny") medallion shape
 * built with smooth polar harmonics for active badges, pinned icons, and hero emblems.
 */
class ScallopedMedallionShape(
    private val lobes: Int = 8,
    private val amplitudeFraction: Float = 0.085f,
    private val rotationRadians: Float = 0f,
    private val samples: Int = 96,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxRadius = min(cx, cy)
        val baseRadius = maxRadius * (1f - amplitudeFraction)
        val amp = maxRadius * amplitudeFraction

        for (i in 0..samples) {
            val angle = (2.0 * PI * i) / samples + rotationRadians
            val r = baseRadius + amp * cos(lobes * angle).toFloat()
            val x = cx + r * cos(angle).toFloat()
            val y = cy + r * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Expressive 4-lobe soft clover container shape for featured stat medallions and empty-state icons.
 */
class SoftCloverShape(
    private val amplitudeFraction: Float = 0.11f,
    private val rotationRadians: Float = (PI / 4.0).toFloat(),
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = ScallopedMedallionShape(
        lobes = 4,
        amplitudeFraction = amplitudeFraction,
        rotationRadians = rotationRadians,
        samples = 84,
    ).createOutline(size, layoutDirection, density)
}

/**
 * Smoothly morphs between a rounded squircle (morph = 0f) and an expressive scalloped badge (morph = 1f).
 * Powers Material 3 Expressive stateful shape-morphing buttons and selected toggles.
 */
class MorphingExpressiveBadgeShape(
    private val morphProgress: Float,
    private val lobes: Int = 8,
    private val samples: Int = 84,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val t = morphProgress.coerceIn(0f, 1f)
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val halfW = cx
        val halfH = cy
        val minR = min(halfW, halfH)
        val exp = 2f / 3.8f

        for (i in 0..samples) {
            val theta = (2.0 * PI * i) / samples
            val cosT = cos(theta).toFloat()
            val sinT = sin(theta).toFloat()

            // Squircle point
            val sx = cx + halfW * sign(cosT) * abs(cosT).pow(exp)
            val sy = cy + halfH * sign(sinT) * abs(sinT).pow(exp)

            // Scalloped badge point
            val r = minR * (0.91f + 0.09f * cos(lobes * theta).toFloat())
            val bx = cx + r * cosT
            val by = cy + r * sinT

            val x = sx + (bx - sx) * t
            val y = sy + (by - sy) * t
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Organic harmonic blob shape for decorative atmospheric layers and hero card accents.
 */
class OrganicBlobShape(
    private val phaseRadians: Float = 0f,
    private val samples: Int = 90,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = cx * 0.86f
        val ry = cy * 0.86f

        for (i in 0..samples) {
            val angle = (2.0 * PI * i) / samples
            val harmonic = 1f +
                0.085f * sin(3.0 * angle + phaseRadians).toFloat() +
                0.045f * cos(5.0 * angle - phaseRadians * 1.4).toFloat()
            val x = cx + rx * harmonic * cos(angle).toFloat()
            val y = cy + ry * harmonic * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Tactile archival card shape with subtle side semicircular punch-notches,
 * evoking a curated physical index card for pinned clips and hero banners.
 */
class ArchivalNotchCardShape(
    private val cornerRadius: Dp = 24.dp,
    private val notchRadius: Dp = 7.dp,
    private val notchFractionY: Float = 0.56f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = with(density) {
        val cr = cornerRadius.toPx().coerceAtMost(min(size.width, size.height) / 3f)
        val nr = notchRadius.toPx().coerceAtMost(size.height / 8f)
        val ny = (size.height * notchFractionY).coerceIn(cr + nr + 4f, size.height - cr - nr - 4f)

        val path = Path().apply {
            // Top edge
            moveTo(cr, 0f)
            lineTo(size.width - cr, 0f)
            arcTo(
                rect = Rect(size.width - 2 * cr, 0f, size.width, 2 * cr),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            // Right edge down to notch
            lineTo(size.width, ny - nr)
            arcTo(
                rect = Rect(size.width - nr, ny - nr, size.width + nr, ny + nr),
                startAngleDegrees = -90f,
                sweepAngleDegrees = -180f,
                forceMoveTo = false,
            )
            lineTo(size.width, size.height - cr)
            arcTo(
                rect = Rect(size.width - 2 * cr, size.height - 2 * cr, size.width, size.height),
                startAngleDegrees = 0f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            // Bottom edge
            lineTo(cr, size.height)
            arcTo(
                rect = Rect(0f, size.height - 2 * cr, 2 * cr, size.height),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            // Left edge up to notch
            lineTo(0f, ny + nr)
            arcTo(
                rect = Rect(-nr, ny - nr, nr, ny + nr),
                startAngleDegrees = 90f,
                sweepAngleDegrees = -180f,
                forceMoveTo = false,
            )
            lineTo(0f, cr)
            arcTo(
                rect = Rect(0f, 0f, 2 * cr, 2 * cr),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            close()
        }
        Outline.Generic(path)
    }
}

/**
 * Helper to create a smooth radial path for Canvas decorative emblems.
 */
fun buildScallopPath(
    center: Offset,
    radius: Float,
    lobes: Int = 8,
    amplitudeFraction: Float = 0.09f,
    rotationRadians: Float = 0f,
    samples: Int = 96,
): Path {
    val path = Path()
    val base = radius * (1f - amplitudeFraction)
    val amp = radius * amplitudeFraction
    for (i in 0..samples) {
        val angle = (2.0 * PI * i) / samples + rotationRadians
        val r = base + amp * cos(lobes * angle).toFloat()
        val x = center.x + r * cos(angle).toFloat()
        val y = center.y + r * sin(angle).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
