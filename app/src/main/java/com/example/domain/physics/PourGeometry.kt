package com.example.domain.physics

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Geometry and 4-phase physics constants for the canonical 80 x 220 bottle reference box.
 * Ensures pouring lip locking, physically accurate tilt angles, volume-preserving gravity
 * layering, and normal-offset laminar stream ribbons.
 */
object PourGeometry {
    const val REF_WIDTH = 80f
    const val REF_HEIGHT = 220f

    const val PIVOT_X_RATIO = 0.50f
    const val PIVOT_Y_RATIO = 0.14f

    // Exact inner pouring lip edge coordinates matching the flared glass collar (y=21..31)
    const val RIGHT_LIP_X = 67f
    const val LEFT_LIP_X = 13f
    const val LIP_Y = 26f

    // Glass interior cavity bounds
    const val CAVITY_LEFT = 13f
    const val CAVITY_RIGHT = 67f
    const val CAVITY_TOP = 36f
    const val CAVITY_BOTTOM = 204f

    // Upright liquid fill bounds (small glass neck gap below rim for crisp meniscus)
    const val LIQUID_TOP = 44f
    const val LIQUID_BOTTOM = 204f
    const val LIQUID_HEIGHT = LIQUID_BOTTOM - LIQUID_TOP

    const val APPROACH_DURATION_MS = 240L
    const val POUR_BASE_MS = 260L
    const val POUR_PER_LAYER_MS = 155L
    const val TAPER_DURATION_MS = 130L
    const val RETURN_DURATION_MS = 250L

    fun pourPhaseDurationMs(amount: Int): Long =
        POUR_BASE_MS + amount.coerceAtLeast(1) * POUR_PER_LAYER_MS

    fun totalDurationMs(amount: Int): Long =
        APPROACH_DURATION_MS + pourPhaseDurationMs(amount) + TAPER_DURATION_MS + RETURN_DURATION_MS

    fun easeOutCubic(t: Float): Float {
        val u = 1f - t.coerceIn(0f, 1f)
        return 1f - u * u * u
    }

    fun easeInOutSine(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return (-(cos(PI * c) - 1.0) / 2.0).toFloat()
    }

    fun easeInOutCubic(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return if (c < 0.5f) {
            4f * c * c * c
        } else {
            val k = -2f * c + 2f
            1f - (k * k * k) / 2f
        }
    }

    /**
     * Source tilt angles (degrees magnitude) from fill ratios 0..1 so the liquid actually
     * reaches and pours over the lower glass lip for any starting fill (1/4 to 4/4 full).
     */
    fun tiltAngles(startFill: Float, endFill: Float): Pair<Float, Float> {
        val sf = startFill.coerceIn(0f, 1f)
        val ef = endFill.coerceIn(0f, 1f)
        val absStart = (46f + (1f - sf) * 34f).coerceIn(44f, 80f)
        val rawEnd = 52f + (1f - ef) * 34f
        val absEnd = min(88f, max(absStart + 8f, rawEnd))
        return absStart to absEnd
    }

    /**
     * Stream ribbon widths in px based on rendered bottle width.
     */
    fun streamWidths(bottleWidthPx: Float): Pair<Float, Float> {
        val mouthWidth = (bottleWidthPx * 0.145f).coerceIn(5.5f, 13.0f)
        val impactWidth = mouthWidth * 0.80f
        return mouthWidth to impactWidth
    }

    /**
     * Choose visually natural pour direction using actual rendered stage positions
     * and safe edge clamping so tilted bottles stay fully visible on screen.
     */
    fun resolvePourRight(
        srcTopLeft: Offset,
        dstTopLeft: Offset,
        bottleWidth: Float,
        stageWidth: Float
    ): Boolean {
        val dx = dstTopLeft.x - srcTopLeft.x
        var pourRight = when {
            dx > 4f -> true
            dx < -4f -> false
            else -> dstTopLeft.x + bottleWidth * 0.5f >= stageWidth * 0.5f
        }
        val edgeMargin = bottleWidth * 1.1f
        if (pourRight && dstTopLeft.x < edgeMargin) {
            pourRight = false
        } else if (!pourRight && dstTopLeft.x + bottleWidth > stageWidth - edgeMargin) {
            pourRight = true
        }
        return pourRight
    }

    /**
     * World-space position of the bottle's lower pouring lip after placing the bottle's
     * unrotated top-left at (posX, posY) and rotating clockwise by tiltDeg around its pivot.
     */
    fun lipWorldPosition(
        posX: Float,
        posY: Float,
        bottleWidth: Float,
        bottleHeight: Float,
        tiltDeg: Float,
        pourRight: Boolean
    ): Offset {
        val sx = bottleWidth / REF_WIDTH
        val sy = bottleHeight / REF_HEIGHT
        val pivotX = bottleWidth * PIVOT_X_RATIO
        val pivotY = bottleHeight * PIVOT_Y_RATIO
        val lipLocalX = (if (pourRight) RIGHT_LIP_X else LEFT_LIP_X) * sx
        val lipLocalY = LIP_Y * sy
        val dx = lipLocalX - pivotX
        val dy = lipLocalY - pivotY
        val rad = Math.toRadians(tiltDeg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val rotX = dx * c - dy * s
        val rotY = dx * s + dy * c
        return Offset(posX + pivotX + rotX, posY + pivotY + rotY)
    }

    /**
     * Target unrotated top-left for the source bottle so its tilted lower pouring lip
     * hovers cleanly above the destination bottle mouth.
     */
    fun hoverTopLeft(
        dstTopLeft: Offset,
        bottleWidth: Float,
        bottleHeight: Float,
        tiltDeg: Float,
        pourRight: Boolean
    ): Offset {
        val hoverLift = max(18f, 0.14f * bottleHeight)
        val xOffset = if (pourRight) -0.14f * bottleWidth else 0.14f * bottleWidth
        val targetLip = Offset(
            x = dstTopLeft.x + bottleWidth * 0.5f + xOffset,
            y = dstTopLeft.y + (LIP_Y * (bottleHeight / REF_HEIGHT)) - hoverLift
        )
        val lipAtOrigin = lipWorldPosition(0f, 0f, bottleWidth, bottleHeight, tiltDeg, pourRight)
        return Offset(
            x = targetLip.x - lipAtOrigin.x,
            y = targetLip.y - lipAtOrigin.y
        )
    }

    /**
     * World-space Y coordinate of the live upright liquid surface inside a bottle cavity.
     */
    fun liquidSurfaceY(topLeftY: Float, bottleHeight: Float, fillRatio: Float): Float {
        val sy = bottleHeight / REF_HEIGHT
        val clamped = fillRatio.coerceIn(0f, 1f)
        val localY = LIQUID_BOTTOM - clamped * LIQUID_HEIGHT
        return topLeftY + localY * sy
    }

    /**
     * Sample a quadratic Bézier curve at parameter t in [0..1].
     */
    fun quadBezier(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
        val u = 1f - t
        return Offset(
            x = u * u * p0.x + 2f * u * t * p1.x + t * t * p2.x,
            y = u * u * p0.y + 2f * u * t * p1.y + t * t * p2.y
        )
    }

    /**
     * Unit normal perpendicular to the quadratic Bézier tangent at parameter t.
     */
    fun quadBezierNormal(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
        val u = 1f - t
        val tx = 2f * u * (p1.x - p0.x) + 2f * t * (p2.x - p1.x)
        val ty = 2f * u * (p1.y - p0.y) + 2f * t * (p2.y - p1.y)
        val len = hypot(tx, ty)
        return if (len > 1e-4f) Offset(-ty / len, tx / len) else Offset(1f, 0f)
    }
}

data class ActivePourAnim(
    val fromIndex: Int,
    val toIndex: Int,
    val colorIndex: Int,
    val amount: Int,
    val startSrcFill: Float,
    val endSrcFill: Float,
    val startDstFill: Float,
    val endDstFill: Float,
    val initialLiftOffsetPx: Float = 0f,
    val animId: Long = System.nanoTime()
)
