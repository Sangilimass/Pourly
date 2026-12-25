package com.example.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.engine.GameConstants
import com.example.domain.engine.GameSettings
import com.example.domain.engine.PlayerProfile
import com.example.domain.engine.PlayerProgress
import com.example.ui.components.AvatarBadge
import com.example.ui.components.GlossyCircleButton
import com.example.ui.components.GlossyPillButton
import com.example.ui.components.drawGlassBottle
import com.example.ui.theme.LocalPourlyColors

/**
 * Simplified Pourly Homepage obeying standing PRD rules:
 * - Top-left Profile icon
 * - Top-right Settings button
 * - Primary Play CTA
 * - NO Levels, Daily, How to Play, or Tips sections
 * - NO login banner
 * - NO "Relaxing" marketing copy
 */
@Composable
fun HomeScreen(
    settings: GameSettings,
    profile: PlayerProfile,
    progress: PlayerProgress,
    reduceMotion: Boolean,
    onPlay: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalPourlyColors.current
    val infinite = rememberInfiniteTransition(label = "hero_float")
    val floatY by infinite.animateFloat(
        initialValue = 0f,
        targetValue = if (reduceMotion) 0f else -4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )

    // Calm staggered entrance on mount
    val enterHero = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val enterText = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val enterCta = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            enterHero.snapTo(1f)
            enterText.snapTo(1f)
            enterCta.snapTo(1f)
        } else {
            enterHero.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            enterText.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
            enterCta.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        }
    }

    val shadowColor = if (colors.isDark) Color.Black.copy(alpha = 0.34f) else Color(0xFF1A2034).copy(alpha = 0.16f)
    val floatFactor = (-floatY / 4.5f).coerceIn(0f, 1f) // 0 resting, 1 lifted

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar: Top-left Profile Icon & Top-right Settings Icon (48dp+ touch targets)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onOpenProfile,
                modifier = Modifier.testTag("profile_button")
            ) {
                AvatarBadge(
                    avatarId = profile.avatarId,
                    size = 38.dp,
                    borderColor = colors.glassRim
                )
            }

            GlossyCircleButton(
                icon = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.action_settings),
                onClick = onOpenSettings,
                size = 48.dp,
                iconSize = 24.dp,
                modifier = Modifier.testTag("settings_button")
            )
        }

        // Centered optical container (keeps proportions balanced on tablets & foldables)
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.weight(0.9f))

            // Hero Glass Trio Composition with matte grounded contact shadow (zero highlight/glow)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = enterHero.value
                    translationY = (1f - enterHero.value) * 14.dp.toPx()
                }
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.graphicsLayer { translationY = floatY.dp.toPx() }
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(58.dp)
                            .height(152.dp)
                            .graphicsLayer { rotationZ = -9f }
                    ) {
                        drawGlassBottle(
                            layers = listOf(0, 2, 3, 6), // Blue, Emerald Green, Yellow, Orange
                            capacity = GameConstants.BOTTLE_CAPACITY,
                            skin = settings.tubeSkin,
                            liquidPalette = settings.liquidPalette,
                            isDark = colors.isDark,
                            isSelected = false,
                            isHintSource = false,
                            isHintTarget = false,
                            isCompleted = false,
                            corkProgress = 0f,
                            completionFlash = 0f,
                            colorblindMode = settings.colorblindMode
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .width(72.dp)
                            .height(194.dp)
                    ) {
                        drawGlassBottle(
                            layers = listOf(4, 4, 4, 4, 4), // Sealed 5-segment Purple hero bottle
                            capacity = GameConstants.BOTTLE_CAPACITY,
                            skin = settings.tubeSkin,
                            liquidPalette = settings.liquidPalette,
                            isDark = colors.isDark,
                            isSelected = false,
                            isHintSource = false,
                            isHintTarget = false,
                            isCompleted = true,
                            corkProgress = 1f,
                            completionFlash = 0f,
                            colorblindMode = settings.colorblindMode
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .width(58.dp)
                            .height(156.dp)
                            .graphicsLayer { rotationZ = 9f }
                    ) {
                        drawGlassBottle(
                            layers = listOf(1, 5, 7, 3), // Red, Brown, Pink, Yellow
                            capacity = GameConstants.BOTTLE_CAPACITY,
                            skin = settings.tubeSkin,
                            liquidPalette = settings.liquidPalette,
                            isDark = colors.isDark,
                            isSelected = false,
                            isHintSource = false,
                            isHintTarget = false,
                            isCompleted = false,
                            corkProgress = 0f,
                            completionFlash = 0f,
                            colorblindMode = settings.colorblindMode
                        )
                    }
                }

                // Ground contact shadow ellipse subtly responds to breathing elevation
                Canvas(
                    modifier = Modifier
                        .width(196.dp)
                        .height(12.dp)
                ) {
                    val scale = 1f - floatFactor * 0.08f
                    val alphaMul = 1f - floatFactor * 0.22f
                    val w = size.width * scale
                    val h = size.height * scale
                    drawOval(
                        color = shadowColor.copy(alpha = shadowColor.alpha * alphaMul),
                        topLeft = Offset((size.width - w) * 0.5f, (size.height - h) * 0.5f),
                        size = Size(w, h)
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Wordmark & Level Pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = enterText.value
                    translationY = (1f - enterText.value) * 10.dp.toPx()
                }
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.2).sp
                    ),
                    color = colors.inkPrimary
                )
            }

            Spacer(modifier = Modifier.height(34.dp))

            // Primary Play CTA (glossy blue 3D pill button)
            GlossyPillButton(
                label = if (progress.currentLevel > 1) stringResource(R.string.action_continue)
                else stringResource(R.string.action_play),
                icon = Icons.Rounded.PlayArrow,
                showAdBadge = false,
                height = 60.dp,
                shape = RoundedCornerShape(22.dp),
                fillWidth = true,
                iconSize = 26.dp,
                fontSize = 19.sp,
                onClick = onPlay,
                modifier = Modifier
                    .widthIn(min = 220.dp, max = 300.dp)
                    .fillMaxWidth(0.72f)
                    .graphicsLayer {
                        alpha = enterCta.value
                        translationY = (1f - enterCta.value) * 10.dp.toPx()
                    }
                    .testTag("play_button")
            )

            Spacer(modifier = Modifier.weight(1.25f))
        }
    }
}
