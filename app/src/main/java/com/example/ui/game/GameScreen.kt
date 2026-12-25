package com.example.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.engine.GameConstants
import com.example.domain.engine.GameRules
import com.example.domain.engine.LiquidPalette
import com.example.domain.physics.PourGeometry
import com.example.ui.GameUiState
import com.example.ui.components.GlossyCircleButton
import com.example.ui.components.GlossyDockButton
import com.example.ui.components.GlossyPillButton
import com.example.ui.components.drawGlassBottle
import com.example.ui.theme.LocalPourlyColors
import com.example.ui.theme.PoppinsFontFamily
import kotlin.math.PI
import kotlin.math.sin

private data class StageLayoutSpec(
    val rows: List<List<Int>>,
    val bottleWidth: Dp,
    val bottleHeight: Dp,
    val colGap: Dp,
    val rowGap: Dp
)

/**
 * Responsive 2-row bottle layout:
 * - Standard 11-bottle puzzle: EXACTLY 6 bottles in row 1, 5 bottles in row 2
 * - Extra tubes added (12 -> 6+6, 13 -> 7+6) stay cleanly balanced across 2 rows
 * - Scales width, height, and gaps dynamically to fit portrait mobile viewports with zero clipping or scrolling
 */
private fun computeStageLayout(
    bottleCount: Int,
    availWidth: Dp,
    availHeight: Dp
): StageLayoutSpec {
    val safeW = (availWidth - 24.dp).coerceAtLeast(240.dp)
    val safeH = (availHeight - 24.dp).coerceAtLeast(220.dp)

    val row1Count = when {
        bottleCount == 11 -> 6
        bottleCount <= 6 -> bottleCount
        else -> (bottleCount + 1) / 2 // 12 -> 6+6, 13 -> 7+6
    }
    val rows = if (bottleCount <= 6) {
        listOf((0 until bottleCount).toList())
    } else {
        listOf(
            (0 until row1Count).toList(),
            (row1Count until bottleCount).toList()
        )
    }

    val maxCols = rows.maxOfOrNull { it.size } ?: 1
    val rowCount = rows.size
    val widthAspect = 0.375f // preserves existing bottle width
    val heightMultiplier = 1.20f // makes bottles noticeably taller without changing width

    val colGap = when {
        safeW >= 460.dp -> 14.dp
        maxCols >= 7 -> 6.dp
        maxCols == 6 && safeW >= 360.dp -> 10.dp
        maxCols == 6 -> 8.dp
        else -> 12.dp
    }
    val rowGap = when {
        safeH >= 500.dp -> 44.dp
        safeH >= 400.dp -> 36.dp
        else -> 26.dp
    }
    val liftHeadroom = 36.dp

    val maxWByCols = (safeW - colGap * (maxCols - 1)) / maxCols.toFloat()
    val targetW = minOf(maxWByCols, 212.dp * widthAspect)
    val maxHByRows = (safeH - rowGap * (rowCount - 1) - liftHeadroom) / rowCount.toFloat()
    val targetH = (targetW / widthAspect) * heightMultiplier
    val finalH = minOf(254.dp, minOf(maxHByRows, targetH)).coerceAtLeast(108.dp)
    val finalW = if (finalH < targetH) minOf(targetW, finalH * widthAspect) else targetW

    return StageLayoutSpec(rows, finalW, finalH, colGap, rowGap)
}

@Composable
fun GameScreen(
    state: GameUiState,
    reduceMotion: Boolean,
    onHome: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenThemes: () -> Unit,
    onBottleTap: (Int) -> Unit,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onHint: () -> Unit,
    onAutoFill: () -> Unit,
    onAddTube: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPourlyColors.current
    val level = state.currentLevel

    // Same-clock frame elapsed timer driven exclusively by withFrameNanos (zero clock skew)
    var pourElapsedMs by remember { mutableLongStateOf(0L) }
    val activePour = state.activePour
    LaunchedEffect(activePour?.animId) {
        if (activePour != null) {
            pourElapsedMs = 0L
            var startNanos = -1L
            val totalMs = PourGeometry.totalDurationMs(activePour.amount)
            while (true) {
                withFrameNanos { nanos ->
                    if (startNanos < 0L) startNanos = nanos
                    pourElapsedMs = ((nanos - startNanos) / 1_000_000L).coerceIn(0L, totalMs)
                }
                if (pourElapsedMs >= totalMs) break
            }
        } else {
            pourElapsedMs = 0L
        }
    }

    // Track exact root coordinates of each bottle and stage root
    val bottlePositionsInRoot = remember { mutableStateMapOf<Int, Offset>() }
    val stageRootOffset = remember { androidx.compose.runtime.mutableStateOf(Offset.Zero) }
    val stageWidthPx = remember { mutableFloatStateOf(0f) }

    // Validate active hint defensively so UI never highlights an invalid move
    val activeHint = remember(state.hintMove, state.bottles, level?.capacity) {
        val h = state.hintMove
        val cap = level?.capacity ?: GameConstants.BOTTLE_CAPACITY
        if (h != null &&
            h.first != h.second &&
            h.first in state.bottles.indices &&
            h.second in state.bottles.indices &&
            GameRules.canPour(state.bottles[h.first], state.bottles[h.second], cap)
        ) {
            h
        } else {
            null
        }
    }

    // Smooth hint pulse animation (only active when a hint is displayed)
    val hintPulse = if (activeHint != null && !reduceMotion) {
        val infinite = rememberInfiniteTransition(label = "hint_pulse")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "hint_pulse_phase"
        ).value
    } else {
        0.5f
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Segment 2: Top Header — True-centered Level number with circular Back & Settings (left) and Restart (right)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                GlossyCircleButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = onHome,
                    size = 48.dp,
                    iconSize = 24.dp,
                    modifier = Modifier.testTag("home_button")
                )
                GlossyCircleButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.action_settings),
                    onClick = onOpenSettings,
                    size = 48.dp,
                    iconSize = 23.dp,
                    modifier = Modifier.testTag("settings_button")
                )
            }

            // True optically centered bold Level number (NO move counts)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 102.dp)
            ) {
                val lvlNum = level?.levelNumber ?: state.progress.currentLevel
                val levelFontSize = when {
                    lvlNum >= 1000 -> 21.sp
                    lvlNum >= 100 -> 23.sp
                    else -> 25.sp
                }
                Text(
                    text = "LEVEL $lvlNum",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PoppinsFontFamily,
                        fontSize = levelFontSize,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = colors.inkPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                if (level != null && level.tier.showSubtitleInHud) {
                    Text(
                        text = if (level.isBoss) "${level.tier.label.uppercase()} · BOSS"
                        else level.tier.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = PoppinsFontFamily,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = if (level.isBoss) colors.accentCoral else colors.inkSecondary,
                        maxLines = 1
                    )
                }
            }

            // Right circular glossy Restart button
            GlossyCircleButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.action_restart),
                onClick = onRestart,
                enabled = state.activePour == null && !state.isCelebratingWin,
                size = 48.dp,
                iconSize = 24.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .testTag("restart_button")
            )
        }

        // Segment 3: Compact glossy blue Themes (left) and Skip (right) pills below header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlossyPillButton(
                label = stringResource(R.string.action_themes),
                icon = Icons.Rounded.Palette,
                showAdBadge = false,
                enabled = state.activePour == null && !state.isCelebratingWin,
                height = 42.dp,
                shape = RoundedCornerShape(14.dp),
                horizontalPadding = 13.dp,
                minWidth = 96.dp,
                iconSize = 20.dp,
                fontSize = 15.sp,
                onClick = onOpenThemes,
                modifier = Modifier.testTag("game_themes_button")
            )
            GlossyPillButton(
                label = stringResource(R.string.action_skip),
                icon = Icons.Rounded.SkipNext,
                showAdBadge = true,
                enabled = state.activePour == null && !state.isGenerating && !state.isAdLoading && !state.isCelebratingWin,
                height = 42.dp,
                shape = RoundedCornerShape(14.dp),
                horizontalPadding = 13.dp,
                minWidth = 84.dp,
                iconSize = 21.dp,
                fontSize = 16.sp,
                onClick = onSkip,
                modifier = Modifier.testTag("skip_button")
            )
        }

        // Segment 5 & 8: Responsive Center Gameplay Area (2 aligned rows: 6 on top, 5 on bottom)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (state.isGenerating || state.bottles.isEmpty()) {
                CircularProgressIndicator(color = colors.accentPrimary)
            } else {
                val spec = remember(state.bottles.size, maxWidth, maxHeight) {
                    computeStageLayout(state.bottles.size, maxWidth, maxHeight)
                }
                val density = LocalDensity.current
                val bottleWPx = with(density) { spec.bottleWidth.toPx() }
                val bottleHPx = with(density) { spec.bottleHeight.toPx() }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            stageRootOffset.value = coords.positionInRoot()
                            stageWidthPx.floatValue = coords.size.width.toFloat()
                        }
                ) {
                    // Static & Interactive 2-Row Bottle Grid (6 top, 5 bottom)
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        verticalArrangement = Arrangement.spacedBy(spec.rowGap),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        spec.rows.forEach { rowIndices ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(spec.colGap),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                rowIndices.forEach { idx ->
                                    val bottle = state.bottles.getOrNull(idx) ?: emptyList()
                                    val isSrcPouring = activePour?.fromIndex == idx
                                    val isDstPouring = activePour?.toIndex == idx

                                    val dstIncoming = if (isDstPouring) {
                                        val pourDur = PourGeometry.pourPhaseDurationMs(activePour.amount)
                                        val rawT = ((pourElapsedMs - PourGeometry.APPROACH_DURATION_MS).toFloat() / pourDur.toFloat()).coerceIn(0f, 1f)
                                        val eased = PourGeometry.easeInOutSine(rawT)
                                        activePour.colorIndex to (eased * activePour.amount)
                                    } else {
                                        -1 to 0f
                                    }

                                    BottleSlot(
                                        index = idx,
                                        layers = bottle,
                                        capacity = level?.capacity ?: GameConstants.BOTTLE_CAPACITY,
                                        width = spec.bottleWidth,
                                        height = spec.bottleHeight,
                                        skin = state.settings.tubeSkin,
                                        liquidPalette = state.settings.liquidPalette,
                                        isDark = colors.isDark,
                                        isSelected = state.selectedBottleIndex == idx,
                                        isHintSource = activeHint?.first == idx,
                                        isHintTarget = activeHint?.second == idx,
                                        hintPulse = hintPulse,
                                        isShaking = state.shakingBottleIndex == idx,
                                        isHiddenForPour = isSrcPouring,
                                        incomingColor = dstIncoming.first,
                                        incomingFillFraction = dstIncoming.second,
                                        flashTimestamp = state.completedFlashTokens[idx],
                                        colorblindMode = state.settings.colorblindMode,
                                        reduceMotion = reduceMotion,
                                        onPositioned = { posInRoot ->
                                            bottlePositionsInRoot[idx] = posInRoot
                                        },
                                        onClick = { onBottleTap(idx) }
                                    )
                                }
                            }
                        }
                    }

                    // 4-Phase Lip-Pivot-Locked Laminar Pouring Animation Overlay
                    if (activePour != null) {
                        val srcRoot = bottlePositionsInRoot[activePour.fromIndex]
                        val dstRoot = bottlePositionsInRoot[activePour.toIndex]
                        if (srcRoot != null && dstRoot != null) {
                            val liftStartPx = with(density) { (-18).dp.toPx() }
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val rootOff = stageRootOffset.value
                                val srcBasePos = srcRoot - rootOff
                                val srcStartPos = srcBasePos.copy(y = srcBasePos.y + liftStartPx)
                                val dstPos = dstRoot - rootOff
                                val stageW = if (stageWidthPx.floatValue > 0f) stageWidthPx.floatValue else size.width

                                val pourRight = PourGeometry.resolvePourRight(
                                    srcTopLeft = srcBasePos,
                                    dstTopLeft = dstPos,
                                    bottleWidth = bottleWPx,
                                    stageWidth = stageW
                                )

                                val elapsedMs = pourElapsedMs
                                val approachEnd = PourGeometry.APPROACH_DURATION_MS
                                val pourDur = PourGeometry.pourPhaseDurationMs(activePour.amount)
                                val pourEnd = approachEnd + pourDur
                                val taperEnd = pourEnd + PourGeometry.TAPER_DURATION_MS
                                val returnEnd = taperEnd + PourGeometry.RETURN_DURATION_MS

                                val dir = if (pourRight) 1f else -1f
                                val (absStart, absEnd) = PourGeometry.tiltAngles(activePour.startSrcFill, activePour.endSrcFill)
                                val tiltStart = absStart * dir
                                val tiltEnd = absEnd * dir

                                val hoverStart = PourGeometry.hoverTopLeft(dstPos, bottleWPx, bottleHPx, tiltStart, pourRight)
                                val hoverEnd = PourGeometry.hoverTopLeft(dstPos, bottleWPx, bottleHPx, tiltEnd, pourRight)

                                val minSafeY = 4f
                                val safeHoverStart = hoverStart.copy(y = maxOf(hoverStart.y, minSafeY - bottleHPx * 0.08f))
                                val safeHoverEnd = hoverEnd.copy(y = maxOf(hoverEnd.y, minSafeY - bottleHPx * 0.08f))

                                val curPos: Offset
                                val curTilt: Float
                                val pourProgress: Float
                                val tailPinch: Float
                                val drawStream: Boolean

                                when {
                                    elapsedMs < approachEnd -> {
                                        val t = PourGeometry.easeOutCubic(elapsedMs.toFloat() / approachEnd)
                                        val arcLift = sin(t * PI).toFloat() * minOf(28f, bottleHPx * 0.14f)
                                        curPos = Offset(
                                            x = srcStartPos.x + (safeHoverStart.x - srcStartPos.x) * t,
                                            y = srcStartPos.y + (safeHoverStart.y - srcStartPos.y) * t - arcLift
                                        )
                                        curTilt = tiltStart * t
                                        pourProgress = 0f
                                        tailPinch = 0f
                                        drawStream = false
                                    }
                                    elapsedMs < pourEnd -> {
                                        val t = PourGeometry.easeInOutSine((elapsedMs - approachEnd).toFloat() / pourDur)
                                        curPos = Offset(
                                            x = safeHoverStart.x + (safeHoverEnd.x - safeHoverStart.x) * t,
                                            y = safeHoverStart.y + (safeHoverEnd.y - safeHoverStart.y) * t
                                        )
                                        curTilt = tiltStart + (tiltEnd - tiltStart) * t
                                        pourProgress = t
                                        tailPinch = 0f
                                        drawStream = true
                                    }
                                    elapsedMs < taperEnd -> {
                                        val t = (elapsedMs - pourEnd).toFloat() / PourGeometry.TAPER_DURATION_MS
                                        curPos = safeHoverEnd
                                        curTilt = tiltEnd
                                        pourProgress = 1f
                                        tailPinch = t.coerceIn(0f, 1f)
                                        drawStream = true
                                    }
                                    else -> {
                                        val t = PourGeometry.easeInOutCubic(
                                            (elapsedMs - taperEnd).toFloat() / (returnEnd - taperEnd).coerceAtLeast(1L)
                                        )
                                        curPos = Offset(
                                            x = safeHoverEnd.x + (srcBasePos.x - safeHoverEnd.x) * t,
                                            y = safeHoverEnd.y + (srcBasePos.y - safeHoverEnd.y) * t
                                        )
                                        curTilt = tiltEnd * (1f - t)
                                        pourProgress = 1f
                                        tailPinch = 1f
                                        drawStream = false
                                    }
                                }

                                val pivotX = curPos.x + bottleWPx * PourGeometry.PIVOT_X_RATIO
                                val pivotY = curPos.y + bottleHPx * PourGeometry.PIVOT_Y_RATIO
                                drawContext.canvas.save()
                                drawContext.canvas.translate(pivotX, pivotY)
                                drawContext.canvas.rotate(curTilt)
                                drawContext.canvas.translate(-bottleWPx * PourGeometry.PIVOT_X_RATIO, -bottleHPx * PourGeometry.PIVOT_Y_RATIO)
                                drawGlassBottle(
                                    layers = state.bottles[activePour.fromIndex],
                                    capacity = level?.capacity ?: GameConstants.BOTTLE_CAPACITY,
                                    skin = state.settings.tubeSkin,
                                    liquidPalette = state.settings.liquidPalette,
                                    isDark = colors.isDark,
                                    isSelected = false,
                                    isHintSource = false,
                                    isHintTarget = false,
                                    isCompleted = false,
                                    corkProgress = 0f,
                                    completionFlash = 0f,
                                    colorblindMode = state.settings.colorblindMode,
                                    worldTiltDeg = curTilt,
                                    drainedUnits = pourProgress * activePour.amount,
                                    widthPx = bottleWPx,
                                    heightPx = bottleHPx
                                )
                                drawContext.canvas.restore()

                                if (drawStream) {
                                    val lc = state.settings.liquidPalette.swatch(activePour.colorIndex)
                                    val lip = PourGeometry.lipWorldPosition(
                                        posX = curPos.x,
                                        posY = curPos.y,
                                        bottleWidth = bottleWPx,
                                        bottleHeight = bottleHPx,
                                        tiltDeg = curTilt,
                                        pourRight = pourRight
                                    )
                                    val liveDstFill = activePour.startDstFill + (activePour.endDstFill - activePour.startDstFill) * pourProgress
                                    val impactY = PourGeometry.liquidSurfaceY(dstPos.y, bottleHPx, liveDstFill)
                                    val impactX = dstPos.x + bottleWPx * 0.5f
                                    val p0 = lip
                                    val p2 = Offset(impactX, maxOf(impactY, lip.y + 8f))
                                    val p1 = Offset(
                                        x = p0.x + (p2.x - p0.x) * 0.78f,
                                        y = p0.y + (p2.y - p0.y) * 0.12f
                                    )
                                    val (mouthW, impactW) = PourGeometry.streamWidths(bottleWPx)
                                    val leftEdge = ArrayList<Offset>(25)
                                    val rightEdge = ArrayList<Offset>(25)
                                    val startParam = tailPinch * 0.78f
                                    val steps = 24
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

                                    val specPath = Path().apply {
                                        val sPt = PourGeometry.quadBezier(p0, p1, p2, startParam)
                                        moveTo(sPt.x, sPt.y)
                                        for (s in 1..steps) {
                                            val u = startParam + (1f - startParam) * (s.toFloat() / steps)
                                            val pt = PourGeometry.quadBezier(p0, p1, p2, u)
                                            lineTo(pt.x, pt.y)
                                        }
                                    }
                                    drawPath(
                                        path = specPath,
                                        color = Color.White.copy(alpha = (1f - tailPinch) * 0.24f),
                                        style = Stroke(width = (mouthW * 0.20f).coerceAtLeast(1.0f))
                                    )
                                    if (tailPinch < 0.35f) {
                                        drawCircle(
                                            color = lc.hex,
                                            radius = mouthW * 0.62f * (1f - tailPinch * 2f).coerceAtLeast(0f),
                                            center = lip
                                        )
                                    }
                                    if (tailPinch < 0.85f) {
                                        val pulse = sin(elapsedMs * 0.025).toFloat() * 0.12f + 1f
                                        drawOval(
                                            color = lc.lightHex.copy(alpha = (1f - tailPinch) * 0.55f),
                                            topLeft = Offset(p2.x - impactW * 1.25f * pulse, p2.y - 3f),
                                            size = Size(impactW * 2.5f * pulse, 6f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Clear visual hint guidance (curved arrow + FROM/TO step badges)
                    if (activeHint != null && activePour == null) {
                        val srcRoot = bottlePositionsInRoot[activeHint.first]
                        val dstRoot = bottlePositionsInRoot[activeHint.second]
                        if (srcRoot != null && dstRoot != null) {
                            val rootOff = stageRootOffset.value
                            HintConnectionOverlay(
                                fromPosInStage = srcRoot - rootOff,
                                toPosInStage = dstRoot - rootOff,
                                bottleWidthPx = bottleWPx,
                                bottleHeightPx = bottleHPx,
                                sourceSelected = state.selectedBottleIndex == activeHint.first,
                                pulse = hintPulse,
                                reduceMotion = reduceMotion
                            )
                        }
                    }

                    // Overlay Toast Pill inside stage Box so bottles never jump/reflow
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.toastMessage != null,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                        exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp, start = 20.dp, end = 20.dp)
                    ) {
                        state.toastMessage?.let { msg ->
                            Surface(
                                color = colors.surface,
                                shape = RoundedCornerShape(50),
                                shadowElevation = 4.dp,
                                modifier = Modifier.border(1.dp, colors.borderSubtle, RoundedCornerShape(50))
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = PoppinsFontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = colors.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                    // Non-blocking ad-loading pill when waiting briefly for a rewarded ad
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.isAdLoading,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .testTag("ad_loading_indicator")
                    ) {
                        Surface(
                            color = colors.surface,
                            shape = RoundedCornerShape(50),
                            shadowElevation = 6.dp,
                            modifier = Modifier.border(1.dp, colors.accentPrimary.copy(alpha = 0.55f), RoundedCornerShape(50))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.4.dp,
                                    color = colors.accentPrimary
                                )
                                Text(
                                    text = stringResource(R.string.ad_loading_badge),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = PoppinsFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = colors.inkPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Segment 6: Four Large Glossy Blue Bottom Action Buttons (Undo, Hint, Auto-Fill, Tube+1)
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlossyDockButton(
                icon = Icons.AutoMirrored.Rounded.Undo,
                label = stringResource(R.string.action_undo),
                count = state.progress.undosRemaining,
                enabled = state.history.isNotEmpty() && state.progress.undosRemaining > 0 && state.activePour == null && !state.isCelebratingWin,
                onClick = onUndo,
                modifier = Modifier
                    .weight(1f)
                    .testTag("undo_button")
            )
            GlossyDockButton(
                icon = Icons.Rounded.Lightbulb,
                label = stringResource(R.string.action_hint),
                showAdBadge = true,
                enabled = !state.isSolvingHint && !state.isAdLoading && state.activePour == null && !state.isGenerating && !state.isCelebratingWin && !state.showWinDialog,
                onClick = onHint,
                modifier = Modifier
                    .weight(1f)
                    .testTag("hint_button")
            )
            GlossyDockButton(
                icon = Icons.Rounded.AutoFixHigh,
                label = stringResource(R.string.action_auto_fill),
                showAdBadge = true,
                enabled = !state.isSolvingHint && !state.isAdLoading && state.activePour == null && !state.isGenerating && !state.isCelebratingWin,
                onClick = onAutoFill,
                modifier = Modifier
                    .weight(1f)
                    .testTag("auto_fill_button")
            )
            GlossyDockButton(
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.action_add_tube),
                showAdBadge = true,
                enabled = state.extraTubesUsed < GameConstants.MAX_EXTRA_TUBES && !state.isAdLoading && state.activePour == null && !state.isCelebratingWin,
                onClick = onAddTube,
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_tube_button")
            )
        }
    }
}

@Composable
private fun BottleSlot(
    index: Int,
    layers: List<Int>,
    capacity: Int,
    width: Dp,
    height: Dp,
    skin: com.example.domain.engine.TubeSkin,
    liquidPalette: LiquidPalette,
    isDark: Boolean,
    isSelected: Boolean,
    isHintSource: Boolean,
    isHintTarget: Boolean,
    hintPulse: Float,
    isShaking: Boolean,
    isHiddenForPour: Boolean,
    incomingColor: Int,
    incomingFillFraction: Float,
    flashTimestamp: Long?,
    colorblindMode: Boolean,
    reduceMotion: Boolean,
    onPositioned: (Offset) -> Unit,
    onClick: () -> Unit
) {
    val isCompleted = GameRules.isBottleSolved(layers, capacity)
    val liftY = remember { Animatable(0f) }
    val shakeX = remember { Animatable(0f) }
    val corkAnim = remember { Animatable(if (isCompleted) 1f else 0f) }
    val flashAlpha = remember { Animatable(0f) }

    LaunchedEffect(isSelected, reduceMotion) {
        if (reduceMotion) {
            liftY.snapTo(if (isSelected) -14f else 0f)
        } else {
            liftY.animateTo(
                targetValue = if (isSelected) -18f else 0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
            )
        }
    }

    LaunchedEffect(isShaking) {
        if (isShaking && !reduceMotion) {
            shakeX.snapTo(0f)
            val offsets = listOf(-4f, 4f, -3.5f, 3.5f, -2f, 2f, 0f)
            offsets.forEach { target ->
                shakeX.animateTo(target, tween(38))
            }
        }
    }

    LaunchedEffect(isCompleted, reduceMotion) {
        if (isCompleted) {
            if (reduceMotion) corkAnim.snapTo(1f)
            else corkAnim.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = Spring.StiffnessLow))
        } else {
            corkAnim.snapTo(0f)
        }
    }

    LaunchedEffect(flashTimestamp) {
        if (flashTimestamp != null && !reduceMotion) {
            flashAlpha.snapTo(1f)
            flashAlpha.animateTo(0f, tween(550))
        }
    }

    val desc = remember(index, layers, isSelected, isCompleted) {
        buildString {
            append(GameRules.formatBottleDescription(index, layers, capacity))
            if (isSelected) append(", selected")
        }
    }
    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.36f) else Color(0xFF28558A).copy(alpha = 0.16f)

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .width(width)
            .height(height)
            .onGloballyPositioned { coords ->
                onPositioned(coords.positionInRoot())
            }
            .semantics { contentDescription = desc }
            .testTag("bottle_$index")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        // Soft two-layer grounded contact shadow (feathered penumbra + subtle core)
        if (!isHiddenForPour) {
            val liftFraction = (-liftY.value / 18f).coerceIn(0f, 1f)
            Canvas(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .width(width * 0.86f)
                    .height(10.dp)
                    .offset(y = 3.dp)
            ) {
                val scale = 1f - liftFraction * 0.24f
                val alphaMul = 1f - liftFraction * 0.45f
                val outerW = size.width * scale
                val outerH = size.height * scale
                drawOval(
                    color = shadowColor.copy(alpha = shadowColor.alpha * 0.48f * alphaMul),
                    topLeft = Offset((size.width - outerW) * 0.5f, (size.height - outerH) * 0.5f),
                    size = Size(outerW, outerH)
                )
                val coreW = outerW * 0.68f
                val coreH = outerH * 0.56f
                drawOval(
                    color = shadowColor.copy(alpha = shadowColor.alpha * 0.68f * alphaMul),
                    topLeft = Offset((size.width - coreW) * 0.5f, (size.height - coreH) * 0.5f),
                    size = Size(coreW, coreH)
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = liftY.value.dp.toPx()
                    translationX = shakeX.value.dp.toPx()
                    alpha = if (isHiddenForPour) 0f else 1f
                }
        ) {
            drawGlassBottle(
                layers = layers,
                capacity = capacity,
                skin = skin,
                liquidPalette = liquidPalette,
                isDark = isDark,
                isSelected = isSelected,
                isHintSource = isHintSource,
                isHintTarget = isHintTarget,
                isCompleted = isCompleted,
                corkProgress = corkAnim.value,
                completionFlash = flashAlpha.value,
                colorblindMode = colorblindMode,
                incomingColor = incomingColor,
                incomingFillFraction = incomingFillFraction,
                hintPulse = hintPulse
            )
        }
    }
}
