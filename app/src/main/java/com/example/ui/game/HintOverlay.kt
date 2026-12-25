package com.example.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.PoppinsFontFamily
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val HintAmberLight = Color(0xFFFFE169)
private val HintAmberDeep = Color(0xFFF59E0B)
private val HintAmberInk = Color(0xFF331B00)

private val HintGreenLight = Color(0xFF3BE6AB)
private val HintGreenDeep = Color(0xFF0EA371)
private val HintGreenInk = Color(0xFFFFFFFF)

/**
 * Unmistakable non-blocking hint overlay connecting the hinted FROM bottle to the TO bottle
 * with an animated curved dashed arrow and crisp floating step badges.
 */
@Composable
fun HintConnectionOverlay(
    fromPosInStage: Offset,
    toPosInStage: Offset,
    bottleWidthPx: Float,
    bottleHeightPx: Float,
    sourceSelected: Boolean,
    pulse: Float,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val dashOffset = if (reduceMotion) 0f else -pulse * 48f
    val bobPx = if (reduceMotion) 0f else sin(pulse * Math.PI * 2.0).toFloat() * with(density) { 3.5.dp.toPx() }
    val fromBob = if (sourceSelected) 0f else bobPx
    val toBob = if (sourceSelected) bobPx else -bobPx * 0.5f

    val badgeHalfW = with(density) { 26.dp.toPx() }
    val badgeH = with(density) { 22.dp.toPx() }
    val liftPx = with(density) { 18.dp.toPx() }

    val fromCenterX = fromPosInStage.x + bottleWidthPx * 0.5f
    val toCenterX = toPosInStage.x + bottleWidthPx * 0.5f
    val fromAnchorY = (fromPosInStage.y - (if (sourceSelected) liftPx else 0f) + bottleHeightPx * 0.06f).coerceAtLeast(badgeH)
    val toAnchorY = (toPosInStage.y + bottleHeightPx * 0.06f).coerceAtLeast(badgeH)

    Box(modifier = modifier.fillMaxSize()) {
        // Curved dashed directional arrow linking FROM -> TO
        Canvas(modifier = Modifier.fillMaxSize()) {
            val start = Offset(fromCenterX, fromAnchorY - 4.dp.toPx())
            val end = Offset(toCenterX, toAnchorY - 4.dp.toPx())
            val sameRow = kotlin.math.abs(fromPosInStage.y - toPosInStage.y) < bottleHeightPx * 0.35f
            val midX = (start.x + end.x) * 0.5f
            val arcLift = if (sameRow) {
                minOf(56.dp.toPx(), maxOf(26.dp.toPx(), kotlin.math.abs(end.x - start.x) * 0.28f))
            } else {
                20.dp.toPx()
            }
            val controlY = minOf(start.y, end.y) - arcLift
            val control = Offset(midX, controlY.coerceAtLeast(10.dp.toPx()))

            val arrowPath = Path().apply {
                moveTo(start.x, start.y)
                quadraticTo(control.x, control.y, end.x, end.y)
            }

            // Soft white backing stroke for clear contrast against any bottle or backdrop color
            drawPath(
                path = arrowPath,
                color = Color.White.copy(alpha = 0.85f),
                style = Stroke(
                    width = 6.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), dashOffset)
                )
            )
            val accentColor = if (sourceSelected) HintGreenDeep else HintAmberDeep
            drawPath(
                path = arrowPath,
                color = accentColor,
                style = Stroke(
                    width = 3.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), dashOffset)
                )
            )

            // Crisp arrowhead angled cleanly along curve tangent at t = 1
            val tangentAngle = atan2(end.y - control.y, end.x - control.x)
            val headLen = 11.dp.toPx()
            val spread = 0.52f
            val p1 = Offset(
                end.x - headLen * cos(tangentAngle - spread),
                end.y - headLen * sin(tangentAngle - spread)
            )
            val p2 = Offset(
                end.x - headLen * cos(tangentAngle + spread),
                end.y - headLen * sin(tangentAngle + spread)
            )
            val headPath = Path().apply {
                moveTo(p1.x, p1.y)
                lineTo(end.x, end.y)
                lineTo(p2.x, p2.y)
            }
            drawPath(
                path = headPath,
                color = Color.White,
                style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = headPath,
                color = accentColor,
                style = Stroke(width = 3.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Floating FROM badge above source bottle
        HintStepBadge(
            label = "FROM",
            topColor = HintAmberLight,
            bottomColor = HintAmberDeep,
            textColor = HintAmberInk,
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (fromCenterX - badgeHalfW).roundToInt(),
                        y = (fromAnchorY - badgeH - 4.dp.toPx() + fromBob).coerceAtLeast(0f).roundToInt()
                    )
                }
                .alpha(if (sourceSelected) 0.55f else 1f)
        )

        // Floating TO badge above destination bottle
        HintStepBadge(
            label = "TO",
            topColor = HintGreenLight,
            bottomColor = HintGreenDeep,
            textColor = HintGreenInk,
            modifier = Modifier.offset {
                IntOffset(
                    x = (toCenterX - badgeHalfW).roundToInt(),
                    y = (toAnchorY - badgeH - 4.dp.toPx() + toBob).coerceAtLeast(0f).roundToInt()
                )
            }
        )
    }
}

@Composable
private fun HintStepBadge(
    label: String,
    topColor: Color,
    bottomColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shadow(3.dp, RoundedCornerShape(50), spotColor = bottomColor.copy(alpha = 0.45f))
            .background(
                brush = Brush.verticalGradient(listOf(topColor, bottomColor)),
                shape = RoundedCornerShape(50)
            )
            .border(1.5.dp, Color.White, RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PoppinsFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.35.sp
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
