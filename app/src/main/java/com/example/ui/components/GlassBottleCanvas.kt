package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.domain.engine.GameConstants
import com.example.domain.engine.LiquidColor
import com.example.domain.engine.LiquidPalette
import com.example.domain.engine.TubeSkin
import com.example.domain.physics.PourGeometry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class TubeSkinPalette(
    val rimColor: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val corkTop: Color,
    val corkBottom: Color,
    val highlightAlpha: Float,
    val facetLines: Boolean = false,
    val frostBands: Boolean = false,
    val labTicks: Boolean = false,
    val roseShimmer: Boolean = false
)

fun skinPalette(skin: TubeSkin, isDark: Boolean): TubeSkinPalette = when (skin) {
    TubeSkin.CLASSIC -> TubeSkinPalette(
        rimColor = if (isDark) Color(0xA6C6E2FF) else Color(0xD44C82B8),
        glassFillTop = if (isDark) Color(0x1EEAF5FF) else Color(0x66FFFFFF),
        glassFillBottom = if (isDark) Color(0x10BBD9F8) else Color(0x3DB9D8F5),
        corkTop = Color(0xFFE5B582),
        corkBottom = Color(0xFFAA7241),
        highlightAlpha = if (isDark) 0.26f else 0.50f
    )
    TubeSkin.FROST -> TubeSkinPalette(
        rimColor = if (isDark) Color(0xBB56C7D8) else Color(0xCC2C8B9E),
        glassFillTop = if (isDark) Color(0x2882E3F0) else Color(0x66E0F7FA),
        glassFillBottom = if (isDark) Color(0x1A3FA8BA) else Color(0x409AD4DF),
        corkTop = Color(0xFF7ADDC0),
        corkBottom = Color(0xFF3E9E84),
        highlightAlpha = if (isDark) 0.22f else 0.38f,
        frostBands = true
    )
    TubeSkin.CRYSTAL -> TubeSkinPalette(
        rimColor = if (isDark) Color(0xD9E5B147) else Color(0xCCC48A22),
        glassFillTop = if (isDark) Color(0x24FFF0C2) else Color(0x5CFFF7DC),
        glassFillBottom = if (isDark) Color(0x12DCA73A) else Color(0x34EED492),
        corkTop = Color(0xFFF6CB73),
        corkBottom = Color(0xFFC99028),
        highlightAlpha = if (isDark) 0.28f else 0.48f,
        facetLines = true
    )
    TubeSkin.OBSIDIAN -> TubeSkinPalette(
        rimColor = if (isDark) Color(0xCCB9B5FF) else Color(0xD9453F73),
        glassFillTop = if (isDark) Color(0x2E383163) else Color(0x33352E62),
        glassFillBottom = if (isDark) Color(0x3D1C1838) else Color(0x4A26214A),
        corkTop = Color(0xFF9EA2C7),
        corkBottom = Color(0xFF565980),
        highlightAlpha = if (isDark) 0.30f else 0.44f,
        labTicks = true
    )
    TubeSkin.AURORA -> TubeSkinPalette(
        rimColor = if (isDark) Color(0xD9F0A798) else Color(0xD4B56154),
        glassFillTop = if (isDark) Color(0x24FFE0D8) else Color(0x60FFF0EC),
        glassFillBottom = if (isDark) Color(0x1AE08C9C) else Color(0x3AEBC3C9),
        corkTop = Color(0xFFF4B9A6),
        corkBottom = Color(0xFFC06E5B),
        highlightAlpha = if (isDark) 0.29f else 0.50f,
        roseShimmer = true
    )
}

/**
 * Shared unit-normal area-preserving cavity polygon for exact multi-layer gravity leveling.
 * Uses canonical 0..80 x 0..220 space with rounded bottom cap matching the glass inner cavity.
 */
private object CavityVolumeSolver {
    private val polygonX: FloatArray
    private val polygonY: FloatArray
    private val totalArea: Float
    private const val CENTER_X = (PourGeometry.CAVITY_LEFT + PourGeometry.CAVITY_RIGHT) * 0.5f
    private const val CENTER_Y = (PourGeometry.LIQUID_TOP + PourGeometry.LIQUID_BOTTOM) * 0.5f

    init {
        val left = PourGeometry.CAVITY_LEFT
        val right = PourGeometry.CAVITY_RIGHT
        val top = PourGeometry.LIQUID_TOP
        val bottom = PourGeometry.LIQUID_BOTTOM
        val r = (right - left) * 0.5f
        val arcCenterY = bottom - r

        val ptsX = ArrayList<Float>(24)
        val ptsY = ArrayList<Float>(24)
        ptsX.add(left); ptsY.add(top)
        ptsX.add(right); ptsY.add(top)
        // Semicircle bottom from 0 rad (right) to PI rad (left)
        val segs = 16
        for (i in 0..segs) {
            val a = PI * i.toDouble() / segs.toDouble()
            ptsX.add(CENTER_X + r * cos(a).toFloat())
            ptsY.add(arcCenterY + r * sin(a).toFloat())
        }
        polygonX = ptsX.toFloatArray()
        polygonY = ptsY.toFloatArray()
        totalArea = computeArea(polygonX, polygonY, polygonX.size)
    }

    private fun computeArea(xs: FloatArray, ys: FloatArray, n: Int): Float {
        if (n < 3) return 0f
        var sum = 0f
        for (i in 0 until n) {
            val j = (i + 1) % n
            sum += xs[i] * ys[j] - xs[j] * ys[i]
        }
        return abs(sum) * 0.5f
    }

    /**
     * Signed area of the cavity polygon clipped to the half-plane where
     *   (x - cx) * gx + (y - cy) * gy >= threshold
     * (i.e. all points LOWER than threshold along gravity direction (gx, gy)).
     */
    private fun areaBelow(gx: Float, gy: Float, threshold: Float): Float {
        val n = polygonX.size
        // Max output vertices after single half-plane clip is n + 1
        val outX = FloatArray(n + 2)
        val outY = FloatArray(n + 2)
        var outCount = 0

        var prevX = polygonX[n - 1]
        var prevY = polygonY[n - 1]
        var prevD = (prevX - CENTER_X) * gx + (prevY - CENTER_Y) * gy - threshold

        for (i in 0 until n) {
            val curX = polygonX[i]
            val curY = polygonY[i]
            val curD = (curX - CENTER_X) * gx + (curY - CENTER_Y) * gy - threshold
            val curIn = curD >= 0f
            val prevIn = prevD >= 0f
            if (curIn != prevIn) {
                val t = prevD / (prevD - curD)
                outX[outCount] = prevX + (curX - prevX) * t
                outY[outCount] = prevY + (curY - prevY) * t
                outCount++
            }
            if (curIn) {
                outX[outCount] = curX
                outY[outCount] = curY
                outCount++
            }
            prevX = curX
            prevY = curY
            prevD = curD
        }
        return computeArea(outX, outY, outCount)
    }

    /**
     * Solve threshold h such that areaBelow(gx, gy, h) == targetFraction * totalArea.
     */
    fun solveLevel(gx: Float, gy: Float, targetFraction: Float): Float {
        val f = targetFraction.coerceIn(0f, 1f)
        var minP = Float.POSITIVE_INFINITY
        var maxP = Float.NEGATIVE_INFINITY
        for (i in polygonX.indices) {
            val p = (polygonX[i] - CENTER_X) * gx + (polygonY[i] - CENTER_Y) * gy
            if (p < minP) minP = p
            if (p > maxP) maxP = p
        }
        if (f <= 0f) return maxP
        if (f >= 1f) return minP
        val targetArea = f * totalArea
        var lo = minP
        var hi = maxP
        repeat(14) {
            val mid = (lo + hi) * 0.5f
            if (areaBelow(gx, gy, mid) > targetArea) {
                lo = mid // need smaller area -> raise threshold toward gravity bottom
            } else {
                hi = mid
            }
        }
        return (lo + hi) * 0.5f
    }

    /**
     * Build a large quad in canonical (0..80, 0..220) space covering the half-plane
     * from gravity threshold `hTop` down to infinity (plus an optional `hBottom` ceiling),
     * scaled to canvas px.
     */
    fun buildSlabPath(
        gx: Float,
        gy: Float,
        hTop: Float,
        hBottom: Float,
        sx: Float,
        sy: Float
    ): Path {
        // Tangent perpendicular to gravity (horizontal in world coordinates)
        val tx = -gy
        val ty = gx
        val span = 320f
        val p1x = CENTER_X + gx * hTop - tx * span
        val p1y = CENTER_Y + gy * hTop - ty * span
        val p2x = CENTER_X + gx * hTop + tx * span
        val p2y = CENTER_Y + gy * hTop + ty * span
        val p3x = CENTER_X + gx * hBottom + tx * span
        val p3y = CENTER_Y + gy * hBottom + ty * span
        val p4x = CENTER_X + gx * hBottom - tx * span
        val p4y = CENTER_Y + gy * hBottom - ty * span
        return Path().apply {
            moveTo(p1x * sx, p1y * sy)
            lineTo(p2x * sx, p2y * sy)
            lineTo(p3x * sx, p3y * sy)
            lineTo(p4x * sx, p4y * sy)
            close()
        }
    }

    fun surfaceLineEndpoints(gx: Float, gy: Float, h: Float, sx: Float, sy: Float): Pair<Offset, Offset> {
        val tx = -gy
        val ty = gx
        val span = 200f
        return Offset(
            (CENTER_X + gx * h - tx * span) * sx,
            (CENTER_Y + gy * h - ty * span) * sy
        ) to Offset(
            (CENTER_X + gx * h + tx * span) * sx,
            (CENTER_Y + gy * h + ty * span) * sy
        )
    }
}

/**
 * Shared high-fidelity glass bottle renderer matching canonical 80x220 PourGeometry coordinates.
 * Handles:
 *  - Exact multi-layer volume-preserving gravity leveling when tilted (zero color loss, zero jump!)
 *  - Draining across multiple top layers (`drainedUnits`)
 *  - Seamless merging of incoming matching color liquid on the destination bottle
 *  - Colorblind Unicode symbols on every layer
 *  - Tube skins (`classic`, `frost`, `crystal`)
 *  - Completed cork seal with checkmark badge strictly ON TOP of the cork
 */
fun DrawScope.drawGlassBottle(
    layers: List<Int>,
    capacity: Int = GameConstants.BOTTLE_CAPACITY,
    skin: TubeSkin,
    liquidPalette: LiquidPalette = LiquidPalette.CLASSIC,
    isDark: Boolean,
    isSelected: Boolean,
    isHintSource: Boolean,
    isHintTarget: Boolean,
    isCompleted: Boolean,
    corkProgress: Float,
    completionFlash: Float,
    colorblindMode: Boolean,
    worldTiltDeg: Float = 0f,
    drainedUnits: Float = 0f, // Total units drained from top of stack (0..amount, works for 1..4 layers!)
    incomingColor: Int = -1,
    incomingFillFraction: Float = 0f,
    hintPulse: Float = 0.5f,
    widthPx: Float = size.width,
    heightPx: Float = size.height
) {
    val sx = widthPx / PourGeometry.REF_WIDTH
    val sy = heightPx / PourGeometry.REF_HEIGHT
    val pal = skinPalette(skin, isDark)

    val outerLeft = 9f * sx
    val outerRight = 71f * sx
    val outerTop = 30f * sy
    val outerBottom = 211f * sy
    val outerWidth = outerRight - outerLeft
    val outerRadius = outerWidth * 0.5f

    val innerLeft = PourGeometry.CAVITY_LEFT * sx
    val innerRight = PourGeometry.CAVITY_RIGHT * sx
    val innerTop = PourGeometry.CAVITY_TOP * sy
    val innerBottom = PourGeometry.CAVITY_BOTTOM * sy
    val innerWidth = innerRight - innerLeft
    val innerRadius = innerWidth * 0.5f

    // 2. Glass silhouette paths
    val innerPath = Path().apply {
        moveTo(innerLeft, innerTop)
        lineTo(innerRight, innerTop)
        lineTo(innerRight, innerBottom - innerRadius)
        arcTo(
            rect = Rect(innerLeft, innerBottom - innerRadius * 2f, innerRight, innerBottom),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 180f,
            forceMoveTo = false
        )
        close()
    }

    val outerPath = Path().apply {
        moveTo(outerLeft, outerTop)
        lineTo(outerRight, outerTop)
        lineTo(outerRight, outerBottom - outerRadius)
        arcTo(
            rect = Rect(outerLeft, outerBottom - outerRadius * 2f, outerRight, outerBottom),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 180f,
            forceMoveTo = false
        )
        close()
    }

    drawPath(
        path = outerPath,
        brush = Brush.verticalGradient(
            colors = listOf(pal.glassFillTop, pal.glassFillBottom),
            startY = outerTop,
            endY = outerBottom
        )
    )

    // 3. Build effective merged layer stack (draining cleanly across multiple top layers!)
    val effectiveLayers = ArrayList<Pair<Int, Float>>(layers.size + 1)
    for (c in layers) {
        if (effectiveLayers.isNotEmpty() && effectiveLayers.last().first == c) {
            val last = effectiveLayers.last()
            effectiveLayers[effectiveLayers.lastIndex] = last.first to (last.second + 1f)
        } else {
            effectiveLayers.add(c to 1f)
        }
    }

    // Drain smoothly from the top across any number of layers (1, 2, 3, or 4!)
    var remainingDrain = drainedUnits.coerceAtLeast(0f)
    while (remainingDrain > 0.0001f && effectiveLayers.isNotEmpty()) {
        val last = effectiveLayers.last()
        if (last.second <= remainingDrain) {
            remainingDrain -= last.second
            effectiveLayers.removeAt(effectiveLayers.lastIndex)
        } else {
            effectiveLayers[effectiveLayers.lastIndex] = last.first to (last.second - remainingDrain)
            remainingDrain = 0f
        }
    }

    // Seamlessly merge incoming liquid onto top matching color layer (no seam line!)
    if (incomingColor >= 0 && incomingFillFraction > 0.005f) {
        if (effectiveLayers.isNotEmpty() && effectiveLayers.last().first == incomingColor) {
            val last = effectiveLayers.last()
            effectiveLayers[effectiveLayers.lastIndex] = last.first to (last.second + incomingFillFraction)
        } else {
            effectiveLayers.add(incomingColor to incomingFillFraction)
        }
    }

    // 4. Draw liquid layers inside clipped cavity
    if (effectiveLayers.isNotEmpty()) {
        val liquidTopPx = PourGeometry.LIQUID_TOP * sy
        val liquidBottomPx = PourGeometry.LIQUID_BOTTOM * sy
        val slotHeight = (liquidBottomPx - liquidTopPx) / capacity.toFloat()

        clipPath(innerPath) {
            if (abs(worldTiltDeg) > 0.5f) {
                // Exact volume-preserving multi-layer gravity-leveled rendering
                val rad = Math.toRadians(worldTiltDeg.toDouble())
                val gx = sin(rad).toFloat()
                val gy = cos(rad).toFloat()

                // Solve cumulative fill thresholds bottom -> top
                var cumUnits = 0f
                val maxH = CavityVolumeSolver.solveLevel(gx, gy, 0f) + 8f
                var prevH = maxH
                for (idx in effectiveLayers.indices) {
                    val (colorIdx, units) = effectiveLayers[idx]
                    val sw = liquidPalette.swatch(colorIdx)
                    cumUnits += units
                    val topFrac = (cumUnits / capacity.toFloat()).coerceIn(0f, 1f)
                    val topH = CavityVolumeSolver.solveLevel(gx, gy, topFrac)
                    val slabPath = CavityVolumeSolver.buildSlabPath(gx, gy, topH, prevH + 1.5f, sx, sy)
                    drawPath(
                        path = slabPath,
                        color = sw.hex
                    )
                    // Subtle separation line between distinct colors or calm surface meniscus on top
                    val (sStart, sEnd) = CavityVolumeSolver.surfaceLineEndpoints(gx, gy, topH, sx, sy)
                    val isTop = idx == effectiveLayers.lastIndex
                    drawLine(
                        color = if (isTop) sw.lightHex.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.14f),
                        start = sStart,
                        end = sEnd,
                        strokeWidth = (if (isTop) 2.0f else 1.0f) * sy
                    )
                    prevH = topH
                }
            } else {
                // Normal upright stacked liquid layers (vibrant smooth horizontal segments)
                var cursorBottom = liquidBottomPx
                for (idx in effectiveLayers.indices) {
                    val (colorIdx, unitCount) = effectiveLayers[idx]
                    val lc = LiquidColor.byIndex(colorIdx)
                    val sw = liquidPalette.swatch(colorIdx)
                    val h = unitCount * slotHeight
                    val topY = cursorBottom - h
                    val isTop = idx == effectiveLayers.lastIndex

                    // Clean vibrant liquid fill
                    drawRect(
                        color = sw.hex,
                        topLeft = Offset(innerLeft, topY),
                        size = Size(innerWidth, h + 1f)
                    )

                    // Subtle cylindrical glass depth shading (richer sides, luminous inner center)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                sw.deepHex.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent,
                                sw.deepHex.copy(alpha = 0.16f)
                            ),
                            startX = innerLeft,
                            endX = innerRight
                        ),
                        topLeft = Offset(innerLeft, topY),
                        size = Size(innerWidth, h + 1f)
                    )

                    if (isTop) {
                        // Smooth curved liquid top surface meniscus with crisp highlight ring
                        drawOval(
                            color = sw.lightHex.copy(alpha = 0.80f),
                            topLeft = Offset(innerLeft, topY - 3.8f * sy),
                            size = Size(innerWidth, 7.6f * sy)
                        )
                        drawOval(
                            color = Color.White.copy(alpha = 0.36f),
                            topLeft = Offset(innerLeft + innerWidth * 0.14f, topY - 2.3f * sy),
                            size = Size(innerWidth * 0.72f, 3.6f * sy)
                        )
                    } else {
                        // Soft clean separation between horizontal liquid segments
                        drawLine(
                            color = Color.Black.copy(alpha = 0.09f),
                            start = Offset(innerLeft, topY),
                            end = Offset(innerRight, topY),
                            strokeWidth = 0.9f * sy
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.22f),
                            start = Offset(innerLeft, topY + 1.0f * sy),
                            end = Offset(innerRight, topY + 1.0f * sy),
                            strokeWidth = 0.8f * sy
                        )
                    }

                    // Colorblind accessibility symbols (one glyph per unit layer inside this merged band)
                    if (colorblindMode && slotHeight >= 14f * sy) {
                        val wholeSlots = unitCount.toInt().coerceAtLeast(1)
                        val stepH = h / wholeSlots.toFloat()
                        drawContext.canvas.nativeCanvas.apply {
                            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = sw.textOnColor.toArgb()
                                textSize = (minOf(innerWidth, slotHeight) * 0.48f).coerceIn(10f, 32f)
                                textAlign = Paint.Align.CENTER
                                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                            }
                            for (u in 0 until wholeSlots) {
                                val cellTop = cursorBottom - (u + 1) * stepH
                                val cellBot = cursorBottom - u * stepH
                                val cy = (cellTop + cellBot) * 0.5f - (paint.descent() + paint.ascent()) * 0.5f
                                drawText(lc.symbol, (innerLeft + innerRight) * 0.5f, cy, paint)
                            }
                        }
                    }

                    cursorBottom = topY
                }
            }
        }
    }

    // 5. Realistic transparent glass reflections inside outer cylinder
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = pal.highlightAlpha),
                Color.White.copy(alpha = pal.highlightAlpha * 0.26f),
                Color.White.copy(alpha = pal.highlightAlpha * 0.62f)
            ),
            startY = outerTop + 10f * sy,
            endY = outerBottom - outerRadius
        ),
        start = Offset(outerLeft + 6.5f * sx, outerTop + 12f * sy),
        end = Offset(outerLeft + 6.5f * sx, outerBottom - outerRadius * 0.90f),
        strokeWidth = 4.2f * sx,
        cap = StrokeCap.Round
    )
    // Secondary crisp specular streak on the left glass shoulder
    drawLine(
        color = Color.White.copy(alpha = pal.highlightAlpha * 0.78f),
        start = Offset(outerLeft + 11.5f * sx, outerTop + 14f * sy),
        end = Offset(outerLeft + 11.5f * sx, outerTop + 36f * sy),
        strokeWidth = 1.6f * sx,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White.copy(alpha = pal.highlightAlpha * 0.56f),
        start = Offset(outerRight - 5.5f * sx, outerTop + 16f * sy),
        end = Offset(outerRight - 5.5f * sx, outerBottom - outerRadius * 1.05f),
        strokeWidth = 1.9f * sx,
        cap = StrokeCap.Round
    )

    // Subtle thick glass base refraction arc inside the rounded bottom
    drawArc(
        color = Color.White.copy(alpha = if (isDark) 0.20f else 0.54f),
        startAngle = 24f,
        sweepAngle = 132f,
        useCenter = false,
        topLeft = Offset(outerLeft + 4.5f * sx, outerBottom - outerRadius * 2f + 4.5f * sy),
        size = Size(outerWidth - 9f * sx, outerRadius * 2f - 9f * sy),
        style = Stroke(width = 2.6f * sx, cap = StrokeCap.Round)
    )

    // Smooth glass walls & subtle rim highlight (plus glowing pulsing halo during Hint)
    val rimColor = when {
        isHintSource -> Color(0xFFF59E0B)
        isHintTarget -> Color(0xFF10B981)
        else -> pal.rimColor
    }
    val isHinted = isHintSource || isHintTarget
    val rimWidth = (if (isHinted) 3.4f else 1.9f) * sx

    if (isHinted) {
        val pulseAlpha = 0.34f + hintPulse * 0.36f
        val haloColor = if (isHintSource) Color(0xFFFFC928) else Color(0xFF28E09B)
        drawPath(
            path = outerPath,
            color = haloColor.copy(alpha = pulseAlpha),
            style = Stroke(width = (8.5f + hintPulse * 3.5f) * sx, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
    }

    drawPath(
        path = outerPath,
        color = rimColor,
        style = Stroke(width = rimWidth, join = StrokeJoin.Round, cap = StrokeCap.Round)
    )
    drawPath(
        path = outerPath,
        color = Color.White.copy(alpha = if (isDark) 0.18f else 0.56f),
        style = Stroke(width = 0.85f * sx, join = StrokeJoin.Round, cap = StrokeCap.Round)
    )

    // Flared borosilicate lip collar with elliptical hollow mouth & glossy rim reflection
    val lipLeft = 5.5f * sx
    val lipWidth = 69f * sx
    val lipTop = 20.5f * sy
    val lipHeight = 10.5f * sy
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.30f else 0.82f),
                pal.glassFillBottom.copy(alpha = if (isDark) 0.24f else 0.52f)
            ),
            startY = lipTop,
            endY = lipTop + lipHeight
        ),
        topLeft = Offset(lipLeft, lipTop),
        size = Size(lipWidth, lipHeight),
        cornerRadius = CornerRadius(lipHeight * 0.5f, lipHeight * 0.5f)
    )
    // Inner hollow rim ellipse when bottle is uncorked
    if (!isCompleted || corkProgress < 0.25f) {
        drawOval(
            color = if (isDark) Color(0x28040C1C) else Color(0x223B72A8),
            topLeft = Offset(innerLeft + 1f * sx, lipTop + 2.2f * sy),
            size = Size(innerWidth - 2f * sx, 4.4f * sy)
        )
    }
    drawRoundRect(
        color = rimColor,
        topLeft = Offset(lipLeft, lipTop),
        size = Size(lipWidth, lipHeight),
        cornerRadius = CornerRadius(lipHeight * 0.5f, lipHeight * 0.5f),
        style = Stroke(width = rimWidth * 0.85f)
    )
    // Crisp specular highlight dot along left collar lip
    drawLine(
        color = Color.White.copy(alpha = if (isDark) 0.42f else 0.88f),
        start = Offset(lipLeft + 8f * sx, lipTop + 2.6f * sy),
        end = Offset(lipLeft + 26f * sx, lipTop + 2.6f * sy),
        strokeWidth = 1.6f * sy,
        cap = StrokeCap.Round
    )

    if (pal.facetLines) {
        val facetColor = Color(0xFFFFE59E).copy(alpha = 0.30f)
        drawLine(
            color = facetColor,
            start = Offset(outerLeft + 2f * sx, outerTop + 42f * sy),
            end = Offset(outerRight - 2f * sx, outerTop + 76f * sy),
            strokeWidth = 1.2f * sx
        )
        drawLine(
            color = facetColor,
            start = Offset(outerLeft + 2f * sx, outerTop + 114f * sy),
            end = Offset(outerRight - 2f * sx, outerTop + 148f * sy),
            strokeWidth = 1.2f * sx
        )
    }

    if (pal.frostBands) {
        val bandCol = if (isDark) Color(0x389CF1FA) else Color(0x45FFFFFF)
        drawLine(
            color = bandCol,
            start = Offset(outerLeft + 3f * sx, outerTop + 10f * sy),
            end = Offset(outerRight - 3f * sx, outerTop + 10f * sy),
            strokeWidth = 2.6f * sy
        )
        drawLine(
            color = bandCol.copy(alpha = bandCol.alpha * 0.72f),
            start = Offset(outerLeft + 3f * sx, outerTop + 16f * sy),
            end = Offset(outerRight - 3f * sx, outerTop + 16f * sy),
            strokeWidth = 1.4f * sy
        )
    }

    if (pal.labTicks) {
        val tickColor = if (isDark) Color(0x88D2CEFF) else Color(0x884B4578)
        for (slot in 1 until capacity) {
            val yTick = PourGeometry.LIQUID_BOTTOM * sy -
                ((PourGeometry.LIQUID_BOTTOM - PourGeometry.LIQUID_TOP) * sy * slot / capacity.toFloat())
            val len = if (slot % 2 == 0) 9.5f * sx else 5.5f * sx
            drawLine(
                color = tickColor,
                start = Offset(outerRight - 3f * sx - len, yTick),
                end = Offset(outerRight - 3f * sx, yTick),
                strokeWidth = 1.25f * sy,
                cap = StrokeCap.Round
            )
        }
    }

    if (pal.roseShimmer) {
        val shimmer = Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                Color(0x55FFD6CE),
                Color(0x33F694B8),
                Color.Transparent
            ),
            start = Offset(outerLeft, outerTop + 26f * sy),
            end = Offset(outerRight, outerTop + 98f * sy)
        )
        drawLine(
            brush = shimmer,
            start = Offset(outerLeft + 3f * sx, outerTop + 56f * sy),
            end = Offset(outerRight - 3f * sx, outerTop + 34f * sy),
            strokeWidth = 6f * sy,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0x66FFC4B2),
            start = Offset(outerLeft + 3f * sx, outerTop + 8f * sy),
            end = Offset(outerRight - 3f * sx, outerTop + 8f * sy),
            strokeWidth = 1.8f * sy
        )
    }

    // 6. Completed Bottle Cork Seal + Checkmark Badge ON TOP OF THE CORK
    if (isCompleted && corkProgress > 0.01f) {
        val corkW = 46f * sx
        val corkH = 22f * sy
        val corkLeft = (widthPx - corkW) * 0.5f
        val targetCorkTop = 4f * sy
        val startCorkTop = -28f * sy
        val corkTop = startCorkTop + (targetCorkTop - startCorkTop) * corkProgress

        val corkPath = Path().apply {
            moveTo(corkLeft + 2f * sx, corkTop)
            lineTo(corkLeft + corkW - 2f * sx, corkTop)
            lineTo(corkLeft + corkW - 5f * sx, corkTop + corkH)
            lineTo(corkLeft + 5f * sx, corkTop + corkH)
            close()
        }
        drawPath(
            path = corkPath,
            brush = Brush.verticalGradient(
                colors = listOf(pal.corkTop, pal.corkBottom),
                startY = corkTop,
                endY = corkTop + corkH
            )
        )
        drawPath(
            path = corkPath,
            color = Color(0x55000000),
            style = Stroke(width = 1.1f * sx)
        )
        drawLine(
            color = Color(0x38000000),
            start = Offset(corkLeft + 7f * sx, corkTop + corkH * 0.42f),
            end = Offset(corkLeft + corkW - 7f * sx, corkTop + corkH * 0.42f),
            strokeWidth = 1f * sy
        )

        val badgeRadius = (11.5f * sx).coerceIn(8f, 20f)
        val badgeCenter = Offset(widthPx * 0.5f, corkTop + corkH * 0.48f)
        val badgeScale = corkProgress.coerceIn(0f, 1f)
        if (badgeScale > 0.25f) {
            drawCircle(
                color = Color(0xFF0B1020).copy(alpha = 0.26f),
                radius = badgeRadius * badgeScale + 2f,
                center = badgeCenter.copy(y = badgeCenter.y + 1.5f)
            )
            drawCircle(
                color = Color(0xFF2FD4A0),
                radius = badgeRadius * badgeScale,
                center = badgeCenter
            )
            drawCircle(
                color = Color.White,
                radius = badgeRadius * badgeScale,
                center = badgeCenter,
                style = Stroke(width = 1.8f * sx)
            )
            val r = badgeRadius * badgeScale
            val checkPath = Path().apply {
                moveTo(badgeCenter.x - r * 0.44f, badgeCenter.y + r * 0.02f)
                lineTo(badgeCenter.x - r * 0.12f, badgeCenter.y + r * 0.36f)
                lineTo(badgeCenter.x + r * 0.46f, badgeCenter.y - r * 0.32f)
            }
            drawPath(
                path = checkPath,
                color = Color(0xFF07281D),
                style = Stroke(
                    width = (2.6f * sx).coerceAtLeast(1.8f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
