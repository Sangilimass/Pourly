package com.example.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.engine.LiquidPalette
import com.example.ui.components.GlossyPillButton
import com.example.ui.theme.LocalPourlyColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Level Complete Dialog obeying standing PRD rules:
 * - NO move counts displayed
 * - NO "Levels" button
 * - Actions: Next Level, Home, Replay
 * - Star rating hidden when calm/relaxMode is enabled
 */
@Composable
fun WinDialog(
    levelNumber: Int,
    stars: Int,
    isMilestone: Boolean,
    hideStars: Boolean,
    reduceMotion: Boolean,
    liquidPalette: LiquidPalette = LiquidPalette.CLASSIC,
    onNextLevel: () -> Unit,
    onHome: () -> Unit,
    onReplay: () -> Unit
) {
    val colors = LocalPourlyColors.current
    val cardScale = remember { Animatable(if (reduceMotion) 1f else 0.88f) }
    val cardAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val starScales = remember { List(3) { Animatable(if (reduceMotion) 1f else 0.30f) } }
    val winScene = remember(levelNumber, isMilestone, liquidPalette) {
        CelebrationEmitter.createWinOverlayScene(
            seed = levelNumber.toLong() * 31L + 42L,
            isMilestone = isMilestone,
            liquidPalette = liquidPalette
        )
    }

    LaunchedEffect(levelNumber, reduceMotion) {
        if (reduceMotion) {
            cardScale.snapTo(1f)
            cardAlpha.snapTo(1f)
            starScales.forEach { it.snapTo(1f) }
        } else {
            launch { cardAlpha.animateTo(1f, tween(220)) }
            launch { cardScale.animateTo(1f, spring(dampingRatio = 0.64f, stiffness = Spring.StiffnessMedium)) }
            starScales.forEachIndexed { idx, anim ->
                launch {
                    delay(140L + idx * 120L)
                    anim.animateTo(1f, spring(dampingRatio = 0.46f, stiffness = Spring.StiffnessMediumLow))
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            // Full-screen multi-wave fireworks, confetti cannons, droplets & continuous ambient shimmer
            CelebrationParticlesOverlay(
                scene = winScene,
                playKey = levelNumber to isMilestone,
                loopAmbient = true,
                showCenterGlow = true,
                reduceMotion = reduceMotion,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp)
            ) {
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .graphicsLayer {
                            scaleX = cardScale.value
                            scaleY = cardScale.value
                            alpha = cardAlpha.value
                        }
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(28.dp))
                ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = (if (isMilestone) colors.accentCoral else colors.accentPrimary).copy(alpha = 0.14f),
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (isMilestone) stringResource(R.string.win_milestone_subtitle).uppercase()
                            else "LEVEL $levelNumber",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isMilestone) colors.accentCoral else colors.accentPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.win_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.inkPrimary,
                        textAlign = TextAlign.Center
                    )

                    if (!hideStars) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (s in 1..3) {
                                val earned = s <= stars
                                val sScale = starScales[s - 1].value
                                Icon(
                                    imageVector = if (earned) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = if (earned) "Star earned" else "Star empty",
                                    tint = if (earned) Color(0xFFE5AD24) else colors.borderSubtle,
                                    modifier = Modifier
                                        .size(if (s == 2) 44.dp else 36.dp)
                                        .graphicsLayer {
                                            scaleX = sScale
                                            scaleY = sScale
                                        }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(26.dp))

                    GlossyPillButton(
                        label = stringResource(R.string.action_next_level),
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        showAdBadge = false,
                        height = 54.dp,
                        shape = RoundedCornerShape(18.dp),
                        fillWidth = true,
                        onClick = onNextLevel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("next_level_button")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onHome,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.inkPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("win_home_button")
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.action_home),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = onReplay,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.inkPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("win_replay_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.action_replay),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * Friendly guest Save Progress modal shown ONLY when a guest taps Home inside gameplay
 * (or from the Win dialog).
 */
@Composable
fun SaveProgressDialog(
    onLogin: () -> Unit,
    onCreateAccount: () -> Unit,
    onContinueGuest: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalPourlyColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Visual anchor for fast scanning (Dual Coding)
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(colors.accentPrimary.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdded,
                        contentDescription = null,
                        tint = colors.accentPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.save_progress_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.inkPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.save_progress_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(22.dp))
                GlossyPillButton(
                    label = stringResource(R.string.action_create_account),
                    icon = null,
                    showAdBadge = false,
                    height = 50.dp,
                    shape = RoundedCornerShape(16.dp),
                    fillWidth = true,
                    onClick = onCreateAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_create_account_button")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onLogin,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.inkPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_login_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_login),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = onContinueGuest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_continue_guest_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_continue_guest),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.inkSecondary
                    )
                }
            }
        }
    }
}
