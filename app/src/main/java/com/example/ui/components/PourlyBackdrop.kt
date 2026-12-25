package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.example.domain.engine.BackdropStyle
import com.example.ui.theme.LocalPourlyColors

/**
 * Soft light blue-white textured backdrop with a calm repeating water-themed pattern
 * (droplets, gentle wave arcs, and delicate bubbles) and subtle corner depth.
 */
@Composable
fun PourlyBackdrop(
    backdropStyle: BackdropStyle,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = LocalPourlyColors.current
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Soft vertical air-and-water gradient
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.stageBg, colors.canvas, colors.stageBgBottom)
                )
            )

            // Subtle ambient radial depth at corners (keeps center clean and comfortable)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.glowA, Color.Transparent),
                    center = Offset(size.width * 0.10f, size.height * 0.10f),
                    radius = size.maxDimension * 0.56f
                ),
                center = Offset(size.width * 0.10f, size.height * 0.10f),
                radius = size.maxDimension * 0.56f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.glowB, Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.88f),
                    radius = size.maxDimension * 0.58f
                ),
                center = Offset(size.width * 0.92f, size.height * 0.88f),
                radius = size.maxDimension * 0.58f
            )

            when (backdropStyle) {
                BackdropStyle.GRID -> {
                    // Subtle repeating water-themed pattern: soft droplets, bubbles & wave arcs
                    val tile = 88.dp.toPx()
                    val strokeW = 1.1.dp.toPx()
                    val lineCol = colors.gridLine.copy(alpha = if (colors.isDark) 0.11f else 0.10f)
                    val fillCol = colors.gridLine.copy(alpha = if (colors.isDark) 0.05f else 0.055f)
                    val dropW = 9.5.dp.toPx()
                    val dropH = 13.5.dp.toPx()
                    val bubbleR1 = 4.0.dp.toPx()
                    val bubbleR2 = 2.4.dp.toPx()
                    val waveHalf = 13.dp.toPx()
                    val waveAmp = 3.5.dp.toPx()

                    var row = 0
                    var y = -tile * 0.3f
                    while (y < size.height + tile) {
                        val xOff = if (row % 2 == 0) 0f else tile * 0.5f
                        var x = -tile * 0.3f + xOff
                        while (x < size.width + tile) {
                            // Water droplet motif
                            val dropCx = x + tile * 0.25f
                            val dropCy = y + tile * 0.25f
                            val drop = Path().apply {
                                moveTo(dropCx, dropCy - dropH * 0.55f)
                                cubicTo(
                                    dropCx + dropW * 0.72f, dropCy,
                                    dropCx + dropW * 0.65f, dropCy + dropH * 0.52f,
                                    dropCx, dropCy + dropH * 0.52f
                                )
                                cubicTo(
                                    dropCx - dropW * 0.65f, dropCy + dropH * 0.52f,
                                    dropCx - dropW * 0.72f, dropCy,
                                    dropCx, dropCy - dropH * 0.55f
                                )
                                close()
                            }
                            drawPath(drop, color = fillCol)
                            drawPath(drop, color = lineCol, style = Stroke(width = strokeW))

                            // Soft twin bubble rings
                            drawCircle(
                                color = lineCol,
                                radius = bubbleR1,
                                center = Offset(x + tile * 0.72f, y + tile * 0.32f),
                                style = Stroke(width = strokeW)
                            )
                            drawCircle(
                                color = lineCol,
                                radius = bubbleR2,
                                center = Offset(x + tile * 0.84f, y + tile * 0.44f),
                                style = Stroke(width = strokeW)
                            )

                            // Gentle wave ripple arc
                            val wx = x + tile * 0.52f
                            val wy = y + tile * 0.74f
                            val wave = Path().apply {
                                moveTo(wx - waveHalf, wy)
                                quadraticTo(wx - waveHalf * 0.5f, wy - waveAmp, wx, wy)
                                quadraticTo(wx + waveHalf * 0.5f, wy + waveAmp, wx + waveHalf, wy)
                            }
                            drawPath(
                                wave,
                                color = lineCol,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )

                            x += tile
                        }
                        y += tile
                        row++
                    }

                    // Delicate light top sheen texture for tactile softness
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (colors.isDark) 0.03f else 0.28f),
                                Color.Transparent,
                                if (colors.isDark) Color.Black.copy(alpha = 0.14f)
                                else Color(0xFF4C89C4).copy(alpha = 0.05f)
                            )
                        )
                    )
                }
                BackdropStyle.FLASKS -> {
                    val tile = 96.dp.toPx()
                    val px2 = 2.dp.toPx()
                    val px3 = 3.dp.toPx()
                    val px4 = 4.dp.toPx()
                    val px8 = 8.dp.toPx()
                    val px9_5 = 9.5.dp.toPx()
                    val px11 = 11.dp.toPx()
                    val px12 = 12.dp.toPx()
                    val px13 = 13.dp.toPx()
                    val px14 = 14.dp.toPx()
                    val px16 = 16.dp.toPx()
                    val px20 = 20.dp.toPx()
                    val px21 = 21.dp.toPx()
                    val px24 = 24.dp.toPx()
                    val px28 = 28.dp.toPx()
                    val px30 = 30.dp.toPx()
                    val px35 = 35.dp.toPx()
                    val strokeColor = colors.gridLine.copy(alpha = (colors.gridLine.alpha * 1.4f).coerceAtMost(0.26f))
                    val stroke = Stroke(width = 1.4.dp.toPx())
                    var row = 0
                    var y = -tile * 0.5f
                    while (y < size.height + tile) {
                        val xOffset = if (row % 2 == 0) 0f else tile * 0.5f
                        var x = -tile * 0.5f + xOffset
                        while (x < size.width + tile) {
                            withTransform({
                                translate(left = x, top = y)
                                rotate(degrees = if ((row % 2) == 0) -18f else 18f, pivot = Offset(px16, px20))
                            }) {
                                val flask = Path().apply {
                                    moveTo(px11, px4)
                                    lineTo(px21, px4)
                                    lineTo(px20, px14)
                                    lineTo(px28, px30)
                                    quadraticTo(px30, px35, px24, px35)
                                    lineTo(px8, px35)
                                    quadraticTo(px2, px35, px4, px30)
                                    lineTo(px12, px14)
                                    close()
                                }
                                drawPath(flask, color = strokeColor, style = stroke)
                                drawRoundRect(
                                    color = strokeColor,
                                    topLeft = Offset(px9_5, px2),
                                    size = Size(px13, px3),
                                    cornerRadius = CornerRadius(px2, px2),
                                    style = stroke
                                )
                            }
                            x += tile
                        }
                        y += tile
                        row++
                    }
                }
            }
        }
        content()
    }
}
