package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.PoppinsFontFamily

private val BlueTop = Color(0xFF56BEFF)
private val BlueMid = Color(0xFF2382F4)
private val BlueBottom = Color(0xFF0E53BD)
private val BlueRimBottom = Color(0xFF093A8A)
private val BlueRimHighlight = Color(0xFF9AD9FF)

/**
 * Reusable glossy blue 3D casual-game button surface with smooth vertical gradient,
 * subtle top glass sheen, lower bevel rim, soft blue shadow, and tactile spring press.
 */
@Composable
fun GlossyBlueSurface(
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    elevation: Dp = 6.dp,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    handleClick: Boolean = true,
    enforceMinTouchTarget: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "glossy_press_scale"
    )
    val pressShadow = if (isPressed && enabled) (elevation * 0.4f) else elevation

    val bgBrush = Brush.verticalGradient(listOf(BlueTop, BlueMid, BlueBottom))
    val borderColor = BlueRimHighlight.copy(alpha = 0.72f)
    val lipHeight = if (isPressed && enabled) 1.5.dp else 2.5.dp

    Box(
        modifier = modifier
            .then(if (enforceMinTouchTarget) Modifier.minimumInteractiveComponentSize() else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = pressShadow,
                shape = shape,
                ambientColor = BlueBottom.copy(alpha = 0.24f),
                spotColor = BlueBottom.copy(alpha = 0.34f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(BlueMid, BlueRimBottom)
                )
            )
            .then(
                if (handleClick) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(color = Color.White.copy(alpha = 0.30f)),
                        enabled = enabled,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = contentAlignment
    ) {
        // Raised inner face & glossy top sheen match parent bounds without inflating wrap-content width
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(bottom = lipHeight)
                .clip(shape)
                .background(bgBrush)
                .border(width = 1.dp, color = borderColor, shape = shape)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.46f)
                    .padding(horizontal = 3.dp, vertical = 2.dp)
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Actual content strictly determines button width when fillWidth is false
        Box(
            modifier = Modifier.padding(bottom = lipHeight),
            contentAlignment = contentAlignment,
            content = content
        )
    }
}

/**
 * Circular glossy blue icon button for top header controls (Back, Settings, Restart, Profile).
 */
@Composable
fun GlossyCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    enabled: Boolean = true
) {
    GlossyBlueSurface(
        onClick = onClick,
        shape = CircleShape,
        enabled = enabled,
        elevation = 5.dp,
        modifier = modifier.size(size)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Small crisp golden-amber "AD" pill badge anchored on Skip, Auto-Fill, and Tube+1 buttons.
 */
@Composable
fun AdBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .shadow(
                elevation = 2.dp,
                shape = RoundedCornerShape(8.dp),
                ambientColor = Color(0x448A5200),
                spotColor = Color(0x668A5200)
            )
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFE57F), Color(0xFFF39C12))
                )
            )
            .border(1.2.dp, Color.White, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.5.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.badge_ad),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PoppinsFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.35.sp
            ),
            color = Color(0xFF331B00),
            maxLines = 1
        )
    }
}

/**
 * Circular numeric usage count badge anchored on Undo and Hint buttons.
 */
@Composable
fun CountBadge(
    count: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val bgBrush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE3F2FF)))
    Box(
        modifier = modifier
            .shadow(
                elevation = 2.dp,
                shape = CircleShape,
                ambientColor = BlueBottom.copy(alpha = 0.22f),
                spotColor = BlueBottom.copy(alpha = 0.30f)
            )
            .defaultMinSize(minWidth = 25.dp, minHeight = 25.dp)
            .clip(CircleShape)
            .background(bgBrush)
            .border(1.5.dp, BlueMid, CircleShape)
            .padding(horizontal = 5.5.dp, vertical = 1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PoppinsFontFamily,
                fontSize = 13.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Bold
            ),
            color = Color(0xFF0E47A1),
            maxLines = 1
        )
    }
}

/**
 * Large glossy blue action button used in the bottom gameplay dock (Undo, Hint, Auto-Fill, Tube+1).
 */
@Composable
fun GlossyDockButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    showAdBadge: Boolean = false,
    enabled: Boolean = true
) {
    Box(modifier = modifier) {
        GlossyBlueSurface(
            onClick = onClick,
            shape = RoundedCornerShape(18.dp),
            enabled = enabled,
            elevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(27.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = PoppinsFontFamily,
                        fontSize = 14.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (showAdBadge) {
            AdBadge(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-8).dp)
            )
        } else if (count != null) {
            CountBadge(
                count = count,
                enabled = enabled,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-8).dp)
            )
        }
    }
}

/**
 * Wide glossy blue pill button with optional AD badge (used for Skip and primary CTAs).
 */
@Composable
fun GlossyPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showAdBadge: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    shape: Shape = RoundedCornerShape(16.dp),
    fillWidth: Boolean = false,
    horizontalPadding: Dp = 18.dp,
    minWidth: Dp = 104.dp,
    iconSize: Dp = 22.dp,
    fontSize: TextUnit = 17.sp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val compactTouch = height < 48.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(
                if (compactTouch) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            enabled = enabled,
                            onClick = onClick
                        )
                } else {
                    Modifier
                }
            )
    ) {
        Box {
            GlossyBlueSurface(
                onClick = onClick,
                shape = shape,
                enabled = enabled,
                elevation = if (compactTouch) 4.dp else 6.dp,
                interactionSource = interactionSource,
                handleClick = !compactTouch,
                enforceMinTouchTarget = !compactTouch,
                modifier = Modifier
                    .then(
                        if (fillWidth) Modifier.fillMaxWidth()
                        else Modifier.defaultMinSize(minWidth = minWidth)
                    )
                    .height(height)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compactTouch) 4.dp else 6.dp),
                    modifier = Modifier.padding(horizontal = horizontalPadding)
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = PoppinsFontFamily,
                            fontSize = fontSize,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.25.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (showAdBadge) {
                AdBadge(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-7).dp)
                )
            }
        }
    }
}
