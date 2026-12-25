package com.example.ui.splash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.engine.GameConstants
import com.example.domain.engine.LiquidPalette
import com.example.domain.engine.TubeSkin
import com.example.domain.physics.PourGeometry
import com.example.ui.components.drawGlassBottle
import com.example.ui.theme.LocalPourlyColors
import kotlin.math.PI
import kotlin.math.sin

/**
 * Branded pouring-bottle splash animation that visually introduces Pourly's core mechanic
 * in ~2 seconds with zero tutorial text:
 *  - Left flask tilts smoothly using real PourGeometry & pours an Amber layer into the right flask
 *  - Right flask fills to 4/4, seals with cork + green checkmark badge ON TOP of the cork
 *  - Bold Poppins wordmark and subtle matte progress indicator settle beneath
 *  - Tap anywhere to skip immediately; honors Reduce Motion.
 */
@Composable
fun SplashScreen(
    tubeSkin: TubeSkin,
    liquidPalette: LiquidPalette = LiquidPalette.CLASSIC,
    colorblindMode: Boolean,
    reduceMotion: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPourlyColors.current
    val totalDurationMs = if (reduceMotion) 680L else 1980L
    var elapsedMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(reduceMotion) {
        var startNanos = -1L
        while (true) {
            withFrameNanos { nanos ->
                if (startNanos < 0L) startNanos = nanos
                elapsedMs = ((nanos - startNanos) / 1_000_000L).coerceIn(0L, totalDurationMs)
            }
            if (elapsedMs >= totalDurationMs) break
        }
        onFinished()
    }

    // Timeline milestones (ms)
    val bottleEnterEnd = 260f
    val approachStart = 260f
    val approachEnd = 560f
    val pourEnd = 1120f
    val taperEnd = 1260f
    val returnEnd = 1580f
    val corkStart = 1180f
    val corkEnd = 1520f

    val progress = (elapsedMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)

    val titleAlpha = if (reduceMotion) {
        PourGeometry.easeOutCubic((elapsedMs / 280f).coerceIn(0f, 1f))
    } else {
        PourGeometry.easeOutCubic(((elapsedMs - 420f) / 420f).coerceIn(0f, 1f))
    }
    val titleOffsetY = (1f - titleAlpha) * 14f

    val taglineAlpha = if (reduceMotion) {
        PourGeometry.easeOutCubic(((elapsedMs - 100f) / 280f).coerceIn(0f, 1f))
    } else {
        PourGeometry.easeOutCubic(((elapsedMs - 680f) / 380f).coerceIn(0f, 1f))
    }

    val bottleAlpha = if (reduceMotion) {
        PourGeometry.easeOutCubic((elapsedMs / 260f).coerceIn(0f, 1f))
    } else {
        PourGeometry.easeOutCubic((elapsedMs / bottleEnterEnd).coerceIn(0f, 1f))
    }

    val srcBaseLayers = remember { listOf(0, 0, 3) } // Blue bottom, Yellow top
    val dstBaseLayers = remember { listOf(3, 3, 3, 3) } // Four Yellow layers -> receives 1 Yellow -> 5/5 corked!
    val pourColorIdx = 3 // Yellow
    val shadowColor = if (colors.isDark) Color.Black.copy(alpha = 0.34f) else Color(0xFF28558A).copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("splash_screen")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Animated Pouring Flask Duo
            Canvas(
                modifier = Modifier
                    .width(240.dp)
                    .height(224.dp)
                    .graphicsLayer { alpha = bottleAlpha }
            ) {
                val bottleW = 64.dp.toPx().coerceAtMost(size.width * 0.29f)
                val bottleH = bottleW / 0.352f
                val shelfY = size.height * 0.90f
                val baseGap = bottleW * 0.72f

                val srcBase = Offset(
                    x = size.width * 0.5f - baseGap * 0.5f - bottleW,
                    y = shelfY - bottleH
                )
                val dstBase = Offset(
                    x = size.width * 0.5f + baseGap * 0.5f,
                    y = shelfY - bottleH
                )

                val tMs = elapsedMs.toFloat()

                // Subtle entry slide for both flasks
                val enterSlide = if (reduceMotion) 0f else (1f - PourGeometry.easeOutCubic((tMs / bottleEnterEnd).coerceIn(0f, 1f))) * 14.dp.toPx()

                if (reduceMotion) {
                    // Calm settled frame: left Cobalt flask, right completed corked Amber flask
                    drawOval(
                        color = shadowColor,
                        topLeft = Offset(srcBase.x + bottleW * 0.14f, shelfY - 3.dp.toPx()),
                        size = Size(bottleW * 0.72f, 8.dp.toPx())
                    )
                    drawOval(
                        color = shadowColor,
                        topLeft = Offset(dstBase.x + bottleW * 0.14f, shelfY - 3.dp.toPx()),
                        size = Size(bottleW * 0.72f, 8.dp.toPx())
                    )

                    drawContext.canvas.save()
                    drawContext.canvas.translate(srcBase.x, srcBase.y)
                    drawGlassBottle(
                        layers = listOf(0),
                        capacity = GameConstants.BOTTLE_CAPACITY,
                        skin = tubeSkin,
                        liquidPalette = liquidPalette,
                        isDark = colors.isDark,
                        isSelected = false,
                        isHintSource = false,
                        isHintTarget = false,
                        isCompleted = false,
                        corkProgress = 0f,
                        completionFlash = 0f,
                        colorblindMode = colorblindMode,
                        widthPx = bottleW,
                        heightPx = bottleH
                    )
                    drawContext.canvas.restore()

                    drawContext.canvas.save()
                    drawContext.canvas.translate(dstBase.x, dstBase.y)
                    drawGlassBottle(
                        layers = listOf(3, 3, 3, 3, 3),
                        capacity = GameConstants.BOTTLE_CAPACITY,
                        skin = tubeSkin,
                        liquidPalette = liquidPalette,
                        isDark = colors.isDark,
                        isSelected = false,
                        isHintSource = false,
                        isHintTarget = false,
                        isCompleted = true,
                        corkProgress = 1f,
                        completionFlash = 0f,
                        colorblindMode = colorblindMode,
                        widthPx = bottleW,
                        heightPx = bottleH
                    )
                    drawContext.canvas.restore()
                    return@Canvas
                }

                // Compute animated pour physics
                val startSrcFill = srcBaseLayers.size / GameConstants.BOTTLE_CAPACITY.toFloat() // 0.6f
                val endSrcFill = (srcBaseLayers.size - 1) / GameConstants.BOTTLE_CAPACITY.toFloat() // 0.4f
                val (absStart, absEnd) = PourGeometry.tiltAngles(startSrcFill, endSrcFill)
                val pourRight = true
                val hoverStart = PourGeometry.hoverTopLeft(dstBase, bottleW, bottleH, absStart, pourRight)
                val hoverEnd = PourGeometry.hoverTopLeft(dstBase, bottleW, bottleH, absEnd, pourRight)

                val curPos: Offset
                val curTilt: Float
                val pourProgress: Float
                val tailPinch: Float
                val drawStream: Boolean

                when {
                    tMs < approachStart -> {
                        curPos = srcBase.copy(y = srcBase.y + enterSlide)
                        curTilt = 0f
                        pourProgress = 0f
                        tailPinch = 0f
                        drawStream = false
                    }
                    tMs < approachEnd -> {
                        val t = PourGeometry.easeOutCubic((tMs - approachStart) / (approachEnd - approachStart))
                        val arcLift = sin(t * PI).toFloat() * 18.dp.toPx()
                        curPos = Offset(
                            x = srcBase.x + (hoverStart.x - srcBase.x) * t,
                            y = srcBase.y + (hoverStart.y - srcBase.y) * t - arcLift
                        )
                        curTilt = absStart * t
                        pourProgress = 0f
                        tailPinch = 0f
                        drawStream = false
                    }
                    tMs < pourEnd -> {
                        val t = PourGeometry.easeInOutSine((tMs - approachEnd) / (pourEnd - approachEnd))
                        curPos = Offset(
                            x = hoverStart.x + (hoverEnd.x - hoverStart.x) * t,
                            y = hoverStart.y + (hoverEnd.y - hoverStart.y) * t
                        )
                        curTilt = absStart + (absEnd - absStart) * t
                        pourProgress = t
                        tailPinch = 0f
                        drawStream = true
                    }
                    tMs < taperEnd -> {
                        val t = ((tMs - pourEnd) / (taperEnd - pourEnd)).coerceIn(0f, 1f)
                        curPos = hoverEnd
                        curTilt = absEnd
                        pourProgress = 1f
                        tailPinch = t
                        drawStream = true
                    }
                    tMs < returnEnd -> {
                        val t = PourGeometry.easeInOutCubic((tMs - taperEnd) / (returnEnd - taperEnd))
                        curPos = Offset(
                            x = hoverEnd.x + (srcBase.x - hoverEnd.x) * t,
                            y = hoverEnd.y + (srcBase.y - hoverEnd.y) * t
                        )
                        curTilt = absEnd * (1f - t)
                        pourProgress = 1f
                        tailPinch = 1f
                        drawStream = false
                    }
                    else -> {
                        curPos = srcBase
                        curTilt = 0f
                        pourProgress = 1f
                        tailPinch = 1f
                        drawStream = false
                    }
                }

                // Matte shelf contact shadows under both flasks
                val srcElevationRatio = ((srcBase.y - curPos.y) / bottleH).coerceIn(0f, 1f)
                val srcShadowScale = 1f - srcElevationRatio * 0.42f
                val srcShadowAlpha = (1f - srcElevationRatio * 0.65f).coerceIn(0f, 1f)
                drawOval(
                    color = shadowColor.copy(alpha = shadowColor.alpha * srcShadowAlpha),
                    topLeft = Offset(
                        srcBase.x + bottleW * (0.5f - 0.36f * srcShadowScale),
                        shelfY - 3.dp.toPx()
                    ),
                    size = Size(bottleW * 0.72f * srcShadowScale, 8.dp.toPx() * srcShadowScale)
                )
                drawOval(
                    color = shadowColor,
                    topLeft = Offset(dstBase.x + bottleW * 0.14f, shelfY - 3.dp.toPx()),
                    size = Size(bottleW * 0.72f, 8.dp.toPx())
                )

                // Cork progress with gentle overshoot spring curve on completion
                val rawCork = ((tMs - corkStart) / (corkEnd - corkStart)).coerceIn(0f, 1f)
                val corkProgress = if (rawCork <= 0f) {
                    0f
                } else {
                    val c1 = 1.70158f
                    val c3 = c1 + 1f
                    val u = rawCork - 1f
                    (1f + c3 * u * u * u + c1 * u * u).coerceIn(0f, 1.06f)
                }

                // 1. Draw destination upright flask
                val dstCompleted = pourProgress >= 0.99f
                val dstLayers = if (dstCompleted) listOf(3, 3, 3, 3, 3) else dstBaseLayers
                val dstIncomingFrac = if (dstCompleted) 0f else pourProgress
                drawContext.canvas.save()
                drawContext.canvas.translate(dstBase.x, dstBase.y + enterSlide)
                drawGlassBottle(
                    layers = dstLayers,
                    capacity = GameConstants.BOTTLE_CAPACITY,
                    skin = tubeSkin,
                    liquidPalette = liquidPalette,
                    isDark = colors.isDark,
                    isSelected = false,
                    isHintSource = false,
                    isHintTarget = false,
                    isCompleted = dstCompleted,
                    corkProgress = corkProgress.coerceIn(0f, 1f),
                    completionFlash = 0f,
                    colorblindMode = colorblindMode,
                    incomingColor = if (dstIncomingFrac > 0.005f) pourColorIdx else -1,
                    incomingFillFraction = dstIncomingFrac,
                    widthPx = bottleW,
                    heightPx = bottleH
                )
                drawContext.canvas.restore()

                // 2. Draw tilted pouring source flask
                val pivotX = curPos.x + bottleW * PourGeometry.PIVOT_X_RATIO
                val pivotY = curPos.y + bottleH * PourGeometry.PIVOT_Y_RATIO
                drawContext.canvas.save()
                drawContext.canvas.translate(pivotX, pivotY)
                drawContext.canvas.rotate(curTilt)
                drawContext.canvas.translate(-bottleW * PourGeometry.PIVOT_X_RATIO, -bottleH * PourGeometry.PIVOT_Y_RATIO)
                drawGlassBottle(
                    layers = srcBaseLayers,
                    capacity = GameConstants.BOTTLE_CAPACITY,
                    skin = tubeSkin,
                    liquidPalette = liquidPalette,
                    isDark = colors.isDark,
                    isSelected = false,
                    isHintSource = false,
                    isHintTarget = false,
                    isCompleted = false,
                    corkProgress = 0f,
                    completionFlash = 0f,
                    colorblindMode = colorblindMode,
                    worldTiltDeg = curTilt,
                    drainedUnits = pourProgress,
                    widthPx = bottleW,
                    heightPx = bottleH
                )
                drawContext.canvas.restore()

                // 3. Draw normalized matte laminar stream ribbon
                if (drawStream) {
                    val lc = liquidPalette.swatch(pourColorIdx)
                    val lip = PourGeometry.lipWorldPosition(
                        posX = curPos.x,
                        posY = curPos.y,
                        bottleWidth = bottleW,
                        bottleHeight = bottleH,
                        tiltDeg = curTilt,
                        pourRight = pourRight
                    )
                    val liveDstFill = 0.80f + 0.20f * pourProgress
                    val impactY = PourGeometry.liquidSurfaceY(dstBase.y, bottleH, liveDstFill)
                    val impactX = dstBase.x + bottleW * 0.5f
                    val p0 = lip
                    val p2 = Offset(impactX, maxOf(impactY, lip.y + 8f))
                    val p1 = Offset(
                        x = p0.x + (p2.x - p0.x) * 0.78f,
                        y = p0.y + (p2.y - p0.y) * 0.12f
                    )
                    val (mouthW, impactW) = PourGeometry.streamWidths(bottleW)
                    val leftEdge = ArrayList<Offset>(21)
                    val rightEdge = ArrayList<Offset>(21)
                    val startParam = tailPinch * 0.78f
                    val steps = 20
                    for (s in 0..steps) {
                        val u = startParam + (1f - startParam) * (s.toFloat() / steps)
                        val pt = PourGeometry.quadBezier(p0, p1, p2, u)
                        val norm = PourGeometry.quadBezierNormal(p0, p1, p2, u)
                        val widthFade = if (s == 0 && tailPinch > 0.05f) 0.4f else 1f - tailPinch * 0.35f
                        val halfW = (mouthW + (impactW - mouthW) * u) * 0.5f * widthFade
                        leftEdge.add(Offset(pt.x + norm.x * halfW, pt.y + norm.y * halfW))
                        rightEdge.add(Offset(pt.x - norm.x * halfW, pt.y - norm.y * halfW))
                    }
                    val ribbon = Path().apply {
                        moveTo(leftEdge.first().x, leftEdge.first().y)
                        for (k in 1 until leftEdge.size) lineTo(leftEdge[k].x, leftEdge[k].y)
                        for (k in rightEdge.lastIndex downTo 0) lineTo(rightEdge[k].x, rightEdge[k].y)
                        close()
                    }
                    drawPath(path = ribbon, color = lc.hex)

                    if (tailPinch < 0.35f) {
                        drawCircle(
                            color = lc.hex,
                            radius = mouthW * 0.62f * (1f - tailPinch * 2f).coerceAtLeast(0f),
                            center = lip
                        )
                    }
                    if (tailPinch < 0.85f) {
                        val pulse = sin(tMs * 0.025).toFloat() * 0.12f + 1f
                        drawOval(
                            color = lc.lightHex.copy(alpha = (1f - tailPinch) * 0.34f),
                            topLeft = Offset(p2.x - impactW * 1.2f * pulse, p2.y - 3f),
                            size = Size(impactW * 2.4f * pulse, 6f)
                        )
                    }
                }

                // 4. Calm completion ring pulse around cork once sealed (matte, subtle, non-glossy)
                if (tMs >= corkEnd - 120f && tMs <= corkEnd + 360f) {
                    val p = ((tMs - (corkEnd - 120f)) / 480f).coerceIn(0f, 1f)
                    val ringCenter = Offset(dstBase.x + bottleW * 0.5f, dstBase.y + bottleH * (15f / 220f))
                    drawCircle(
                        color = colors.success.copy(alpha = (1f - p) * 0.48f),
                        radius = 12.dp.toPx() + p * 22.dp.toPx(),
                        center = ringCenter,
                        style = Stroke(width = 2.dp.toPx() * (1f - p * 0.5f), cap = StrokeCap.Round)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Wordmark
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 46.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.2).sp
                ),
                color = colors.inkPrimary,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha
                    translationY = titleOffsetY.dp.toPx()
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.brand_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSecondary,
                modifier = Modifier.graphicsLayer {
                    alpha = taglineAlpha
                }
            )

            Spacer(modifier = Modifier.height(26.dp))

            // Ultra-minimal matte loading bar echoing liquid filling up
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.borderSubtle.copy(alpha = 0.65f))
                    .graphicsLayer { alpha = titleAlpha }
            ) {
                Box(
                    modifier = Modifier
                        .width((96f * progress).dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.accentPrimary)
                )
            }
        }
    }
}
